package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.core.sanitizeDecimalInput
import com.example.data.model.ActivityLog
import com.example.data.model.AiFeature
import com.example.data.model.AiUsageLog
import com.example.data.model.Business
import com.example.data.model.BusinessRole
import com.example.data.model.CampaignStatus
import com.example.data.model.ChatMessage
import com.example.data.model.ContentTone
import com.example.data.model.ContentType
import com.example.data.model.Conversation
import com.example.data.model.Customer
import com.example.data.model.CustomerSegment
import com.example.data.model.GeneratedContent
import com.example.data.model.MessageRole
import com.example.data.model.Product
import com.example.data.model.SmsCampaign
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.math.BigDecimal
import java.math.RoundingMode

class BusinessAssistantRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("کاربر باید ابتدا با حساب گوگل وارد شود.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun businessesCol(uid: String) = userDoc(uid).collection("businesses")
    private fun businessDoc(uid: String, businessId: String) = businessesCol(uid).document(businessId)

    private fun normalizeDecimalForRules(raw: String): String {
        val cleaned = sanitizeDecimalInput(raw)
        return try {
            val bd = BigDecimal(cleaned).max(BigDecimal.ZERO)
                .setScale(4, RoundingMode.HALF_UP)
                .stripTrailingZeros()
            val plain = bd.toPlainString()
            if (plain == "-0" || plain.isBlank()) "0" else plain
        } catch (_: Exception) {
            "0"
        }
    }

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- REALTIME OBSERVATION STREAMS ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(userId, OperationType.GET, path)
        )
    }

    fun observeBusinesses(userId: String): Flow<List<Business>> = flow {
        val path = "users/$userId/businesses"
        emitAll(
            businessesCol(userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(Business::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeProducts(userId: String, businessId: String): Flow<List<Product>> = flow {
        val path = "users/$userId/businesses/$businessId/products"
        emitAll(
            businessDoc(userId, businessId).collection("products")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeCustomers(userId: String, businessId: String): Flow<List<Customer>> = flow {
        val path = "users/$userId/businesses/$businessId/customers"
        emitAll(
            businessDoc(userId, businessId).collection("customers")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(Customer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeConversations(userId: String, businessId: String): Flow<List<Conversation>> = flow {
        val path = "users/$userId/businesses/$businessId/conversations"
        emitAll(
            businessDoc(userId, businessId).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeMessages(userId: String, businessId: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        val path = "users/$userId/businesses/$businessId/conversations/$conversationId/messages"
        emitAll(
            businessDoc(userId, businessId)
                .collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeGeneratedContents(userId: String, businessId: String): Flow<List<GeneratedContent>> = flow {
        val path = "users/$userId/businesses/$businessId/content_generations"
        emitAll(
            businessDoc(userId, businessId).collection("content_generations")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(GeneratedContent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeSmsCampaigns(userId: String, businessId: String): Flow<List<SmsCampaign>> = flow {
        val path = "users/$userId/businesses/$businessId/sms_campaigns"
        emitAll(
            businessDoc(userId, businessId).collection("sms_campaigns")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(SmsCampaign::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeAiUsageLogs(userId: String, businessId: String): Flow<List<AiUsageLog>> = flow {
        val path = "users/$userId/businesses/$businessId/ai_usage_logs"
        emitAll(
            businessDoc(userId, businessId).collection("ai_usage_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { it.toObjects(AiUsageLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeActivityLogs(userId: String, businessId: String): Flow<List<ActivityLog>> = flow {
        val path = "users/$userId/businesses/$businessId/activity_logs"
        emitAll(
            businessDoc(userId, businessId).collection("activity_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(40)
                .snapshots()
                .map { it.toObjects(ActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    // --- USER PROFILE ---

    suspend fun ensureUserProfile(displayName: String, email: String): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            val safeName = displayName.trim().ifBlank { "مدیر کسب‌وکار" }.take(100)
            val safeEmail = email.trim().take(150)
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setActiveBusiness(businessId: String): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "activeBusinessId" to businessId.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- BUSINESS CRUD ---

    suspend fun createBusiness(
        name: String,
        industry: String,
        phone: String,
        currency: String,
        description: String
    ): Result<String> {
        var path = "users/unauthenticated/businesses"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            val cleanIndustry = industry.trim().take(60)
            val cleanCurrency = currency.trim().ifBlank { "تومان" }.take(20)
            require(cleanName.isNotEmpty()) { "نام کسب‌وکار الزامی است." }
            require(cleanIndustry.isNotEmpty()) { "حوزه فعالیت الزامی است." }

            val ref = businessesCol(uid).document()
            path = ref.path
            val payload = mapOf<String, Any?>(
                "ownerId" to uid,
                "name" to cleanName,
                "industry" to cleanIndustry,
                "phone" to phone.trim().take(30).ifBlank { null },
                "currency" to cleanCurrency,
                "description" to description.trim().take(500).ifBlank { null },
                "role" to BusinessRole.OWNER.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            ref.set(payload).await()
            setActiveBusiness(ref.id)
            logActivityInternal(uid, ref.id, "BUSINESS_CREATED", "کسب‌وکار «$cleanName» ایجاد شد")
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBusiness(
        businessId: String,
        name: String,
        industry: String,
        phone: String,
        currency: String,
        description: String
    ): Result<Unit> {
        var path = "users/unauthenticated/businesses/$businessId"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            val cleanIndustry = industry.trim().take(60)
            val cleanCurrency = currency.trim().ifBlank { "تومان" }.take(20)
            require(cleanName.isNotEmpty()) { "نام کسب‌وکار الزامی است." }
            require(cleanIndustry.isNotEmpty()) { "حوزه فعالیت الزامی است." }

            val ref = businessDoc(uid, businessId)
            path = ref.path
            val updates = mapOf<String, Any>(
                "name" to cleanName,
                "industry" to cleanIndustry,
                "phone" to phone.trim().take(30),
                "currency" to cleanCurrency,
                "description" to description.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            logActivityInternal(uid, businessId, "BUSINESS_UPDATED", "اطلاعات کسب‌وکار «$cleanName» ویرایش شد")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBusiness(businessId: String): Result<Unit> {
        var path = "users/unauthenticated/businesses/$businessId"
        return try {
            val uid = requireUserId()
            val ref = businessDoc(uid, businessId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- PRODUCT CRUD ---

    suspend fun createProduct(
        businessId: String,
        name: String,
        sku: String,
        category: String,
        priceInput: String,
        stockQuantity: Long,
        lowStockThreshold: Long,
        description: String,
        active: Boolean
    ): Result<String> {
        var path = "users/unauthenticated/businesses/$businessId/products"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(120)
            require(cleanName.isNotEmpty()) { "نام محصول الزامی است." }
            val safeStock = stockQuantity.coerceIn(0L, 10_000_000L)
            val safeThreshold = lowStockThreshold.coerceIn(0L, 1_000_000L)
            val priceText = normalizeDecimalForRules(priceInput)

            val ref = businessDoc(uid, businessId).collection("products").document()
            path = ref.path
            val payload = mapOf<String, Any?>(
                "businessId" to businessId,
                "ownerId" to uid,
                "name" to cleanName,
                "sku" to sku.trim().take(40).ifBlank { null },
                "category" to category.trim().take(60).ifBlank { null },
                "priceText" to priceText,
                "stockQuantity" to safeStock,
                "lowStockThreshold" to safeThreshold,
                "description" to description.trim().take(600).ifBlank { null },
                "active" to active,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            ref.set(payload).await()
            logActivityInternal(uid, businessId, "PRODUCT_CREATED", "محصول «$cleanName» به انبار افزوده شد")
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProduct(
        businessId: String,
        productId: String,
        name: String,
        sku: String,
        category: String,
        priceInput: String,
        stockQuantity: Long,
        lowStockThreshold: Long,
        description: String,
        active: Boolean
    ): Result<Unit> {
        var path = "users/unauthenticated/businesses/$businessId/products/$productId"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(120)
            require(cleanName.isNotEmpty()) { "نام محصول الزامی است." }
            val safeStock = stockQuantity.coerceIn(0L, 10_000_000L)
            val safeThreshold = lowStockThreshold.coerceIn(0L, 1_000_000L)
            val priceText = normalizeDecimalForRules(priceInput)

            val ref = businessDoc(uid, businessId).collection("products").document(productId)
            path = ref.path
            val updates = mapOf<String, Any>(
                "name" to cleanName,
                "sku" to sku.trim().take(40),
                "category" to category.trim().take(60),
                "priceText" to priceText,
                "stockQuantity" to safeStock,
                "lowStockThreshold" to safeThreshold,
                "description" to description.trim().take(600),
                "active" to active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            logActivityInternal(uid, businessId, "PRODUCT_UPDATED", "محصول «$cleanName» به‌روزرسانی شد")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(businessId: String, productId: String, productName: String): Result<Unit> {
        var path = "users/unauthenticated/businesses/$businessId/products/$productId"
        return try {
            val uid = requireUserId()
            val ref = businessDoc(uid, businessId).collection("products").document(productId)
            path = ref.path
            ref.delete().await()
            logActivityInternal(uid, businessId, "PRODUCT_DELETED", "محصول «${productName.take(80)}» حذف شد")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CUSTOMER CRUD ---

    suspend fun createCustomer(
        businessId: String,
        fullName: String,
        phone: String,
        email: String,
        segment: CustomerSegment,
        totalSpentInput: String,
        notes: String
    ): Result<String> {
        var path = "users/unauthenticated/businesses/$businessId/customers"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim().take(100)
            val cleanPhone = phone.trim().take(30)
            require(cleanName.isNotEmpty()) { "نام مشتری الزامی است." }
            require(cleanPhone.isNotEmpty()) { "شماره تماس مشتری الزامی است." }

            val ref = businessDoc(uid, businessId).collection("customers").document()
            path = ref.path
            val payload = mapOf<String, Any?>(
                "businessId" to businessId,
                "ownerId" to uid,
                "fullName" to cleanName,
                "phone" to cleanPhone,
                "email" to email.trim().take(120).ifBlank { null },
                "segment" to segment.name,
                "totalSpentText" to normalizeDecimalForRules(totalSpentInput),
                "notes" to notes.trim().take(600).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            ref.set(payload).await()
            logActivityInternal(uid, businessId, "CUSTOMER_CREATED", "مشتری «$cleanName» ثبت شد")
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCustomer(
        businessId: String,
        customerId: String,
        fullName: String,
        phone: String,
        email: String,
        segment: CustomerSegment,
        totalSpentInput: String,
        notes: String
    ): Result<Unit> {
        var path = "users/unauthenticated/businesses/$businessId/customers/$customerId"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim().take(100)
            val cleanPhone = phone.trim().take(30)
            require(cleanName.isNotEmpty()) { "نام مشتری الزامی است." }
            require(cleanPhone.isNotEmpty()) { "شماره تماس مشتری الزامی است." }

            val ref = businessDoc(uid, businessId).collection("customers").document(customerId)
            path = ref.path
            val updates = mapOf<String, Any>(
                "fullName" to cleanName,
                "phone" to cleanPhone,
                "email" to email.trim().take(120),
                "segment" to segment.name,
                "totalSpentText" to normalizeDecimalForRules(totalSpentInput),
                "notes" to notes.trim().take(600),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            logActivityInternal(uid, businessId, "CUSTOMER_UPDATED", "اطلاعات مشتری «$cleanName» ویرایش شد")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomer(businessId: String, customerId: String, customerName: String): Result<Unit> {
        var path = "users/unauthenticated/businesses/$businessId/customers/$customerId"
        return try {
            val uid = requireUserId()
            val ref = businessDoc(uid, businessId).collection("customers").document(customerId)
            path = ref.path
            ref.delete().await()
            logActivityInternal(uid, businessId, "CUSTOMER_DELETED", "مشتری «${customerName.take(80)}» حذف شد")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CONVERSATIONS & MESSAGES ---

    suspend fun createConversation(businessId: String, title: String): Result<String> {
        var path = "users/unauthenticated/businesses/$businessId/conversations"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().ifBlank { "گفتگوی جدید با دستیار" }.take(120)
            val ref = businessDoc(uid, businessId).collection("conversations").document()
            path = ref.path
            val payload = mapOf(
                "businessId" to businessId,
                "ownerId" to uid,
                "title" to safeTitle,
                "lastMessagePreview" to "",
                "messageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun appendMessage(
        businessId: String,
        conversationId: String,
        role: MessageRole,
        content: String,
        toolUsed: String = ""
    ): Result<Unit> {
        var path = "users/unauthenticated/businesses/$businessId/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            val safeContent = content.trim().take(10_000)
            require(safeContent.isNotEmpty()) { "متن پیام نمی‌تواند خالی باشد." }

            val convRef = businessDoc(uid, businessId).collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            path = msgRef.path

            val msgPayload = mapOf<String, Any?>(
                "businessId" to businessId,
                "conversationId" to conversationId,
                "ownerId" to uid,
                "role" to role.name,
                "content" to safeContent,
                "toolUsed" to toolUsed.trim().take(80).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            msgRef.set(msgPayload).await()
            convRef.update(
                mapOf(
                    "lastMessagePreview" to safeContent.take(280),
                    "messageCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- GENERATED MARKETING CONTENT ---

    suspend fun saveGeneratedContent(
        businessId: String,
        contentType: ContentType,
        tone: ContentTone,
        promptSummary: String,
        generatedText: String
    ): Result<String> {
        var path = "users/unauthenticated/businesses/$businessId/content_generations"
        return try {
            val uid = requireUserId()
            val ref = businessDoc(uid, businessId).collection("content_generations").document()
            path = ref.path
            val payload = mapOf(
                "businessId" to businessId,
                "ownerId" to uid,
                "contentType" to contentType.name,
                "tone" to tone.name,
                "promptSummary" to promptSummary.trim().ifBlank { contentType.persianLabel }.take(500),
                "generatedText" to generatedText.trim().take(8000),
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            logActivityInternal(uid, businessId, "CONTENT_GENERATED", "محتوای «${contentType.persianLabel}» با هوش مصنوعی تولید شد")
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- SMS CAMPAIGNS ---

    suspend fun createSmsCampaignDraft(
        businessId: String,
        title: String,
        messageBody: String,
        providerName: String,
        recipientCount: Long,
        recipientPreview: List<String>,
        estimatedCost: BigDecimal
    ): Result<String> {
        var path = "users/unauthenticated/businesses/$businessId/sms_campaigns"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanBody = messageBody.trim().take(600)
            require(cleanTitle.isNotEmpty()) { "عنوان کمپین الزامی است." }
            require(cleanBody.isNotEmpty()) { "متن پیامک الزامی است." }

            val ref = businessDoc(uid, businessId).collection("sms_campaigns").document()
            path = ref.path
            val safePreview = recipientPreview.take(20).map { it.take(120) }
            val payload = mapOf(
                "businessId" to businessId,
                "ownerId" to uid,
                "title" to cleanTitle,
                "messageBody" to cleanBody,
                "providerName" to providerName.trim().take(60),
                "status" to CampaignStatus.DRAFT.name,
                "recipientCount" to recipientCount.coerceIn(0L, 10_000L),
                "recipientPreview" to safePreview,
                "estimatedCostText" to normalizeDecimalForRules(estimatedCost.toPlainString()),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            logActivityInternal(uid, businessId, "SMS_DRAFTED", "پیش‌نویس کمپین پیامکی «$cleanTitle» ایجاد شد")
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markSmsCampaignDispatched(
        businessId: String,
        campaignId: String,
        campaignTitle: String,
        success: Boolean,
        providerName: String,
        deliverySummary: String
    ): Result<Unit> {
        var path = "users/unauthenticated/businesses/$businessId/sms_campaigns/$campaignId"
        return try {
            val uid = requireUserId()
            val ref = businessDoc(uid, businessId).collection("sms_campaigns").document(campaignId)
            path = ref.path
            val status = if (success) CampaignStatus.SENT.name else CampaignStatus.FAILED.name
            ref.update(
                mapOf(
                    "status" to status,
                    "providerName" to providerName.trim().take(60),
                    "deliverySummary" to deliverySummary.trim().take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logActivityInternal(
                uid,
                businessId,
                if (success) "SMS_SENT" else "SMS_FAILED",
                if (success) "کمپین پیامکی «${campaignTitle.take(60)}» با تأیید کاربر ارسال شد"
                else "ارسال کمپین «${campaignTitle.take(60)}» ناموفق بود"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSmsCampaignDraft(businessId: String, campaignId: String): Result<Unit> {
        var path = "users/unauthenticated/businesses/$businessId/sms_campaigns/$campaignId"
        return try {
            val uid = requireUserId()
            val ref = businessDoc(uid, businessId).collection("sms_campaigns").document(campaignId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AI USAGE & AUDIT LOGS ---

    suspend fun logAiUsage(
        businessId: String,
        feature: AiFeature,
        modelName: String,
        estimatedTokens: Long
    ): Result<Unit> {
        var path = "users/unauthenticated/businesses/$businessId/ai_usage_logs"
        return try {
            val uid = requireUserId()
            val ref = businessDoc(uid, businessId).collection("ai_usage_logs").document()
            path = ref.path
            val payload = mapOf(
                "businessId" to businessId,
                "ownerId" to uid,
                "feature" to feature.name,
                "modelName" to modelName.take(60),
                "estimatedTokens" to estimatedTokens.coerceIn(0L, 1_000_000L),
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun logActivity(businessId: String, actionType: String, summary: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            logActivityInternal(uid, businessId, actionType, summary)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/activity_logs")
            Result.failure(e)
        }
    }

    private suspend fun logActivityInternal(
        uid: String,
        businessId: String,
        actionType: String,
        summary: String
    ) {
        val ref = businessDoc(uid, businessId).collection("activity_logs").document()
        val payload = mapOf(
            "businessId" to businessId,
            "ownerId" to uid,
            "actionType" to actionType.take(60),
            "summary" to summary.trim().take(300),
            "createdAt" to FieldValue.serverTimestamp()
        )
        ref.set(payload).await()
    }
}
