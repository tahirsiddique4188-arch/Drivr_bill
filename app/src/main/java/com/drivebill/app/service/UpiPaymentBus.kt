package com.drivebill.app.service

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

data class DetectedUpiPayment(
    val amount: Double,
    val sourceApp: String,
    val rawText: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

object UpiPaymentBus {
    private val _payments = MutableSharedFlow<DetectedUpiPayment>(extraBufferCapacity = 8)
    val payments: SharedFlow<DetectedUpiPayment> = _payments.asSharedFlow()

    fun emitPayment(payment: DetectedUpiPayment) {
        _payments.tryEmit(payment)
    }
}
