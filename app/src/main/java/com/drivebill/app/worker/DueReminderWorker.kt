package com.drivebill.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.drivebill.app.data.DueAlertSettings
import com.drivebill.app.data.LocalVaultStore
import com.drivebill.app.payment.DueQrCardGenerator
import com.drivebill.app.service.WhatsAppCloudApiClient
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Runs automatically on the user's selected schedule.
 * Checks every customer with pending dues, generates their exact-amount Dynamic UPI QR PNG,
 * and dispatches reminders one-by-one silently via WhatsApp Cloud API without opening WhatsApp.
 */
class DueReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val UNIQUE_WORK_NAME = "drivebill_auto_due_alerts"

        fun scheduleOrCancel(context: Context, settings: DueAlertSettings) {
            val wm = WorkManager.getInstance(context)
            if (!settings.enabled) {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }

            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, settings.hourOfDay)
                set(Calendar.MINUTE, settings.minute)
                set(Calendar.SECOND, 0)
                if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
            }
            val initialDelayMs = (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)

            val request = PeriodicWorkRequestBuilder<DueReminderWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
                .build()

            wm.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }

    override suspend fun doWork(): Result {
        val store = LocalVaultStore(applicationContext)
        val db = store.loadDatabase()
        val alert = db.dueAlertSettings
        if (!alert.enabled) return Result.success()

        // Check selected day of week (0 = Daily, 1=Mon .. 7=Sun)
        if (alert.dayOfWeek != 0) {
            val calDay = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
            val mappedDay = if (calDay == Calendar.SUNDAY) 7 else calDay - 1
            if (mappedDay != alert.dayOfWeek) {
                return Result.success()
            }
        }

        val summary = executeDueDispatch(applicationContext, store)
        val updated = db.copy(dueAlertSettings = alert.copy(lastAutoRunSummary = summary))
        store.saveDatabase(updated, markPendingSync = true)
        return Result.success()
    }
}

suspend fun executeDueDispatch(context: Context, store: LocalVaultStore): String {
    val db = store.loadDatabase()
    val alert = db.dueAlertSettings
    val cloudClient = WhatsAppCloudApiClient()
    val hasCloudApi = alert.whatsappPhoneNumberId.isNotBlank() && alert.whatsappCloudAccessToken.isNotBlank()

    val dueCustomers = db.customers.mapNotNull { cust ->
        val due = db.invoices.filter { it.customerId == cust.id }.sumOf { it.dueAmount }
        if (due > 0.5 && cust.phone.isNotBlank()) cust to due else null
    }

    if (dueCustomers.isEmpty()) {
        return "No pending dues found (${SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(Date())})"
    }

    if (!hasCloudApi) {
        return "${dueCustomers.size} due customer(s) ready. Add WhatsApp Cloud API keys in Settings for silent background sending."
    }

    var sentCount = 0
    for ((cust, dueAmt) in dueCustomers) {
        val msg = buildString {
            appendLine("Hello ${cust.name},")
            appendLine("Payment Reminder from ${db.business.shopName}.")
            appendLine("Total Pending Due: Rs.${String.format(Locale.US, "%.2f", dueAmt)}.")
            if (db.business.upiId.isNotBlank()) {
                append("Scan the attached Dynamic UPI QR to pay instantly (auto-verified).")
            }
        }
        val qrFile = DueQrCardGenerator.generateDueQrPng(
            outputDir = context.cacheDir,
            shopName = db.business.shopName,
            upiId = db.business.upiId,
            customerName = cust.name,
            dueAmount = dueAmt
        )

        val ok = runCatching {
            if (qrFile != null && qrFile.exists()) {
                cloudClient.sendImageWithCaptionSilently(
                    phoneNumberId = alert.whatsappPhoneNumberId,
                    accessToken = alert.whatsappCloudAccessToken,
                    customerPhone = cust.phone,
                    imageFile = qrFile,
                    caption = msg
                )
            } else {
                cloudClient.sendTextSilently(
                    phoneNumberId = alert.whatsappPhoneNumberId,
                    accessToken = alert.whatsappCloudAccessToken,
                    customerPhone = cust.phone,
                    message = msg
                )
            }
        }.getOrDefault(false)

        if (ok) sentCount++
        qrFile?.delete()
        delay(1800) // Polite one-by-one stagger
    }

    val stamp = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date())
    return "Sent $sentCount/${dueCustomers.size} silent due alerts ($stamp)"
}
