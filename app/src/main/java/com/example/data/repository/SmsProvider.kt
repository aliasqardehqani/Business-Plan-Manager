package com.example.data.repository

import kotlinx.coroutines.delay
import java.math.BigDecimal
import java.util.UUID

data class SmsDispatchRequest(
    val campaignId: String,
    val title: String,
    val messageBody: String,
    val recipientPhones: List<String>
)

data class SmsDispatchResult(
    val success: Boolean,
    val providerName: String,
    val batchReference: String,
    val deliveredCount: Int,
    val summary: String
)

/**
 * Provider-agnostic SMS gateway interface.
 * Swap MockSmsProvider with a real HTTP gateway adapter (Kavenegar, FarazSMS, Twilio, etc.)
 * without modifying ViewModels or UI screens. Requires zero device SMS permissions.
 */
interface SmsProvider {
    val providerName: String
    val unitCostPerSegmentToman: BigDecimal

    fun calculateSegments(messageBody: String): Int {
        val length = messageBody.length
        if (length == 0) return 0
        val hasUnicode = messageBody.any { it.code > 127 }
        return if (hasUnicode) {
            if (length <= 70) 1 else ((length + 66) / 67)
        } else {
            if (length <= 160) 1 else ((length + 152) / 153)
        }
    }

    fun calculateEstimatedCost(recipientCount: Int, messageBody: String): BigDecimal {
        if (recipientCount <= 0 || messageBody.isBlank()) return BigDecimal.ZERO
        val segments = calculateSegments(messageBody)
        return unitCostPerSegmentToman
            .multiply(BigDecimal.valueOf(segments.toLong()))
            .multiply(BigDecimal.valueOf(recipientCount.toLong()))
    }

    suspend fun dispatch(request: SmsDispatchRequest): SmsDispatchResult
}

class MockSmsProvider(
    override val unitCostPerSegmentToman: BigDecimal = BigDecimal("180")
) : SmsProvider {

    override val providerName: String = "MockSmsProvider (شبیه‌ساز پیامک)"

    override suspend fun dispatch(request: SmsDispatchRequest): SmsDispatchResult {
        delay(650L)
        if (request.recipientPhones.isEmpty()) {
            return SmsDispatchResult(
                success = false,
                providerName = providerName,
                batchReference = "",
                deliveredCount = 0,
                summary = "هیچ گیرنده‌ای برای ارسال انتخاب نشده است."
            )
        }
        val batchId = "MOCK-${UUID.randomUUID().toString().take(8).uppercase()}"
        val segments = calculateSegments(request.messageBody)
        return SmsDispatchResult(
            success = true,
            providerName = providerName,
            batchReference = batchId,
            deliveredCount = request.recipientPhones.size,
            summary = "ارسال شبیه‌سازی‌شده موفق (${request.recipientPhones.size} گیرنده، $segments بخش پیامک) • شناسه پیگیری: $batchId"
        )
    }
}
