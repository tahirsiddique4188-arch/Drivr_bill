package com.drivebill.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.Locale

/**
 * Listens for real-time UPI payment received notifications from GPay, PhonePe,
 * Paytm, BHIM, BharatPe, Amazon Pay, and Bank SMS apps.
 */
class UpiNotificationListenerService : NotificationListenerService() {

    companion object {
        private val PAYMENT_PACKAGES = setOf(
            "com.google.android.apps.nbu.paisa.user", // Google Pay
            "com.phonepe.app",                        // PhonePe
            "com.phonepe.app.business",               // PhonePe Business
            "net.one97.paytm",                        // Paytm
            "com.paytm.business",                     // Paytm for Business
            "in.org.npci.upiapp",                     // BHIM
            "com.bharatpe.app",                       // BharatPe
            "in.amazon.mShop.android.shopping",       // Amazon Pay
            "com.google.android.apps.messaging",      // Google Messages (Bank SMS)
            "com.samsung.android.messaging"           // Samsung Messages (Bank SMS)
        )

        private val AMOUNT_REGEX = Regex(
            pattern = "(?:rs\\.?|inr|₹)\\s*([0-9,]+(?:\\.[0-9]{1,2})?)",
            option = RegexOption.IGNORE_CASE
        )

        private val CREDIT_KEYWORDS = listOf("received", "credited", "paid you", "sent you", "deposited")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        if (pkg !in PAYMENT_PACKAGES) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val combined = "$title $text $bigText".trim()
        val lower = combined.lowercase(Locale.US)

        if (CREDIT_KEYWORDS.none { lower.contains(it) }) return

        val match = AMOUNT_REGEX.find(combined) ?: return
        val rawNum = match.groupValues[1].replace(",", "")
        val amount = rawNum.toDoubleOrNull() ?: return
        if (amount <= 0.0) return

        UpiPaymentBus.emitPayment(
            DetectedUpiPayment(
                amount = amount,
                sourceApp = pkg,
                rawText = combined.take(160)
            )
        )
    }
}
