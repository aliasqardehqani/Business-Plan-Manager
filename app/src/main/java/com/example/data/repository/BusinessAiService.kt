package com.example.data.repository

import android.util.Log
import com.example.core.formatCurrencyPersian
import com.example.data.model.Business
import com.example.data.model.ChatMessage
import com.example.data.model.ContentTone
import com.example.data.model.ContentType
import com.example.data.model.Customer
import com.example.data.model.MessageRole
import com.example.data.model.Product
import com.example.data.model.SmsCampaign
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import java.math.BigDecimal

private const val TAG = "BusinessAiService"
const val DEFAULT_GEMINI_MODEL = "gemini-3.8-flash"

/**
 * Authorized, read-only snapshot produced by Backend/Repository tools for a SINGLE active business.
 * The AI model never receives direct database or SQL access and only sees this tenant's scoped context.
 */
data class AuthorizedBusinessContext(
    val business: Business,
    val products: List<Product>,
    val customers: List<Customer>,
    val campaigns: List<SmsCampaign>
) {
    fun detectAuthorizedTool(userQuery: String): Pair<String, String> {
        val q = userQuery.lowercase()
        val currency = business.currency.ifBlank { "تومان" }
        val lowStock = products.filter { it.lowStockAlert() }
        val totalInventoryValue = products.fold(BigDecimal.ZERO) { acc, p -> acc.add(p.totalStockValue()) }
        val vipCustomers = customers.filter { it.segment == "VIP" }
        val totalCustomerSpent = customers.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.totalSpentDecimal()) }

        val toolName = when {
            q.contains("محصول") || q.contains("موجود") || q.contains("انبار") || q.contains("قیمت") ->
                "ابزار بررسی محصولات و انبار"
            q.contains("مشتری") || q.contains("vip") || q.contains("وفادار") ->
                "ابزار تحلیل مشتریان"
            q.contains("پیامک") || q.contains("کمپین") || q.contains("تبلیغ") || q.contains("متن") ->
                "ابزار بازاریابی و کمپین پیامکی"
            else ->
                "ابزار گزارش جامع کسب‌وکار"
        }

        val productLines = products.take(25).joinToString("\n") { p ->
            "- ${p.name} | دسته: ${p.category.ifBlank { "عمومی" }} | قیمت: ${formatCurrencyPersian(p.priceDecimal(), currency)} | موجودی: ${p.stockQuantity} (آستانه هشدار: ${p.lowStockThreshold})${if (p.lowStockAlert()) " [کم‌موجود]" else ""}"
        }.ifBlank { "هیچ محصولی ثبت نشده است." }

        val customerLines = customers.take(25).joinToString("\n") { c ->
            "- ${c.fullName} | گروه: ${c.segmentEnum().persianLabel} | مجموع خرید: ${formatCurrencyPersian(c.totalSpentDecimal(), currency)}"
        }.ifBlank { "هیچ مشتری‌ای ثبت نشده است." }

        val campaignLines = campaigns.take(10).joinToString("\n") { c ->
            "- ${c.title} | وضعیت: ${c.statusEnum().persianLabel} | گیرندگان: ${c.recipientCount}"
        }.ifBlank { "هیچ کمپین پیامکی ثبت نشده است." }

        val contextBlock = buildString {
            appendLine("=== اطلاعات مجاز کسب‌وکار فعال (فقط خواندنی) ===")
            appendLine("نام کسب‌وکار: ${business.name}")
            appendLine("حوزه فعالیت: ${business.industry}")
            appendLine("واحد پول: $currency")
            appendLine("تعداد کل محصولات: ${products.size} | تعداد کم‌موجود: ${lowStock.size}")
            appendLine("ارزش کل موجودی انبار: ${formatCurrencyPersian(totalInventoryValue, currency)}")
            appendLine("تعداد کل مشتریان: ${customers.size} | مشتریان ویژه VIP: ${vipCustomers.size}")
            appendLine("مجموع خرید ثبت‌شده مشتریان: ${formatCurrencyPersian(totalCustomerSpent, currency)}")
            appendLine("تعداد کمپین‌های پیامکی: ${campaigns.size}")
            appendLine()
            appendLine("فهرست محصولات:")
            appendLine(productLines)
            appendLine()
            appendLine("فهرست مشتریان:")
            appendLine(customerLines)
            appendLine()
            appendLine("کمپین‌های اخیر:")
            appendLine(campaignLines)
        }

        return toolName to contextBlock
    }
}

