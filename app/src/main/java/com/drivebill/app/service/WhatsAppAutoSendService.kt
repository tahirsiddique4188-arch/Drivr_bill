package com.drivebill.app.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Optional zero-touch helper: when DriveBill arms an auto-send window right after
 * UPI payment detection, this service taps WhatsApp's Send button once and returns.
 */
class WhatsAppAutoSendService : AccessibilityService() {

    companion object {
        @Volatile
        private var armedUntilMillis: Long = 0L

        fun armAutoSendWindow(durationMs: Long = 8000L) {
            armedUntilMillis = System.currentTimeMillis() + durationMs
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (System.currentTimeMillis() > armedUntilMillis) return
        val root = rootInActiveWindow ?: return

        val sendIds = listOf(
            "com.whatsapp:id/send",
            "com.whatsapp.w4b:id/send"
        )
        for (id in sendIds) {
            val nodes = root.findAccessibilityNodeInfosByViewId(id)
            val target = nodes?.firstOrNull { it.isClickable && it.isEnabled }
            if (target != null) {
                armedUntilMillis = 0L
                target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                return
            }
        }
    }

    override fun onInterrupt() {
        armedUntilMillis = 0L
    }
}
