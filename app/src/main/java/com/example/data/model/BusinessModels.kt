package com.example.data.model

import androidx.annotation.Keep
import com.example.core.parseDecimalSafe
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.math.BigDecimal

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class BusinessRole(val persianLabel: String) {
    OWNER("مالک اصلی"),
    MANAGER("مدیر"),
    STAFF("کارشناس");

    companion object {
        fun fromRaw(raw: String?): BusinessRole =
            entries.firstOrNull { it.name == raw } ?: OWNER
    }
}

enum class CustomerSegment(val persianLabel: String) {
    VIP("ویژه (VIP)"),
    REGULAR("مشتری عادی"),
    NEW("مشتری جدید"),
    INACTIVE("غیرفعال");

    companion object {
        fun fromRaw(raw: String?): CustomerSegment =
            entries.firstOrNull { it.name == raw } ?: REGULAR
    }
}

enum class MessageRole {
    USER,
    ASSISTANT;

    companion object {
        fun fromRaw(raw: String?): MessageRole =
            entries.firstOrNull { it.name == raw } ?: USER
    }
}

enum class ContentType(val persianLabel: String) {
    INSTAGRAM("کپشن اینستاگرام"),
    SMS_COPY("متن پیامک تبلیغاتی"),
    PRODUCT_DESC("توضیحات محصول"),
    PROMO_OFFER("پیشنهاد و کمپین تخفیف");

    companion object {
        fun fromRaw(raw: String?): ContentType =
            entries.firstOrNull { it.name == raw } ?: INSTAGRAM
    }
}

enum class ContentTone(val persianLabel: String) {
    PROFESSIONAL("حرفه‌ای و رسمی"),
    FRIENDLY("صمیمی و گرم"),
    LUXURY("لوکس و خاص"),
    URGENT("فوری و ترغیب‌کننده");

    companion object {
        fun fromRaw(raw: String?): ContentTone =
            entries.firstOrNull { it.name == raw } ?: PROFESSIONAL
    }
}

enum class CampaignStatus(val persianLabel: String) {
    DRAFT("پیش‌نویس"),
    SENT("ارسال‌شده"),
    FAILED("ناموفق");

    companion object {
        fun fromRaw(raw: String?): CampaignStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class AiFeature(val persianLabel: String) {
    ASSISTANT_CHAT("دستیار گفتگو"),
    CONTENT_GENERATION("تولید محتوا"),
    BUSINESS_INSIGHT("تحلیل هوشمند");

    companion object {
        fun fromRaw(raw: String?): AiFeature =
            entries.firstOrNull { it.name == raw } ?: ASSISTANT_CHAT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val activeBusinessId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Business(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val industry: String = "",
    val phone: String = "",
    val currency: String = "تومان",
    val description: String = "",
    val role: String = BusinessRole.OWNER.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): BusinessRole = BusinessRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val name: String = "",
    val sku: String = "",
    val category: String = "",
    val priceText: String = "0",
    val stockQuantity: Long = 0L,
    val lowStockThreshold: Long = 5L,
    val description: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun priceDecimal(): BigDecimal = parseDecimalSafe(priceText)
    fun totalStockValue(): BigDecimal = priceDecimal().multiply(BigDecimal.valueOf(stockQuantity.coerceAtLeast(0L)))
    fun lowStockAlert(): Boolean = stockQuantity <= lowStockThreshold
}

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val fullName: String = "",
    val phone: String = "",
    val email: String = "",
    val segment: String = CustomerSegment.REGULAR.name,
    val totalSpentText: String = "0",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun segmentEnum(): CustomerSegment = CustomerSegment.fromRaw(segment)
    fun totalSpentDecimal(): BigDecimal = parseDecimalSafe(totalSpentText)
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val title: String = "",
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val conversationId: String = "",
    val ownerId: String = "",
    val role: String = MessageRole.USER.name,
    val content: String = "",
    val toolUsed: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun roleEnum(): MessageRole = MessageRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class GeneratedContent(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val contentType: String = ContentType.INSTAGRAM.name,
    val tone: String = ContentTone.PROFESSIONAL.name,
    val promptSummary: String = "",
    val generatedText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun contentTypeEnum(): ContentType = ContentType.fromRaw(contentType)
    fun toneEnum(): ContentTone = ContentTone.fromRaw(tone)
}

@Keep
@IgnoreExtraProperties
data class SmsCampaign(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val title: String = "",
    val messageBody: String = "",
    val providerName: String = "MockSmsProvider",
    val status: String = CampaignStatus.DRAFT.name,
    val recipientCount: Long = 0L,
    val recipientPreview: List<String> = emptyList(),
    val estimatedCostText: String = "0",
    val deliverySummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): CampaignStatus = CampaignStatus.fromRaw(status)
    fun estimatedCostDecimal(): BigDecimal = parseDecimalSafe(estimatedCostText)
}

@Keep
@IgnoreExtraProperties
data class AiUsageLog(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val feature: String = AiFeature.ASSISTANT_CHAT.name,
    val modelName: String = "",
    val estimatedTokens: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun featureEnum(): AiFeature = AiFeature.fromRaw(feature)
}

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val ownerId: String = "",
    val actionType: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
