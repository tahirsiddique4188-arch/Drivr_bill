package com.drivebill.app.viewmodel

import android.accounts.Account
import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.drivebill.app.data.BusinessProfile
import com.drivebill.app.data.Customer
import com.drivebill.app.data.DueAlertSettings
import com.drivebill.app.service.WhatsAppCloudApiClient
import com.drivebill.app.worker.DueReminderWorker
import com.drivebill.app.worker.executeDueDispatch
import com.drivebill.app.data.DriveBillDatabase
import com.drivebill.app.data.Invoice
import com.drivebill.app.data.InvoiceLineItem
import com.drivebill.app.data.LocalVaultStore
import com.drivebill.app.data.PaymentRecord
import com.drivebill.app.data.PdfTemplateSettings
import com.drivebill.app.data.Product
import com.drivebill.app.data.SyncStatus
import com.drivebill.app.data.VaultAttachment
import com.drivebill.app.drive.GoogleDriveSyncClient
import com.drivebill.app.payment.UpiAndWhatsAppHelper
import com.drivebill.app.pdf.CustomizablePdfGenerator
import com.drivebill.app.service.UpiPaymentBus
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class PendingQrBill(
    val customer: Customer,
    val items: List<InvoiceLineItem>,
    val isGstBill: Boolean,
    val isInterStateIgst: Boolean,
    val discount: Double,
    val subtotal: Double,
    val gstAmount: Double,
    val grandTotal: Double
)

data class DriveBillUiState(
    val db: DriveBillDatabase = DriveBillDatabase(),
    val signedInEmail: String? = null,
    val skippedLogin: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.SIGNED_OUT,
    val syncMessage: String = "Sign in with Google for Auto-Sync",
    val lastSyncTime: String = "",
    val activePendingQr: PendingQrBill? = null,
    val lastCompletedInvoice: Invoice? = null,
    val toastMessage: String? = null
)

class DriveBillViewModel(application: Application) : AndroidViewModel(application) {

    val localStore = LocalVaultStore(application)
    private val driveClient = GoogleDriveSyncClient(application)

    private val _uiState = MutableStateFlow(
        DriveBillUiState(
            db = localStore.loadDatabase(),
            skippedLogin = localStore.getSkippedLogin(),
            lastSyncTime = localStore.getLastSyncTime()
        )
    )
    val uiState: StateFlow<DriveBillUiState> = _uiState.asStateFlow()

    private var currentAccount: Account? = null
    private var autoSyncJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var tts: TextToSpeech? = null

    init {
        initSoundboxTts()
        restoreGoogleAccount()
        registerNetworkObserver()
        observeIncomingUpiPayments()
    }

