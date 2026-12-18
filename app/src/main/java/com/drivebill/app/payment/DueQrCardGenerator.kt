package com.drivebill.app.payment

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object DueQrCardGenerator {

    fun generateDueQrPng(
        outputDir: File,
        shopName: String,
        upiId: String,
        customerName: String,
        dueAmount: Double
    ): File? {
        if (upiId.isBlank() || dueAmount <= 0.0) return null
        val uri = UpiAndWhatsAppHelper.buildUpiUri(
            upiId = upiId,
            payeeName = shopName,
            amount = dueAmount,
            note = "Due Payment $customerName"
        )
        val qr = UpiAndWhatsAppHelper.generateQrBitmap(uri, 460) ?: return null

        val w = 640
        val h = 820
        val card = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(card)
        c.drawColor(Color.rgb(243, 246, 252))

        val cardBg = Paint().apply { color = Color.WHITE; isAntiAlias = true }
        c.drawRoundRect(RectF(32f, 32f, w - 32f, h - 32f), 36f, 36f, cardBg)

        val headerPaint = Paint().apply {
            color = Color.rgb(14, 165, 233)
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.rgb(100, 116, 139)
            textSize = 21f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val amtPaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }

        c.drawText(shopName.ifBlank { "DriveBill" }, w / 2f, 96f, headerPaint)
        c.drawText("Payment Reminder for $customerName", w / 2f, 136f, subPaint)
        c.drawText(String.format(Locale.US, "Rs. %.2f", dueAmount), w / 2f, 202f, amtPaint)

        c.drawBitmap(qr, (w - qr.width) / 2f, 230f, null)
        qr.recycle()

        c.drawText("Scan with GPay, PhonePe, Paytm or BHIM", w / 2f, 730f, subPaint)
        c.drawText("UPI ID: $upiId", w / 2f, 764f, subPaint)

        val safeName = customerName.replace(Regex("[^a-zA-Z0-9]+"), "_").take(18)
        val outFile = File(outputDir, "DUE_QR_${safeName}_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { card.compress(Bitmap.CompressFormat.PNG, 95, it) }
        card.recycle()
        return outFile
    }
}
