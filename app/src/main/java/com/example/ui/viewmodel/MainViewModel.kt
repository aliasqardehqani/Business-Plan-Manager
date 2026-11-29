package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ActivityLog
import com.example.data.model.AiFeature
import com.example.data.model.AiUsageLog
import com.example.data.model.Business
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
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.AiStreamEvent
import com.example.data.repository.AuthorizedBusinessContext
import com.example.data.repository.BusinessAiProvider
import com.example.data.repository.BusinessAssistantRepository
import com.example.data.repository.FirebaseGeminiAiProvider
import com.example.data.repository.MockSmsProvider
import com.example.data.repository.SmsDispatchRequest
import com.example.data.repository.SmsProvider
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MainViewModel"
private const val STOP_TIMEOUT = 5_000L

data class AiStreamUiState(
    val isLoading: Boolean = false,
    val streamingText: String = "",
    val activeToolLabel: String = "",
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: BusinessAssistantRepository,
    val currentUserId: String,
    val userDisplayName: String,
    val userEmail: String,
    private val aiProvider: BusinessAiProvider = FirebaseGeminiAiProvider(),
    val smsProvider: SmsProvider = MockSmsProvider()
) : ViewModel() {

    private val _selectedBusinessIdOverride = MutableStateFlow<String?>(null)
    private val _selectedConversationId = MutableStateFlow<String?>(null)
    val selectedConversationId: StateFlow<String?> = _selectedConversationId.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _assistantStreamState = MutableStateFlow(AiStreamUiState())
    val assistantStreamState: StateFlow<AiStreamUiState> = _assistantStreamState.asStateFlow()

    private val _contentStreamState = MutableStateFlow(AiStreamUiState())
    val contentStreamState: StateFlow<AiStreamUiState> = _contentStreamState.asStateFlow()

    private val _insightStreamState = MutableStateFlow(AiStreamUiState())
    val insightStreamState: StateFlow<AiStreamUiState> = _insightStreamState.asStateFlow()

    // Draft SMS body handoff from AI Content Generator -> SMS Campaign tab
    private val _pendingSmsBody = MutableStateFlow<String?>(null)
    val pendingSmsBody: StateFlow<String?> = _pendingSmsBody.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(userDisplayName, userEmail)
        }
    }

    private fun <T> Flow<T>.toUiState(errorFallback: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, errorFallback, root)
                emit(UiState.Error(root.localizedMessage ?: errorFallback))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
                initialValue = UiState.Loading
            )

    private fun <T> Flow<List<T>>.toSafeListState(errorFallback: String): StateFlow<List<T>> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, errorFallback, firestoreError ?: error)
            emit(emptyList())
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
            initialValue = emptyList()
        )

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", firestoreError ?: error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    val businessesState: StateFlow<UiState<List<Business>>> =
        repository.observeBusinesses(currentUserId)
            .toUiState("خطا در دریافت فهرست کسب‌وکارها")

    val businesses: StateFlow<List<Business>> = businessesState
        .map { (it as? UiState.Success)?.data.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val activeBusiness: StateFlow<Business?> = combine(
        businesses,
        userProfile,
        _selectedBusinessIdOverride
    ) { bizList, profile, overrideId ->
        if (bizList.isEmpty()) return@combine null
        val preferredId = overrideId ?: profile?.activeBusinessId.orEmpty()
        bizList.firstOrNull { it.id == preferredId } ?: bizList.first()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    private val activeBusinessIdFlow: Flow<String?> = activeBusiness.map { it?.id }

    val products: StateFlow<List<Product>> = activeBusinessIdFlow
        .flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeProducts(currentUserId, bizId)
        }
        .toSafeListState("خطا در بارگذاری محصولات")

    val customers: StateFlow<List<Customer>> = activeBusinessIdFlow
        .flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeCustomers(currentUserId, bizId)
        }
        .toSafeListState("خطا در بارگذاری مشتریان")

    val conversations: StateFlow<List<Conversation>> = activeBusinessIdFlow
        .flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeConversations(currentUserId, bizId)
        }
        .toSafeListState("خطا در بارگذاری گفتگوها")

    val activeConversation: StateFlow<Conversation?> = combine(
        conversations,
        _selectedConversationId
    ) { convList, selectedId ->
        if (convList.isEmpty()) null
        else convList.firstOrNull { it.id == selectedId } ?: convList.first()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    val messages: StateFlow<List<ChatMessage>> = combine(
        activeBusinessIdFlow,
        activeConversation.map { it?.id }
    ) { bizId, convId -> bizId to convId }
        .flatMapLatest { (bizId, convId) ->
            if (bizId.isNullOrBlank() || convId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(currentUserId, bizId, convId)
        }
        .toSafeListState("خطا در بارگذاری پیام‌ها")

    val generatedContents: StateFlow<List<GeneratedContent>> = activeBusinessIdFlow
        .flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeGeneratedContents(currentUserId, bizId)
        }
        .toSafeListState("خطا در بارگذاری تاریخچه محتوا")

    val smsCampaigns: StateFlow<List<SmsCampaign>> = activeBusinessIdFlow
        .flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeSmsCampaigns(currentUserId, bizId)
        }
        .toSafeListState("خطا در بارگذاری کمپین‌های پیامکی")

    val aiUsageLogs: StateFlow<List<AiUsageLog>> = activeBusinessIdFlow
        .flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeAiUsageLogs(currentUserId, bizId)
        }
        .toSafeListState("خطا در بارگذاری آمار مصرف هوش مصنوعی")

    val activityLogs: StateFlow<List<ActivityLog>> = activeBusinessIdFlow
        .flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeActivityLogs(currentUserId, bizId)
        }
        .toSafeListState("خطا در بارگذاری فعالیت‌های اخیر")

    // --- BUSINESS ACTIONS ---

    fun selectBusiness(businessId: String) {
        _selectedBusinessIdOverride.value = businessId
        _selectedConversationId.value = null
        _assistantStreamState.value = AiStreamUiState()
        _insightStreamState.value = AiStreamUiState()
        viewModelScope.launch {
            repository.setActiveBusiness(businessId)
        }
    }

    fun createBusiness(
        name: String,
        industry: String,
        phone: String,
        currency: String,
        description: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.createBusiness(name, industry, phone, currency, description)
            _isMutating.value = false
            result.onSuccess { newId ->
                _selectedBusinessIdOverride.value = newId
                _snackbarEvents.tryEmit("کسب‌وکار «${name.trim()}» با موفقیت ایجاد شد.")
                onComplete()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "ایجاد کسب‌وکار ناموفق بود.")
            }
        }
    }

    fun updateBusiness(
        businessId: String,
        name: String,
        industry: String,
        phone: String,
        currency: String,
        description: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.updateBusiness(businessId, name, industry, phone, currency, description)
            _isMutating.value = false
            result.onSuccess {
                _snackbarEvents.tryEmit("اطلاعات کسب‌وکار به‌روزرسانی شد.")
                onComplete()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "ویرایش کسب‌وکار ناموفق بود.")
            }
        }
    }

    fun deleteBusiness(businessId: String) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.deleteBusiness(businessId)
            _isMutating.value = false
            result.onSuccess {
                if (_selectedBusinessIdOverride.value == businessId) {
                    _selectedBusinessIdOverride.value = null
                }
                _snackbarEvents.tryEmit("کسب‌وکار حذف شد.")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "حذف کسب‌وکار ناموفق بود.")
            }
        }
    }

    // --- PRODUCT ACTIONS ---

    fun saveProduct(
        existingId: String?,
        name: String,
        sku: String,
        category: String,
        priceInput: String,
        stockQuantity: Long,
        lowStockThreshold: Long,
        description: String,
        active: Boolean,
        onComplete: () -> Unit = {}
    ) {
        val bizId = activeBusiness.value?.id ?: run {
            _snackbarEvents.tryEmit("لطفاً ابتدا یک کسب‌وکار ایجاد کنید.")
            return
        }
        viewModelScope.launch {
            _isMutating.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.createProduct(
                    bizId, name, sku, category, priceInput, stockQuantity, lowStockThreshold, description, active
                ).map { Unit }
            } else {
                repository.updateProduct(
                    bizId, existingId, name, sku, category, priceInput, stockQuantity, lowStockThreshold, description, active
                )
            }
            _isMutating.value = false
            result.onSuccess {
                _snackbarEvents.tryEmit(if (existingId == null) "محصول جدید ثبت شد." else "محصول ویرایش شد.")
                onComplete()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "ذخیره محصول ناموفق بود.")
            }
        }
    }

    fun deleteProduct(product: Product) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            val result = repository.deleteProduct(bizId, product.id, product.name)
            result.onSuccess {
                _snackbarEvents.tryEmit("محصول «${product.name}» حذف شد.")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "حذف محصول ناموفق بود.")
            }
        }
    }

    // --- CUSTOMER ACTIONS ---

    fun saveCustomer(
        existingId: String?,
        fullName: String,
        phone: String,
        email: String,
        segment: CustomerSegment,
        totalSpentInput: String,
        notes: String,
        onComplete: () -> Unit = {}
    ) {
        val bizId = activeBusiness.value?.id ?: run {
            _snackbarEvents.tryEmit("لطفاً ابتدا یک کسب‌وکار ایجاد کنید.")
            return
        }
        viewModelScope.launch {
            _isMutating.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.createCustomer(
                    bizId, fullName, phone, email, segment, totalSpentInput, notes
                ).map { Unit }
            } else {
                repository.updateCustomer(
                    bizId, existingId, fullName, phone, email, segment, totalSpentInput, notes
                )
            }
            _isMutating.value = false
            result.onSuccess {
                _snackbarEvents.tryEmit(if (existingId == null) "مشتری جدید ثبت شد." else "اطلاعات مشتری ویرایش شد.")
                onComplete()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "ذخیره مشتری ناموفق بود.")
            }
        }
    }

    fun deleteCustomer(customer: Customer) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            val result = repository.deleteCustomer(bizId, customer.id, customer.fullName)
            result.onSuccess {
                _snackbarEvents.tryEmit("مشتری «${customer.fullName}» حذف شد.")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "حذف مشتری ناموفق بود.")
            }
        }
    }

    // --- AI ASSISTANT CHAT ---

    fun selectConversation(conversationId: String) {
        _selectedConversationId.value = conversationId
        _assistantStreamState.value = AiStreamUiState()
    }

    fun startNewConversation(initialTitle: String = "گفتگوی جدید با دستیار") {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.createConversation(bizId, initialTitle)
                .onSuccess { newConvId ->
                    _selectedConversationId.value = newConvId
                    _assistantStreamState.value = AiStreamUiState()
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "ایجاد گفتگو ناموفق بود.")
                }
        }
    }

    fun sendAssistantMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _assistantStreamState.value.isLoading) return
        val biz = activeBusiness.value ?: run {
            _snackbarEvents.tryEmit("ابتدا یک کسب‌وکار انتخاب یا ایجاد کنید.")
            return
        }

        viewModelScope.launch {
            _assistantStreamState.value = AiStreamUiState(isLoading = true)
            try {
                val convId = activeConversation.value?.id ?: run {
                    val created = repository.createConversation(biz.id, prompt.take(45))
                    created.getOrThrow()
                }
                _selectedConversationId.value = convId

                val priorHistory = messages.value
                repository.appendMessage(biz.id, convId, MessageRole.USER, prompt).getOrThrow()

                val context = AuthorizedBusinessContext(
                    business = biz,
                    products = products.value,
                    customers = customers.value,
                    campaigns = smsCampaigns.value
                )

                var finalReply = ""
                var usedTool = ""
                var tokens = 0L

                aiProvider.streamAssistantReply(context, priorHistory, prompt).collect { event ->
                    when (event) {
                        is AiStreamEvent.Chunk -> {
                            _assistantStreamState.value = AiStreamUiState(
                                isLoading = true,
                                streamingText = event.accumulatedText,
                                activeToolLabel = event.toolUsed
                            )
                        }
                        is AiStreamEvent.Completed -> {
                            finalReply = event.fullText
                            usedTool = event.toolUsed
                            tokens = event.estimatedTokens
                        }
                    }
                }

                if (finalReply.isNotBlank()) {
                    repository.appendMessage(
                        businessId = biz.id,
                        conversationId = convId,
                        role = MessageRole.ASSISTANT,
                        content = finalReply,
                        toolUsed = usedTool
                    )
                    repository.logAiUsage(biz.id, AiFeature.ASSISTANT_CHAT, aiProvider.modelName, tokens)
                    repository.logActivity(biz.id, "AI_CHAT", "پاسخ دستیار هوشمند با $usedTool ثبت شد")
                }
                _assistantStreamState.value = AiStreamUiState()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Assistant reply error", e)
                _assistantStreamState.value = AiStreamUiState(
                    isLoading = false,
                    errorMessage = e.localizedMessage ?: "خطا در ارتباط با دستیار هوش مصنوعی."
                )
            }
        }
    }

    fun clearAssistantError() {
        _assistantStreamState.value = _assistantStreamState.value.copy(errorMessage = null)
    }

    // --- AI MARKETING CONTENT GENERATOR ---

    fun generateMarketingContent(
        contentType: ContentType,
        tone: ContentTone,
        brief: String,
        featuredProduct: Product?
    ) {
        val biz = activeBusiness.value ?: run {
            _snackbarEvents.tryEmit("ابتدا یک کسب‌وکار ایجاد کنید.")
            return
        }
        val cleanBrief = brief.trim()
        if (cleanBrief.isEmpty()) {
            _snackbarEvents.tryEmit("لطفاً موضوع یا توضیح کوتاهی برای تولید محتوا وارد کنید.")
            return
        }

        viewModelScope.launch {
            _contentStreamState.value = AiStreamUiState(isLoading = true)
            try {
                var finalCopy = ""
                var tokens = 0L
                aiProvider.streamMarketingContent(biz, contentType, tone, cleanBrief, featuredProduct)
                    .collect { event ->
                        when (event) {
                            is AiStreamEvent.Chunk -> {
                                _contentStreamState.value = AiStreamUiState(
                                    isLoading = true,
                                    streamingText = event.accumulatedText,
                                    activeToolLabel = event.toolUsed
                                )
                            }
                            is AiStreamEvent.Completed -> {
                                finalCopy = event.fullText
                                tokens = event.estimatedTokens
                            }
                        }
                    }

                if (finalCopy.isNotBlank()) {
                    repository.saveGeneratedContent(biz.id, contentType, tone, cleanBrief, finalCopy)
                    repository.logAiUsage(biz.id, AiFeature.CONTENT_GENERATION, aiProvider.modelName, tokens)
                    _contentStreamState.value = AiStreamUiState(
                        isLoading = false,
                        streamingText = finalCopy
                    )
                    _snackbarEvents.tryEmit("محتوای تبلیغاتی آماده و ذخیره شد.")
                } else {
                    _contentStreamState.value = AiStreamUiState(
                        isLoading = false,
                        errorMessage = "پاسخ خالی از هوش مصنوعی دریافت شد."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Content generation failed", e)
                _contentStreamState.value = AiStreamUiState(
                    isLoading = false,
                    errorMessage = e.localizedMessage ?: "تولید محتوا با خطا مواجه شد."
                )
            }
        }
    }

    fun sendGeneratedTextToSmsComposer(text: String) {
        _pendingSmsBody.value = text.take(500)
        _snackbarEvents.tryEmit("متن به بخش کمپین پیامکی منتقل شد.")
    }

    fun consumePendingSmsBody(): String? {
        val current = _pendingSmsBody.value
        _pendingSmsBody.value = null
        return current
    }

    // --- SMS CAMPAIGNS (EXPLICIT CONFIRMATION REQUIRED) ---

    fun createSmsCampaignDraft(
        title: String,
        messageBody: String,
        selectedCustomers: List<Customer>,
        onCreated: (String) -> Unit = {}
    ) {
        val bizId = activeBusiness.value?.id ?: run {
            _snackbarEvents.tryEmit("ابتدا یک کسب‌وکار ایجاد کنید.")
            return
        }
        val estimatedCost = smsProvider.calculateEstimatedCost(selectedCustomers.size, messageBody)
        val preview = selectedCustomers.take(20).map { "${it.fullName} (${it.phone})" }

        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.createSmsCampaignDraft(
                businessId = bizId,
                title = title,
                messageBody = messageBody,
                providerName = smsProvider.providerName,
                recipientCount = selectedCustomers.size.toLong(),
                recipientPreview = preview,
                estimatedCost = estimatedCost
            )
            _isMutating.value = false
            res.onSuccess { id ->
                _snackbarEvents.tryEmit("پیش‌نویس کمپین ذخیره شد. برای ارسال، تأیید نهایی را بزنید.")
                onCreated(id)
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "ثبت پیش‌نویس کمپین ناموفق بود.")
            }
        }
    }

    fun confirmAndDispatchSmsCampaign(campaign: SmsCampaign, recipientPhones: List<String>) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            _isMutating.value = true
            try {
                val effectivePhones = if (recipientPhones.isNotEmpty()) {
                    recipientPhones
                } else {
                    campaign.recipientPreview
                }
                val dispatchResult = smsProvider.dispatch(
                    SmsDispatchRequest(
                        campaignId = campaign.id,
                        title = campaign.title,
                        messageBody = campaign.messageBody,
                        recipientPhones = effectivePhones
                    )
                )
                repository.markSmsCampaignDispatched(
                    businessId = bizId,
                    campaignId = campaign.id,
                    campaignTitle = campaign.title,
                    success = dispatchResult.success,
                    providerName = dispatchResult.providerName,
                    deliverySummary = dispatchResult.summary
                ).onSuccess {
                    _snackbarEvents.tryEmit(
                        if (dispatchResult.success) "کمپین پیامکی با موفقیت ارسال شد."
                        else dispatchResult.summary
                    )
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "ثبت نتیجه ارسال ناموفق بود.")
                }
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun deleteSmsCampaignDraft(campaign: SmsCampaign) {
        val bizId = activeBusiness.value?.id ?: return
        viewModelScope.launch {
            repository.deleteSmsCampaignDraft(bizId, campaign.id)
                .onSuccess { _snackbarEvents.tryEmit("پیش‌نویس کمپین حذف شد.") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "حذف پیش‌نویس ناموفق بود.") }
        }
    }

    // --- AI EXECUTIVE BUSINESS INSIGHT ---

    fun generateExecutiveInsight() {
        val biz = activeBusiness.value ?: return
        if (_insightStreamState.value.isLoading) return

        viewModelScope.launch {
            _insightStreamState.value = AiStreamUiState(isLoading = true)
            try {
                val context = AuthorizedBusinessContext(
                    business = biz,
                    products = products.value,
                    customers = customers.value,
                    campaigns = smsCampaigns.value
                )
                var finalReport = ""
                var tokens = 0L
                aiProvider.streamExecutiveInsight(context).collect { event ->
                    when (event) {
                        is AiStreamEvent.Chunk -> {
                            _insightStreamState.value = AiStreamUiState(
                                isLoading = true,
                                streamingText = event.accumulatedText,
                                activeToolLabel = event.toolUsed
                            )
                        }
                        is AiStreamEvent.Completed -> {
                            finalReport = event.fullText
                            tokens = event.estimatedTokens
                        }
                    }
                }
                if (finalReport.isNotBlank()) {
                    repository.logAiUsage(biz.id, AiFeature.BUSINESS_INSIGHT, aiProvider.modelName, tokens)
                    repository.logActivity(biz.id, "BUSINESS_INSIGHT", "گزارش تحلیلی هوشمند کسب‌وکار تولید شد")
                    _insightStreamState.value = AiStreamUiState(
                        isLoading = false,
                        streamingText = finalReport
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Executive insight failed", e)
                _insightStreamState.value = AiStreamUiState(
                    isLoading = false,
                    errorMessage = e.localizedMessage ?: "تحلیل هوشمند ناموفق بود."
                )
            }
        }
    }
}
