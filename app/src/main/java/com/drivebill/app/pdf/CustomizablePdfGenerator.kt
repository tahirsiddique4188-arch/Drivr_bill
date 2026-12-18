package com.drivebill.app.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.drivebill.app.data.BusinessProfile
import com.drivebill.app.data.Invoice
import com.drivebill.app.data.PdfTemplateSettings
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object CustomizablePdfGenerator {

    fun generateInvoicePdf(
        outputDir: File,
        attachmentsDir: File,
        business: BusinessProfile,
        settings: PdfTemplateSettings,
        invoice: Invoice
    ): File {
        val safeCust = invoice.customerName.replace(Regex("[^a-zA-Z0-9]+"), "_").take(22)
        val suffix = if (settings.isBrandedMode) "TAX" else "MEMO"
        val fileName = "${invoice.number}_${safeCust}_${suffix}.pdf"
        val outFile = File(outputDir, fileName)

        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val c = page.canvas

        val darkText = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 11f
            isAntiAlias = true
        }
        val boldText = Paint(darkText).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedText = Paint().apply {
            color = Color.rgb(100, 116, 139)
            textSize = 9.5f
            isAntiAlias = true
        }
        val rightText = Paint(darkText).apply { textAlign = Paint.Align.RIGHT }
        val rightBold = Paint(boldText).apply { textAlign = Paint.Align.RIGHT }

        var y = 44f

        if (!settings.isBrandedMode) {
            // =================================================================
            // PLAIN WHITE BILL ("SADA BILL" / CASH MEMO)
            // =================================================================
            val titlePaint = Paint(boldText).apply { textSize = 17f }
            c.drawText("CASH MEMO / BILL", 36f, y, titlePaint)
            y += 20f
            c.drawText("Bill No: ${invoice.number}    Date: ${invoice.date}", 36f, y, mutedText)
            y += 16f
            c.drawText("Customer: ${invoice.customerName}  ${invoice.customerPhone}", 36f, y, darkText)
            y += 22f
        } else {
            // =================================================================
            // FULL BRANDED PDF (LOGO, SHOP NAME, ADDRESS, GSTIN, PRODUCT IMAGES)
            // =================================================================
            val titlePaint = Paint(boldText).apply { textSize = 18f; color = Color.rgb(30, 41, 59) }
            c.drawText(if (invoice.isGstBill) "TAX INVOICE" else "INVOICE", 36f, y, titlePaint)
            c.drawText("Bill No: ${invoice.number}", 559f, y - 4f, rightBold)
            c.drawText("Date: ${invoice.date}", 559f, y + 11f, Paint(mutedText).apply { textAlign = Paint.Align.RIGHT })
            y += 24f

            if (settings.showShopLogoAndName) {
                var textStartX = 36f
                val logoFile = business.shopLogoFileName?.let { File(attachmentsDir, it) }
                if (logoFile != null && logoFile.exists()) {
                    loadScaledBitmap(logoFile, 46, 46)?.let { bmp ->
                        c.drawBitmap(bmp, null, RectF(36f, y - 12f, 82f, y + 34f), null)
                        bmp.recycle()
                        textStartX = 94f
                    }
                }
                val shopPaint = Paint(boldText).apply { textSize = 15f; color = Color.rgb(14, 165, 233) }
                c.drawText(business.shopName.ifBlank { "DriveBill Store" }, textStartX, y + 4f, shopPaint)
                y += 18f
                if (settings.showAddressAndGstin) {
                    c.drawText("${business.address}  |  Ph: ${business.phone}", textStartX, y, mutedText)
                    y += 14f
                    if (business.gstin.isNotBlank()) {
                        c.drawText("GSTIN: ${business.gstin}", textStartX, y, mutedText)
                        y += 14f
                    }
                }
                y += 10f
            } else if (settings.showAddressAndGstin) {
                c.drawText("${business.address}  |  Ph: ${business.phone}", 36f, y, mutedText)
                y += 14f
                if (business.gstin.isNotBlank()) {
                    c.drawText("GSTIN: ${business.gstin}", 36f, y, mutedText)
                    y += 14f
                }
            }

            c.drawText("Bill To: ${invoice.customerName}  ${invoice.customerPhone}", 36f, y + 4f, boldText)
            y += 22f
        }

        // Table Header
        val headerBg = Paint().apply { color = if (settings.isBrandedMode) Color.rgb(241, 245, 249) else Color.rgb(248, 250, 252) }
        c.drawRect(36f, y - 15f, 559f, y + 9f, headerBg)
        val showImgCol = settings.isBrandedMode && settings.showProductImages
        c.drawText("Item", if (showImgCol) 82f else 42f, y, boldText)
        c.drawText("Qty", 360f, y, rightBold)
        c.drawText("Rate", 440f, y, rightBold)
        c.drawText("Amount", 552f, y, rightBold)
        y += 24f

        val rowDivider = Paint().apply { color = Color.rgb(226, 232, 240); strokeWidth = 0.8f }

        invoice.items.forEach { item ->
            val lineBase = item.qty * item.sellingPrice
            val rowHeight = if (showImgCol) 40f else 22f

            if (showImgCol) {
                val imgFile = item.imageFileName?.let { File(attachmentsDir, it) }
                if (imgFile != null && imgFile.exists()) {
                    loadScaledBitmap(imgFile, 30, 30)?.let { bmp ->
                        c.drawBitmap(bmp, null, RectF(42f, y - 14f, 72f, y + 16f), null)
                        bmp.recycle()
                    }
                } else {
                    val badgeBg = Paint().apply { color = Color.rgb(224, 242, 254) }
                    c.drawRoundRect(RectF(42f, y - 14f, 72f, y + 16f), 6f, 6f, badgeBg)
                    val initials = item.name.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("")
                    val initPaint = Paint(boldText).apply {
                        color = Color.rgb(2, 132, 199)
                        textSize = 10f
                        textAlign = Paint.Align.CENTER
                    }
                    c.drawText(initials.ifBlank { "IT" }, 57f, y + 5f, initPaint)
                }
            }

            c.drawText(item.name.take(34), if (showImgCol) 82f else 42f, y + 2f, darkText)
            if (settings.isBrandedMode && invoice.isGstBill && settings.showAddressAndGstin) {
                c.drawText("GST ${item.gstRate.toInt()}%  |  ${item.unit}", if (showImgCol) 82f else 42f, y + 14f, mutedText)
            }
            c.drawText("${item.qty}", 360f, y + 2f, rightText)
            c.drawText(String.format(Locale.US, "%.2f", item.sellingPrice), 440f, y + 2f, rightText)
            c.drawText(String.format(Locale.US, "%.2f", lineBase), 552f, y + 2f, rightText)

            y += rowHeight
            c.drawLine(36f, y - 12f, 559f, y - 12f, rowDivider)
        }

        y += 8f
        c.drawText("Subtotal:", 380f, y, darkText)
        c.drawText(String.format(Locale.US, "INR %.2f", invoice.subtotal), 552f, y, rightText)
        y += 17f

        if (invoice.isGstBill && (!settings.isBrandedMode || settings.showAddressAndGstin)) {
            if (invoice.isInterStateIgst) {
                c.drawText("IGST:", 380f, y, darkText)
                c.drawText(String.format(Locale.US, "INR %.2f", invoice.gstAmount), 552f, y, rightText)
                y += 17f
            } else {
                val half = invoice.gstAmount / 2.0
                c.drawText("CGST:", 380f, y, darkText)
                c.drawText(String.format(Locale.US, "INR %.2f", half), 552f, y, rightText)
                y += 16f
                c.drawText("SGST:", 380f, y, darkText)
                c.drawText(String.format(Locale.US, "INR %.2f", half), 552f, y, rightText)
                y += 17f
            }
        }

        if (invoice.discount > 0.0) {
            c.drawText("Discount:", 380f, y, darkText)
            c.drawText(String.format(Locale.US, "- INR %.2f", invoice.discount), 552f, y, rightText)
            y += 17f
        }

        val grandPaint = Paint(rightBold).apply { textSize = 14f; color = Color.rgb(15, 23, 42) }
        c.drawText("Grand Total:", 380f, y + 4f, Paint(boldText).apply { textSize = 13f })
        c.drawText(String.format(Locale.US, "INR %.2f", invoice.total), 552f, y + 4f, grandPaint)
        y += 22f

        c.drawText("Paid (${invoice.payMode}):", 380f, y, darkText)
        c.drawText(String.format(Locale.US, "INR %.2f", invoice.paid), 552f, y, rightText)
        y += 16f
        if (invoice.dueAmount > 0.5) {
            c.drawText("Balance Due:", 380f, y, boldText)
            c.drawText(String.format(Locale.US, "INR %.2f", invoice.dueAmount), 552f, y, rightBold)
        }

        // PAID Stamp
        if (settings.isBrandedMode && settings.showUpiPaidStamp && invoice.dueAmount <= 0.5) {
            val stampBorder = Paint().apply {
                color = Color.rgb(16, 185, 129)
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                isAntiAlias = true
            }
            val stampText = Paint().apply {
                color = Color.rgb(16, 185, 129)
                textSize = 16f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
            c.drawRoundRect(RectF(42f, y - 28f, 152f, y + 8f), 8f, 8f, stampBorder)
            c.drawText("PAID • ${invoice.payMode}", 97f, y - 4f, stampText)
        }

        c.drawText("Generated by DriveBill • Synced to Google Drive", 36f, 812f, mutedText)

        pdf.finishPage(page)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    private fun loadScaledBitmap(file: File, maxW: Int, maxH: Int): Bitmap? {
        return try {
            val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return null
            Bitmap.createScaledBitmap(bmp, maxW, maxH, true).also {
                if (it != bmp) bmp.recycle()
            }
        } catch (_: Exception) {
            null
        }
    }
}
