package com.drivebill.app.payment

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.drivebill.app.service.WhatsAppAutoSendService
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.Locale

object UpiAndWhatsAppHelper {

    fun buildUpiUri(upiId: String, payeeName: String, amount: Double, note: String): String {
        val pa = URLEncoder.encode(upiId.trim(), "UTF-8")
        val pn = URLEncoder.encode(payeeName.trim().ifBlank { "DriveBill" }, "UTF-8")
        val tn = URLEncoder.encode(note.trim().ifBlank { "Invoice Payment" }, "UTF-8")
        val am = String.format(Locale.US, "%.2f", amount.coerceAtLeast(0.0))
        return "upi://pay?pa=$pa&pn=$pn&am=$am&cu=INR&tn=$tn"
    }

    fun generateQrBitmap(content: String, sizePx: Int = 520): Bitmap? {
        return try {
            val hints = mapOf(EncodeHintType.MARGIN to 1)
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        } catch (_: Exception) {
            null
        }
    }

    fun normalizeIndiaPhone(phone: String): String {
        val digits = phone.replace(Regex("[^0-9]"), "")
        return when {
            digits.length == 10 -> "91$digits"
            else -> digits
        }
    }

    /**
     * Dispatches the generated PDF + billing message directly to the customer's WhatsApp chat.
     * If WhatsAppAutoSendService (Accessibility) is enabled, it automatically taps Send.
     */
    fun sendPdfToCustomerWhatsApp(
        context: Context,
        customerPhone: String,
        pdfFile: File,
        captionMessage: String
    ) {
        if (!pdfFile.exists()) return
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val cleanPhone = normalizeIndiaPhone(customerPhone)

        // Arm optional zero-touch auto-tap if accessibility service is active
        WhatsAppAutoSendService.armAutoSendWindow()

        val waPackage = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            try {
                context.packageManager.getPackageInfo(pkg, 0)
                true
            } catch (_: Exception) {
                false
            }
        }

        if (waPackage != null && cleanPhone.isNotBlank()) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                setPackage(waPackage)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, captionMessage)
                putExtra("jid", "$cleanPhone@s.whatsapp.net")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
                return
            } catch (_: Exception) {
            }
        }

        // Fallback to standard Android share sheet
        val chooser = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, captionMessage)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            },
            "Send Invoice PDF"
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(chooser)
    }

    fun openWhatsAppReminder(context: Context, phone: String, message: String) {
        val clean = normalizeIndiaPhone(phone)
        val uri = Uri.parse("https://wa.me/$clean?text=${URLEncoder.encode(message, "UTF-8")}")
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun printPdfDocument(context: Context, pdfFile: File, jobName: String) {
        if (!pdfFile.exists()) return
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }
}
