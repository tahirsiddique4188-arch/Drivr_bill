package com.drivebill.app.data

import androidx.annotation.Keep

@Keep
data class DriveBillDatabase(
    val schemaVersion: Int = 1,
    val lastUpdatedMillis: Long = System.currentTimeMillis(),
    val business: BusinessProfile = BusinessProfile(),
    val pdfSettings: PdfTemplateSettings = PdfTemplateSettings(),
    val dueAlertSettings: DueAlertSettings = DueAlertSettings(),
    val customers: List<Customer> = emptyList(),
    val products: List<Product> = emptyList(),
    val invoices: List<Invoice> = emptyList(),
    val payments: List<PaymentRecord> = emptyList(),
    val attachments: List<VaultAttachment> = emptyList()
)

@Keep
data class BusinessProfile(
    val shopName: String = "DriveBill Store",
    val phone: String = "+91 98300 00000",
    val gstin: String = "",
    val address: String = "Station Road, Barasat, West Bengal",
    val upiId: String = "",
    val invoicePrefix: String = "DB-",
    val nextInvoiceNumber: Int = 1001,
    val driveFolderName: String = "DriveBill_Drive",
    val shopLogoFileName: String? = null,
    val shopLogoDriveId: String? = null,
    val soundboxEnabled: Boolean = true
)

@Keep
data class PdfTemplateSettings(
    val isBrandedMode: Boolean = true, // true = Full Branded PDF, false = Plain White Cash Memo
    val autoSendWhatsApp: Boolean = true,
    val showShopLogoAndName: Boolean = true,
    val showAddressAndGstin: Boolean = true,
    val showProductImages: Boolean = true,
    val showUpiPaidStamp: Boolean = true
)

@Keep
data class Customer(
    val id: String,
    val name: String,
    val phone: String = "",
    val gstin: String = "",
    val address: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Keep
data class Product(
    val id: String,
    val name: String,
    val sku: String = "",
    val unit: String = "Pcs",
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val gstRate: Double = 5.0,
    val stock: Int = 0,
    val lowStockThreshold: Int = 5,
    val hasImage: Boolean = false,
    val imageFileName: String? = null,
    val driveImageId: String? = null,
    val tagColorKey: String = "cyan" // cyan, peach, mint, lavender, indigo
)

@Keep
data class InvoiceLineItem(
    val productId: String,
    val name: String,
    val unit: String = "Pcs",
    val qty: Int,
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val gstRate: Double = 0.0,
    val imageFileName: String? = null,
    val tagColorKey: String = "cyan"
)

@Keep
data class Invoice(
    val id: String,
    val number: String,
    val date: String,
    val customerId: String,
    val customerName: String,
    val customerPhone: String = "",
    val items: List<InvoiceLineItem>,
    val isGstBill: Boolean = true,
    val isInterStateIgst: Boolean = false,
    val discount: Double = 0.0,
    val subtotal: Double = 0.0,
    val gstAmount: Double = 0.0,
    val total: Double = 0.0,
    val paid: Double = 0.0,
    val payMode: String = "UPI",
    val pdfFileName: String? = null,
    val drivePdfId: String? = null,
    val whatsappDispatched: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val dueAmount: Double
        get() = (total - paid).coerceAtLeast(0.0)

    val netProfit: Double
        get() = items.sumOf { (it.sellingPrice - it.purchasePrice) * it.qty } - discount

    val statusLabel: String
        get() = when {
            dueAmount <= 0.5 -> "Paid"
            paid > 0.0 -> "Partial"
            else -> "Unpaid"
        }
}

@Keep
data class PaymentRecord(
    val id: String,
    val invoiceId: String?,
    val invoiceNumber: String,
    val customerName: String,
    val amount: Double,
    val mode: String,
    val referenceNote: String = "",
    val date: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Keep
data class VaultAttachment(
    val id: String,
    val fileName: String,
    val category: String, // "product", "logo", "receipt"
    val driveFileId: String? = null,
    val uploadedAtMillis: Long = System.currentTimeMillis()
)

enum class SyncStatus {
    SIGNED_OUT,
    SYNCING,
    SYNCED,
    OFFLINE_QUEUED,
    ERROR
}

data class DriveFolderIds(
    val rootFolderId: String,
    val invoicesFolderId: String,
    val attachmentsFolderId: String
)

data class DriveCleanReport(
    val deletedFilesCount: Int,
    val message: String
)

@Keep
data class DueAlertSettings(
    val enabled: Boolean = false,
    val dayOfWeek: Int = 1, // 0=Daily, 1=Mon, 2=Tue, 3=Wed, 4=Thu, 5=Fri, 6=Sat, 7=Sun
    val hourOfDay: Int = 10,
    val minute: Int = 0,
    val whatsappPhoneNumberId: String = "",
    val whatsappCloudAccessToken: String = "",
    val lastAutoRunSummary: String = "Not run yet"
)
