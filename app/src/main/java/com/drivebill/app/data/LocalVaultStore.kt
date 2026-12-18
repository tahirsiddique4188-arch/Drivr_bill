package com.drivebill.app.data

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LocalVaultStore(private val context: Context) {

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val prefs = context.getSharedPreferences("drivebill_prefs", Context.MODE_PRIVATE)

    val rootDir: File
        get() = File(context.filesDir, "DriveBill_Drive").apply { if (!exists()) mkdirs() }

    val invoicesDir: File
        get() = File(rootDir, "Invoices").apply { if (!exists()) mkdirs() }

    val attachmentsDir: File
        get() = File(rootDir, "Attachments").apply { if (!exists()) mkdirs() }

    val databaseFile: File
        get() = File(rootDir, "database.json")

    fun loadDatabase(): DriveBillDatabase {
        return try {
            if (databaseFile.exists()) {
                val raw = databaseFile.readText(Charsets.UTF_8)
                gson.fromJson(raw, DriveBillDatabase::class.java) ?: seedInitialDatabase()
            } else {
                seedInitialDatabase().also { saveDatabase(it, markPendingSync = false) }
            }
        } catch (_: Exception) {
            seedInitialDatabase()
        }
    }

    fun saveDatabase(db: DriveBillDatabase, markPendingSync: Boolean = true) {
        val stamped = db.copy(lastUpdatedMillis = System.currentTimeMillis())
        val tmp = File(rootDir, "database.json.tmp")
        tmp.writeText(gson.toJson(stamped), Charsets.UTF_8)
        tmp.renameTo(databaseFile)
        if (markPendingSync) setPendingSync(true)
    }

    fun toJson(db: DriveBillDatabase): String = gson.toJson(db)

    fun fromJson(json: String): DriveBillDatabase? {
        return try {
            gson.fromJson(json, DriveBillDatabase::class.java)
        } catch (_: Exception) {
            null
        }
    }

    fun saveImageFromUri(uri: Uri, prefix: String): File? {
        return try {
            val fileName = "${prefix}_${System.currentTimeMillis()}.jpg"
            val dest = File(attachmentsDir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
            dest
        } catch (_: Exception) {
            null
        }
    }

    fun getInvoicePdfFile(fileName: String): File = File(invoicesDir, fileName)

    fun getAttachmentFile(fileName: String): File = File(attachmentsDir, fileName)

    fun clearLocalPdfs(): Int {
        val files = invoicesDir.listFiles() ?: return 0
        var count = 0
        files.forEach { if (it.isFile && it.delete()) count++ }
        return count
    }

    fun clearLocalAttachments(): Int {
        val files = attachmentsDir.listFiles() ?: return 0
        var count = 0
        files.forEach { if (it.isFile && it.delete()) count++ }
        return count
    }

    fun wipeAllLocalData() {
        clearLocalPdfs()
        clearLocalAttachments()
        if (databaseFile.exists()) databaseFile.delete()
        setPendingSync(false)
    }

    fun isPendingSync(): Boolean = prefs.getBoolean("pending_sync", false)

    fun setPendingSync(pending: Boolean) {
        prefs.edit().putBoolean("pending_sync", pending).apply()
    }

    fun getLastSyncTime(): String = prefs.getString("last_sync_time", "") ?: ""

    fun setLastSyncTimeNow() {
        val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        prefs.edit().putString("last_sync_time", fmt.format(Date())).apply()
    }

    fun getSkippedLogin(): Boolean = prefs.getBoolean("skipped_login", false)

    fun setSkippedLogin(skipped: Boolean) {
        prefs.edit().putBoolean("skipped_login", skipped).apply()
    }

    private fun seedInitialDatabase(): DriveBillDatabase {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return DriveBillDatabase(
            business = BusinessProfile(
                shopName = "DriveBill Store",
                phone = "+91 98300 11223",
                gstin = "19AABCD1234F1Z5",
                address = "Station Road, Barasat, West Bengal",
                upiId = "",
                invoicePrefix = "DB-",
                nextInvoiceNumber = 1002,
                driveFolderName = "DriveBill_Drive"
            ),
            customers = listOf(
                Customer(id = "cust_1", name = "Rahim Textiles", phone = "+91 9831122334", address = "Barasat, WB"),
                Customer(id = "cust_2", name = "Metro Mart", phone = "+91 9748811229", address = "Kolkata, WB")
            ),
            products = listOf(
                Product(
                    id = "prod_1",
                    name = "Wireless Headphones",
                    sku = "EL-101",
                    unit = "Pcs",
                    purchasePrice = 2400.0,
                    sellingPrice = 3499.0,
                    gstRate = 12.0,
                    stock = 34,
                    hasImage = false,
                    tagColorKey = "cyan"
                ),
                Product(
                    id = "prod_2",
                    name = "Type-C Fast Charger",
                    sku = "EL-104",
                    unit = "Pcs",
                    purchasePrice = 260.0,
                    sellingPrice = 450.0,
                    gstRate = 5.0,
                    stock = 40,
                    hasImage = false,
                    tagColorKey = "peach"
                ),
                Product(
                    id = "prod_3",
                    name = "USB-C Hub 6-in-1",
                    sku = "EL-209",
                    unit = "Pcs",
                    purchasePrice = 1150.0,
                    sellingPrice = 1800.0,
                    gstRate = 18.0,
                    stock = 3,
                    hasImage = false,
                    tagColorKey = "lavender"
                )
            ),
            invoices = listOf(
                Invoice(
                    id = "inv_1001",
                    number = "DB-1001",
                    date = today,
                    customerId = "cust_1",
                    customerName = "Rahim Textiles",
                    customerPhone = "+91 9831122334",
                    items = listOf(
                        InvoiceLineItem("prod_1", "Wireless Headphones", "Pcs", 1, 2400.0, 3499.0, 12.0, null, "cyan"),
                        InvoiceLineItem("prod_2", "Type-C Fast Charger", "Pcs", 2, 260.0, 450.0, 5.0, null, "peach")
                    ),
                    isGstBill = true,
                    discount = 0.0,
                    subtotal = 4399.0,
                    gstAmount = 464.88,
                    total = 4863.88,
                    paid = 4863.88,
                    payMode = "UPI"
                )
            ),
            payments = listOf(
                PaymentRecord(
                    id = "pay_1001",
                    invoiceId = "inv_1001",
                    invoiceNumber = "DB-1001",
                    customerName = "Rahim Textiles",
                    amount = 4863.88,
                    mode = "UPI",
                    referenceNote = "Opening UPI bill",
                    date = today
                )
            )
        )
    }
}