sealed interface AiStreamEvent {
    data class Chunk(val accumulatedText: String, val toolUsed: String) : AiStreamEvent
    data class Completed(val fullText: String, val toolUsed: String, val estimatedTokens: Long) : AiStreamEvent
}

interface BusinessAiProvider {
    val modelName: String
    fun streamAssistantReply(
        context: AuthorizedBusinessContext,
        history: List<ChatMessage>,
        userPrompt: String
    ): Flow<AiStreamEvent>

    fun streamMarketingContent(
        business: Business,
        contentType: ContentType,
        tone: ContentTone,
        brief: String,
        featuredProduct: Product?
    ): Flow<AiStreamEvent>

    fun streamExecutiveInsight(
        context: AuthorizedBusinessContext
    ): Flow<AiStreamEvent>
}

class FirebaseGeminiAiProvider : BusinessAiProvider {

    override val modelName: String = DEFAULT_GEMINI_MODEL

    // Lazy initialization ensures Firebase.ai is only evaluated after App Check setup
    private val model by lazy {
        Firebase.ai.generativeModel(modelName = modelName)
    }

    override fun streamAssistantReply(
        context: AuthorizedBusinessContext,
        history: List<ChatMessage>,
        userPrompt: String
    ): Flow<AiStreamEvent> = flow {
        val (toolUsed, businessData) = context.detectAuthorizedTool(userPrompt)
        val systemInstructions = buildString {
            appendLine("تو «دستیار هوشمند کسب‌وکار» هستی و به زبان فارسی روان، حرفه‌ای، دقیق و کاربردی پاسخ می‌دهی.")
            appendLine("قوانین امنیتی و اجرایی:")
            appendLine("1. فقط بر اساس داده‌های مجاز زیر برای همین کسب‌وکار پاسخ بده و هیچ عددی را حدس نزن یا جعل نکن.")
            appendLine("2. اگر کاربر خواست پیامک ارسال کند یا تغییری در دیتابیس بدهد، متن یا پیشنهاد دقیق را آماده کن و یادآوری کن که اجرای نهایی عملیات حساس فقط پس از تأیید صریح کاربر در بخش کمپین پیامکی یا مدیریت انجام می‌شود.")
            appendLine("3. پاسخ‌ها را ساختاریافته، خوانا و کوتاه تا متوسط با بولت‌پوینت‌های شفاف ارائه بده.")
            appendLine()
            appendLine(businessData)
        }

        val chatHistory = history.takeLast(8).map { msg ->
            content(role = if (msg.roleEnum() == MessageRole.USER) "user" else "model") {
                text(msg.content)
            }
        }

        val fullPrompt = "$systemInstructions\n\nسؤال یا درخواست فعلی صاحب کسب‌وکار:\n$userPrompt"
        val accumulated = StringBuilder()

        try {
            withTimeout(60_000L) {
                val chat = model.startChat(history = chatHistory)
                chat.sendMessageStream(fullPrompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(AiStreamEvent.Chunk(accumulated.toString(), toolUsed))
                    }
                }
            }
            val resultText = accumulated.toString().trim()
            if (resultText.isBlank()) {
                throw IllegalStateException("پاسخ خالی از سرویس هوش مصنوعی دریافت شد.")
            }
            val estimatedTokens = ((fullPrompt.length + resultText.length) / 4L).coerceAtLeast(50L)
            emit(AiStreamEvent.Completed(resultText, toolUsed, estimatedTokens))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Assistant stream timed out", e)
            throw IllegalStateException("پاسخ هوش مصنوعی بیش از ۶۰ ثانیه طول کشید. لطفاً دوباره تلاش کنید.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Assistant stream failed", e)
            throw e
        }
    }

    override fun streamMarketingContent(
        business: Business,
        contentType: ContentType,
        tone: ContentTone,
        brief: String,
        featuredProduct: Product?
    ): Flow<AiStreamEvent> = flow {
        val productContext = featuredProduct?.let {
            "محصول منتخب: ${it.name} | قیمت: ${formatCurrencyPersian(it.priceDecimal(), business.currency)} | توضیحات: ${it.description.ifBlank { "ندارد" }}"
        } ?: "محصول خاصی انتخاب نشده است."

        val prompt = buildString {
            appendLine("تو یک کپی‌رایتر ارشد فارسی‌زبان برای پلتفرم SaaS مدیریت کسب‌وکار هستی.")
            appendLine("اطلاعات کسب‌وکار: ${business.name} (حوزه: ${business.industry})")
            appendLine(productContext)
            appendLine("نوع محتوای درخواستی: ${contentType.persianLabel}")
            appendLine("لحن نوشتار: ${tone.persianLabel}")
            appendLine("توضیحات و هدف کمپین: $brief")
            if (contentType == ContentType.SMS_COPY) {
                appendLine("قید مهم: متن پیامک باید کوتاه، اثرگذار و حداکثر در ۱۴۰ کاراکتر با دعوت به اقدام (CTA) واضح نوشته شود.")
            } else {
                appendLine("متن را آماده انتشار، تمیز، حرفه‌ای و بدون توضیح اضافی تولید کن.")
            }
        }

        val accumulated = StringBuilder()
        try {
            withTimeout(60_000L) {
                model.generateContentStream(prompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(AiStreamEvent.Chunk(accumulated.toString(), "تولید محتوای هوش مصنوعی"))
                    }
                }
            }
            val resultText = accumulated.toString().trim()
            if (resultText.isBlank()) {
                throw IllegalStateException("محتوایی تولید نشد. لطفاً دوباره تلاش کنید.")
            }
            val estimatedTokens = ((prompt.length + resultText.length) / 4L).coerceAtLeast(40L)
            emit(AiStreamEvent.Completed(resultText, "تولید محتوای هوش مصنوعی", estimatedTokens))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Marketing content generation timed out", e)
            throw IllegalStateException("تولید محتوا بیش از ۶۰ ثانیه طول کشید. لطفاً دوباره تلاش کنید.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Marketing content generation failed", e)
            throw e
        }
    }

    override fun streamExecutiveInsight(
        context: AuthorizedBusinessContext
    ): Flow<AiStreamEvent> = flow {
        val (_, businessData) = context.detectAuthorizedTool("گزارش جامع")
        val prompt = buildString {
            appendLine("تو مشاور ارشد مدیریت و تحلیلگر کسب‌وکار هستی.")
            appendLine("بر اساس داده‌های واقعی زیر، یک گزارش تحلیلی کوتاه و مدیریتی به زبان فارسی شامل این ۴ بخش بنویس:")
            appendLine("۱) ارزیابی وضعیت موجودی و هشدارهای کم‌موجودی")
            appendLine("۲) تحلیل ترکیب مشتریان و فرصت افزایش فروش")
            appendLine("۳) پیشنهاد یک کمپین بازاریابی/پیامکی فوری و هدفمند")
            appendLine("۴) دو اقدام اولویت‌دار برای هفته آینده")
            appendLine()
            appendLine(businessData)
        }

        val accumulated = StringBuilder()
        try {
            withTimeout(60_000L) {
                model.generateContentStream(prompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(AiStreamEvent.Chunk(accumulated.toString(), "تحلیل هوشمند مدیریتی"))
                    }
                }
            }
            val resultText = accumulated.toString().trim()
            if (resultText.isBlank()) {
                throw IllegalStateException("تحلیلی دریافت نشد.")
            }
            val estimatedTokens = ((prompt.length + resultText.length) / 4L).coerceAtLeast(60L)
            emit(AiStreamEvent.Completed(resultText, "تحلیل هوشمند مدیریتی", estimatedTokens))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Executive insight timed out", e)
            throw IllegalStateException("تحلیل هوشمند بیش از ۶۰ ثانیه طول کشید.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Executive insight failed", e)
            throw e
        }
    }
}