    private fun initSoundboxTts() {
        tts = TextToSpeech(getApplication()) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("en", "IN")
            }
        }
    }

    private fun speakSoundbox(amount: Double) {
        if (!_uiState.value.db.business.soundboxEnabled) return
        val rounded = if (amount % 1.0 == 0.0) amount.toInt().toString() else String.format(Locale.US, "%.2f", amount)
        tts?.speak("Payment of $rounded rupees received.", TextToSpeech.QUEUE_FLUSH, null, "drivebill_pay")
    }

    private fun observeIncomingUpiPayments() {
        viewModelScope.launch {
            UpiPaymentBus.payments.collect { detected ->
                // 1) Check active Counter Dynamic QR first
                val pending = _uiState.value.activePendingQr
                if (pending != null && abs(detected.amount - pending.grandTotal) <= 1.0) {
                    finalizeBill(
                        pending = pending,
                        paidAmount = pending.grandTotal,
                        payMode = "UPI",
                        autoTriggered = true
                    )
                    return@collect
                }

                // 2) Auto-verify background payment for any open Due Invoice (e.g. paid from Due Reminder QR!)
                val db = _uiState.value.db
                val matchingDueInv = db.invoices.lastOrNull { inv ->
                    inv.dueAmount > 0.5 && abs(inv.dueAmount - detected.amount) <= 1.0
                }
                if (matchingDueInv != null) {
                    autoSettleDueInvoiceViaUpi(matchingDueInv, detected.amount)
                }
            }
        }
    }

    private fun autoSettleDueInvoiceViaUpi(invoice: Invoice, amount: Double) {
        val db = _uiState.value.db
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val updatedInv = invoice.copy(paid = invoice.total, payMode = "UPI", drivePdfId = null)
        val pdfFile = CustomizablePdfGenerator.generateInvoicePdf(
            outputDir = localStore.invoicesDir,
            attachmentsDir = localStore.attachmentsDir,
            business = db.business,
            settings = db.pdfSettings,
            invoice = updatedInv
        )
        val finalInv = updatedInv.copy(pdfFileName = pdfFile.name)
        val payRec = PaymentRecord(
            id = "pay_${System.currentTimeMillis()}",
            invoiceId = invoice.id,
            invoiceNumber = invoice.number,
            customerName = invoice.customerName,
            amount = amount,
            mode = "UPI",
            referenceNote = "Auto-verified via UPI Notification",
            date = today
        )
        val newDb = db.copy(
            invoices = db.invoices.map { if (it.id == invoice.id) finalInv else it },
            payments = db.payments + payRec
        )
        commitDb(newDb, "Auto-verified UPI ₹${amount.toInt()} from ${invoice.customerName}")
        speakSoundbox(amount)
        dispatchPdfViaCloudOrApp(finalInv, pdfFile)
    }

    private fun dispatchPdfViaCloudOrApp(invoice: Invoice, pdfFile: File) {
        val db = _uiState.value.db
        if (!db.pdfSettings.autoSendWhatsApp || invoice.customerPhone.isBlank()) return
        val caption = "Payment Verified! ${db.business.shopName} | Bill ${invoice.number} | Total: Rs.${String.format(Locale.US, "%.2f", invoice.total)} | Paid: Rs.${String.format(Locale.US, "%.2f", invoice.paid)} (${invoice.payMode})."
        val alert = db.dueAlertSettings

        if (alert.whatsappPhoneNumberId.isNotBlank() && alert.whatsappCloudAccessToken.isNotBlank()) {
            // 100% Silent Background Send via WhatsApp Cloud API (No WhatsApp UI opened!)
            viewModelScope.launch {
                val ok = runCatching {
                    WhatsAppCloudApiClient().sendDocumentWithCaptionSilently(
                        phoneNumberId = alert.whatsappPhoneNumberId,
                        accessToken = alert.whatsappCloudAccessToken,
                        customerPhone = invoice.customerPhone,
                        pdfFile = pdfFile,
                        caption = caption
                    )
                }.getOrDefault(false)
                if (!ok) {
                    UpiAndWhatsAppHelper.sendPdfToCustomerWhatsApp(getApplication(), invoice.customerPhone, pdfFile, caption)
                }
            }
        } else {
            UpiAndWhatsAppHelper.sendPdfToCustomerWhatsApp(getApplication(), invoice.customerPhone, pdfFile, caption)
        }
    }

    fun oneClickSellProduct(product: Product): Invoice? {
        val db = _uiState.value.db
        val cust = db.customers.firstOrNull() ?: Customer(id = "walkin", name = "Walk-in Customer", phone = "")
        val item = InvoiceLineItem(
            productId = product.id,
            name = product.name,
            unit = product.unit,
            qty = 1,
            purchasePrice = product.purchasePrice,
            sellingPrice = product.sellingPrice,
            gstRate = product.gstRate,
            imageFileName = product.imageFileName,
            tagColorKey = product.tagColorKey
        )
        val isGst = product.gstRate > 0.0
        val sub = product.sellingPrice
        val gst = if (isGst) sub * (product.gstRate / 100.0) else 0.0
        val pending = PendingQrBill(
            customer = cust,
            items = listOf(item),
            isGstBill = isGst,
            isInterStateIgst = false,
            discount = 0.0,
            subtotal = sub,
            gstAmount = gst,
            grandTotal = sub + gst
        )
        finalizeBill(pending, pending.grandTotal, "Cash", autoTriggered = false)
        return _uiState.value.lastCompletedInvoice
    }

    fun updateDueAlertSettings(settings: DueAlertSettings) {
        val db = _uiState.value.db
        commitDb(db.copy(dueAlertSettings = settings), "Auto Due-Alert schedule saved")
        DueReminderWorker.scheduleOrCancel(getApplication(), settings)
    }

    fun runDueAlertsNow() {
        viewModelScope.launch {
            emitToast("Running Due Alerts one-by-one...")
            val summary = executeDueDispatch(getApplication(), localStore)
            val db = _uiState.value.db
            commitDb(db.copy(dueAlertSettings = db.dueAlertSettings.copy(lastAutoRunSummary = summary)), summary)
        }
    }

    private fun restoreGoogleAccount() {
        val last = GoogleSignIn.getLastSignedInAccount(getApplication())
        if (last?.account != null) {
            onGoogleSignedIn(last, isRestore = true)
        }
    }

    private fun registerNetworkObserver() {
        try {
            val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val req = NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (currentAccount != null && localStore.isPendingSync()) {
                        triggerAutoSync(immediate = true)
                    }
                }
            }
            networkCallback = cb
            cm.registerNetworkCallback(req, cb)
        } catch (_: Exception) {
        }
    }

    override fun onCleared() {
        super.onCleared()
        tts?.shutdown()
        networkCallback?.let {
            runCatching {
                val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                cm.unregisterNetworkCallback(it)
            }
        }
    }

    fun clearToast() {
        _uiState.value = _uiState.value.copy(toastMessage = null)
    }

    private fun emitToast(msg: String) {
        _uiState.value = _uiState.value.copy(toastMessage = msg)
    }

    fun continueOffline() {
        localStore.setSkippedLogin(true)
        _uiState.value = _uiState.value.copy(
            skippedLogin = true,
            syncStatus = SyncStatus.SIGNED_OUT,
            syncMessage = "Local Vault active. Connect Google anytime."
        )
    }

    fun onGoogleSignedIn(accountInfo: GoogleSignInAccount, isRestore: Boolean = false) {
        val acct = accountInfo.account ?: return
        currentAccount = acct
        driveClient.clearCache()
        _uiState.value = _uiState.value.copy(
            signedInEmail = accountInfo.email,
            skippedLogin = true,
            syncStatus = SyncStatus.SYNCING,
            syncMessage = "Connecting to DriveBill_Drive/..."
        )
        viewModelScope.launch {
            initializeDriveSync(acct, showToast = !isRestore)
        }
    }

    fun onSignedOut() {
        currentAccount = null
        driveClient.clearCache()
        localStore.setSkippedLogin(false)
        _uiState.value = _uiState.value.copy(
            signedInEmail = null,
            skippedLogin = false,
            syncStatus = SyncStatus.SIGNED_OUT,
            syncMessage = "Signed out from Google Drive"
        )
    }

    private suspend fun initializeDriveSync(account: Account, showToast: Boolean) {
        val folder = _uiState.value.db.business.driveFolderName.ifBlank { "DriveBill_Drive" }
        try {
            driveClient.ensureVaultFolders(account, folder)
            val remoteJson = driveClient.pullDatabaseJson(account, folder)
            val localDb = _uiState.value.db

            if (remoteJson != null) {
                val remoteDb = localStore.fromJson(remoteJson)
                if (remoteDb != null && remoteDb.lastUpdatedMillis >= localDb.lastUpdatedMillis && !localStore.isPendingSync()) {
                    localStore.saveDatabase(remoteDb, markPendingSync = false)
                    _uiState.value = _uiState.value.copy(db = remoteDb)
                } else {
                    driveClient.pushDatabaseJson(account, folder, localStore.toJson(localDb))
                    localStore.setPendingSync(false)
                }
            } else {
                driveClient.pushDatabaseJson(account, folder, localStore.toJson(localDb))
                localStore.setPendingSync(false)
            }
            syncPendingBinaries(account, folder)
            localStore.setLastSyncTimeNow()
            _uiState.value = _uiState.value.copy(
                syncStatus = SyncStatus.SYNCED,
                syncMessage = "Auto-Sync Active ($folder/)",
                lastSyncTime = localStore.getLastSyncTime(),
                toastMessage = if (showToast) "Connected! Folder $folder/ auto-created." else null
            )
        } catch (e: Exception) {
            _uiState.value = _uiState.value.copy(
                syncStatus = SyncStatus.ERROR,
                syncMessage = e.message?.take(85) ?: "Sync paused"
            )
        }
    }

    private suspend fun syncPendingBinaries(account: Account, folder: String) {
        var db = _uiState.value.db
        var changed = false

        val updatedInvoices = db.invoices.map { inv ->
            val pdf = inv.pdfFileName
            if (pdf != null && inv.drivePdfId == null) {
                val f = localStore.getInvoicePdfFile(pdf)
                if (f.exists()) {
                    val id = runCatching {
                        driveClient.uploadBinaryFile(account, folder, true, f, "application/pdf")
                    }.getOrNull()
                    if (id != null) { changed = true; inv.copy(drivePdfId = id) } else inv
                } else inv
            } else inv
        }

        val updatedAtts = db.attachments.map { att ->
            if (att.driveFileId == null) {
                val f = localStore.getAttachmentFile(att.fileName)
                if (f.exists()) {
                    val id = runCatching {
                        driveClient.uploadBinaryFile(account, folder, false, f, "image/jpeg")
                    }.getOrNull()
                    if (id != null) { changed = true; att.copy(driveFileId = id) } else att
                } else att
            } else att
        }

        if (changed) {
            db = db.copy(invoices = updatedInvoices, attachments = updatedAtts)
            localStore.saveDatabase(db, markPendingSync = false)
            _uiState.value = _uiState.value.copy(db = db)
            driveClient.pushDatabaseJson(account, folder, localStore.toJson(db))
        }
    }

    fun triggerAutoSync(immediate: Boolean = false) {
        val acct = currentAccount ?: return
        autoSyncJob?.cancel()
        autoSyncJob = viewModelScope.launch {
            if (!immediate) delay(500)
            val folder = _uiState.value.db.business.driveFolderName.ifBlank { "DriveBill_Drive" }
            _uiState.value = _uiState.value.copy(syncStatus = SyncStatus.SYNCING, syncMessage = "Syncing to Drive...")
            try {
                driveClient.pushDatabaseJson(acct, folder, localStore.toJson(_uiState.value.db))
                syncPendingBinaries(acct, folder)
                localStore.setPendingSync(false)
                localStore.setLastSyncTimeNow()
                _uiState.value = _uiState.value.copy(
                    syncStatus = SyncStatus.SYNCED,
                    syncMessage = "Auto-Sync Active ($folder/)",
                    lastSyncTime = localStore.getLastSyncTime()
                )
            } catch (e: Exception) {
                localStore.setPendingSync(true)
                _uiState.value = _uiState.value.copy(
                    syncStatus = SyncStatus.OFFLINE_QUEUED,
                    syncMessage = "Saved offline. Will auto-sync online."
                )
            }
        }
    }

    fun forcePullFromDrive() {
        val acct = currentAccount ?: run { emitToast("Connect Google Drive first"); return }
        viewModelScope.launch {
            val folder = _uiState.value.db.business.driveFolderName.ifBlank { "DriveBill_Drive" }
            _uiState.value = _uiState.value.copy(syncStatus = SyncStatus.SYNCING, syncMessage = "Pulling from Drive...")
            try {
                val json = driveClient.pullDatabaseJson(acct, folder)
                val remote = json?.let { localStore.fromJson(it) }
                if (remote != null) {
                    localStore.saveDatabase(remote, markPendingSync = false)
                    localStore.setLastSyncTimeNow()
                    _uiState.value = _uiState.value.copy(
                        db = remote,
                        syncStatus = SyncStatus.SYNCED,
                        syncMessage = "Auto-Sync Active ($folder/)",
                        lastSyncTime = localStore.getLastSyncTime(),
                        toastMessage = "Synced latest data from Google Drive"
                    )
                } else {
                    triggerAutoSync(immediate = true)
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(syncStatus = SyncStatus.ERROR, toastMessage = "Pull failed")
            }
        }
    }

    /**
     * Direct Google Drive + Local Vault Cleaner
     */
    fun cleanDriveData(cleanPdfs: Boolean, cleanAttachments: Boolean, fullWipeAll: Boolean) {
        viewModelScope.launch {
            val folder = _uiState.value.db.business.driveFolderName.ifBlank { "DriveBill_Drive" }
            val acct = currentAccount
            try {
                if (acct != null) {
                    _uiState.value = _uiState.value.copy(syncStatus = SyncStatus.SYNCING, syncMessage = "Cleaning Google Drive...")
                    driveClient.cleanDriveVault(acct, folder, cleanPdfs, cleanAttachments, fullWipeAll)
                }

                if (fullWipeAll) {
                    localStore.wipeAllLocalData()
                    val fresh = DriveBillDatabase(business = _uiState.value.db.business.copy(nextInvoiceNumber = 1001))
                    localStore.saveDatabase(fresh, markPendingSync = false)
                    _uiState.value = _uiState.value.copy(
                        db = fresh,
                        syncStatus = if (acct != null) SyncStatus.SYNCED else SyncStatus.SIGNED_OUT,
                        syncMessage = "Drive & local data cleaned",
                        toastMessage = "Cleaned all billing data from Google Drive & phone"
                    )
                } else {
                    var db = _uiState.value.db
                    if (cleanPdfs) {
                        localStore.clearLocalPdfs()
                        db = db.copy(invoices = db.invoices.map { it.copy(pdfFileName = null, drivePdfId = null) })
                    }
                    if (cleanAttachments) {
                        localStore.clearLocalAttachments()
                        db = db.copy(
                            attachments = emptyList(),
                            products = db.products.map { it.copy(hasImage = false, imageFileName = null, driveImageId = null) }
                        )
                    }
                    commitDb(db, "Cleaned selected files from Google Drive")
                }
            } catch (e: Exception) {
                emitToast("Clean error: ${e.message?.take(60)}")
            }
        }
    }

    private fun commitDb(newDb: DriveBillDatabase, toast: String? = null) {
        localStore.saveDatabase(newDb, markPendingSync = true)
        _uiState.value = _uiState.value.copy(db = newDb, toastMessage = toast)
        triggerAutoSync(immediate = false)
    }

    // =========================================================================
    // STOCK, CUSTOMERS, BILLING & SETTINGS MUTATIONS
    // =========================================================================

    fun addCustomer(name: String, phone: String, gstin: String, address: String) {
        if (name.isBlank()) return
        val cust = Customer(
            id = "cust_${System.currentTimeMillis()}",
            name = name.trim(),
            phone = phone.trim(),
            gstin = gstin.trim(),
            address = address.trim()
        )
        val db = _uiState.value.db
        commitDb(db.copy(customers = db.customers + cust), "Customer saved & syncing")
    }

    fun addProduct(
        name: String,
        sku: String,
        unit: String,
        purchasePrice: Double,
        sellingPrice: Double,
        gstRate: Double,
        stock: Int,
        hasImage: Boolean,
        imageUri: Uri?,
        tagColorKey: String
    ) {
        if (name.isBlank() || sellingPrice <= 0.0) return
        val db = _uiState.value.db
        var imgName: String? = null
        var updatedAtts = db.attachments

        if (hasImage && imageUri != null) {
            val saved = localStore.saveImageFromUri(imageUri, "PROD")
            if (saved != null) {
                imgName = saved.name
                updatedAtts = updatedAtts + VaultAttachment(
                    id = "att_${System.currentTimeMillis()}",
                    fileName = saved.name,
                    category = "product"
                )
            }
        }

        val prod = Product(
            id = "prod_${System.currentTimeMillis()}",
            name = name.trim(),
            sku = sku.trim().ifBlank { "SKU-${(100..999).random()}" },
            unit = unit.ifBlank { "Pcs" },
            purchasePrice = purchasePrice.coerceAtLeast(0.0),
            sellingPrice = sellingPrice,
            gstRate = gstRate.coerceAtLeast(0.0),
            stock = stock.coerceAtLeast(0),
            hasImage = imgName != null,
            imageFileName = imgName,
            tagColorKey = tagColorKey
        )
        commitDb(db.copy(products = db.products + prod, attachments = updatedAtts), "Stock added & syncing")
    }

    fun adjustStock(productId: String, delta: Int) {
        val db = _uiState.value.db
        commitDb(db.copy(products = db.products.map {
            if (it.id == productId) it.copy(stock = (it.stock + delta).coerceAtLeast(0)) else it
        }))
    }

    fun startQrPaymentStep(pending: PendingQrBill) {
        _uiState.value = _uiState.value.copy(activePendingQr = pending, lastCompletedInvoice = null)
    }

    fun cancelQrPaymentStep() {
        _uiState.value = _uiState.value.copy(activePendingQr = null)
    }

    fun clearCompletedStep() {
        _uiState.value = _uiState.value.copy(lastCompletedInvoice = null, activePendingQr = null)
    }

    fun finalizeBill(
        pending: PendingQrBill,
        paidAmount: Double,
        payMode: String,
        autoTriggered: Boolean = false
    ) {
        val db = _uiState.value.db
        val invNum = "${db.business.invoicePrefix}${db.business.nextInvoiceNumber}"
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val clampedPaid = paidAmount.coerceIn(0.0, pending.grandTotal)

        var invoice = Invoice(
            id = "inv_${System.currentTimeMillis()}",
            number = invNum,
            date = today,
            customerId = pending.customer.id,
            customerName = pending.customer.name,
            customerPhone = pending.customer.phone,
            items = pending.items,
            isGstBill = pending.isGstBill,
            isInterStateIgst = pending.isInterStateIgst,
            discount = pending.discount,
            subtotal = pending.subtotal,
            gstAmount = pending.gstAmount,
            total = pending.grandTotal,
            paid = clampedPaid,
            payMode = payMode,
            whatsappDispatched = db.pdfSettings.autoSendWhatsApp && pending.customer.phone.isNotBlank()
        )

        val pdfFile = CustomizablePdfGenerator.generateInvoicePdf(
            outputDir = localStore.invoicesDir,
            attachmentsDir = localStore.attachmentsDir,
            business = db.business,
            settings = db.pdfSettings,
            invoice = invoice
        )
        invoice = invoice.copy(pdfFileName = pdfFile.name)

        // Deduct stock automatically
        val qtyMap = pending.items.groupBy { it.productId }.mapValues { e -> e.value.sumOf { it.qty } }
        val updatedProducts = db.products.map { p ->
            val used = qtyMap[p.id] ?: 0
            if (used > 0) p.copy(stock = (p.stock - used).coerceAtLeast(0)) else p
        }

        val updatedPayments = if (clampedPaid > 0.0) {
            db.payments + PaymentRecord(
                id = "pay_${System.currentTimeMillis()}",
                invoiceId = invoice.id,
                invoiceNumber = invoice.number,
                customerName = pending.customer.name,
                amount = clampedPaid,
                mode = payMode,
                referenceNote = if (autoTriggered) "Auto-detected via UPI Notification" else "Counter settlement",
                date = today
            )
        } else db.payments

        val newDb = db.copy(
            business = db.business.copy(nextInvoiceNumber = db.business.nextInvoiceNumber + 1),
            products = updatedProducts,
            invoices = db.invoices + invoice,
            payments = updatedPayments
        )

        localStore.saveDatabase(newDb, markPendingSync = true)
        _uiState.value = _uiState.value.copy(
            db = newDb,
            activePendingQr = null,
            lastCompletedInvoice = invoice,
            toastMessage = if (autoTriggered) "UPI Payment auto-verified! Bill $invNum completed." else "Bill $invNum saved & syncing"
        )
        triggerAutoSync(immediate = true)

        if (clampedPaid > 0.0) {
            speakSoundbox(clampedPaid)
        }

        // Auto-dispatch PDF + message silently via Cloud API (or WhatsApp app fallback)
        dispatchPdfViaCloudOrApp(invoice, pdfFile)
    }

    fun deleteInvoiceAndRestoreStock(invoiceId: String) {
        val db = _uiState.value.db
        val target = db.invoices.find { it.id == invoiceId } ?: return
        val restoreMap = target.items.groupBy { it.productId }.mapValues { e -> e.value.sumOf { it.qty } }
        val restoredProducts = db.products.map { p ->
            val addBack = restoreMap[p.id] ?: 0
            if (addBack > 0) p.copy(stock = p.stock + addBack) else p
        }
        commitDb(
            db.copy(
                products = restoredProducts,
                invoices = db.invoices.filterNot { it.id == invoiceId }
            ),
            "Bill deleted & stock restored"
        )
    }

    fun updateBusinessAndLogo(profile: BusinessProfile, newLogoUri: Uri?) {
        val db = _uiState.value.db
        var updatedProfile = profile
        var updatedAtts = db.attachments

        if (newLogoUri != null) {
            val saved = localStore.saveImageFromUri(newLogoUri, "SHOP_LOGO")
            if (saved != null) {
                updatedProfile = updatedProfile.copy(shopLogoFileName = saved.name, shopLogoDriveId = null)
                updatedAtts = updatedAtts + VaultAttachment(
                    id = "att_${System.currentTimeMillis()}",
                    fileName = saved.name,
                    category = "logo"
                )
            }
        }
        if (updatedProfile.driveFolderName != db.business.driveFolderName) {
            driveClient.clearCache()
        }
        commitDb(db.copy(business = updatedProfile, attachments = updatedAtts), "Business settings saved")
    }

    fun updatePdfSettings(settings: PdfTemplateSettings) {
        val db = _uiState.value.db
        commitDb(db.copy(pdfSettings = settings), "PDF & WhatsApp template saved")
    }

    fun getOrGeneratePdf(invoice: Invoice): File {
        val existing = invoice.pdfFileName?.let { localStore.getInvoicePdfFile(it) }
        if (existing != null && existing.exists()) return existing
        return CustomizablePdfGenerator.generateInvoicePdf(
            outputDir = localStore.invoicesDir,
            attachmentsDir = localStore.attachmentsDir,
            business = _uiState.value.db.business,
            settings = _uiState.value.db.pdfSettings,
            invoice = invoice
        )
    }
}
