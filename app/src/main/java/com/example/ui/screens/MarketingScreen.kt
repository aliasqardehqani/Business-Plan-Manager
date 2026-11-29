package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.formatCurrencyPersian
import com.example.core.formatNumberPersian
import com.example.core.formatRelativeTimePersian
import com.example.core.toPersianDigits
import com.example.data.model.Business
import com.example.data.model.CampaignStatus
import com.example.data.model.ContentTone
import com.example.data.model.ContentType
import com.example.data.model.Customer
import com.example.data.model.GeneratedContent
import com.example.data.model.Product
import com.example.data.model.SmsCampaign
import com.example.data.repository.SmsProvider
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SaasCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.viewmodel.AiStreamUiState

@Composable
fun MarketingScreen(
    activeBusiness: Business?,
    initialTab: Int,
    products: List<Product>,
    customers: List<Customer>,
    generatedContents: List<GeneratedContent>,
    campaigns: List<SmsCampaign>,
    contentStreamState: AiStreamUiState,
    smsProvider: SmsProvider,
    pendingSmsBody: String?,
    isMutating: Boolean,
    onCreateBusinessClick: () -> Unit,
    onGenerateContent: (ContentType, ContentTone, String, Product?) -> Unit,
    onSendToSmsComposer: (String) -> Unit,
    onConsumePendingSmsBody: () -> String?,
    onCreateSmsDraft: (title: String, body: String, recipients: List<Customer>, onDone: () -> Unit) -> Unit,
    onConfirmAndSendCampaign: (SmsCampaign, List<String>) -> Unit,
    onDeleteCampaignDraft: (SmsCampaign) -> Unit
) {
    if (activeBusiness == null) {
        Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            EmptyStateCard(
                icon = Icons.Outlined.Campaign,
                title = "ابتدا کسب‌وکار ایجاد کنید",
                description = "برای تولید محتوای تبلیغاتی با هوش مصنوعی و ارسال کمپین پیامکی، ابتدا یک کسب‌وکار بسازید.",
                actionLabel = "ایجاد کسب‌وکار",
                onAction = onCreateBusinessClick
            )
        }
        return
    }

    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var showCreateCampaignDialog by remember { mutableStateOf(false) }
    var prefillSmsText by remember { mutableStateOf("") }
    var confirmingCampaign by remember { mutableStateOf<SmsCampaign?>(null) }

    LaunchedEffect(pendingSmsBody) {
        if (!pendingSmsBody.isNullOrBlank()) {
            prefillSmsText = onConsumePendingSmsBody().orEmpty()
            selectedTab = 1
            showCreateCampaignDialog = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("تولید محتوا با AI") },
                    modifier = Modifier.testTag("tab_content_generator")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("کمپین پیامکی (${formatNumberPersian(campaigns.size.toLong())})") },
                    modifier = Modifier.testTag("tab_sms_campaigns")
                )
            }

            if (selectedTab == 0) {
                ContentGeneratorTab(
                    products = products,
                    generatedContents = generatedContents,
                    streamState = contentStreamState,
                    onGenerate = onGenerateContent,
                    onUseForSms = { text ->
                        onSendToSmsComposer(text)
                    }
                )
            } else {
                SmsCampaignsTab(
                    business = activeBusiness,
                    campaigns = campaigns,
                    customers = customers,
                    smsProvider = smsProvider,
                    onOpenCreate = {
                        prefillSmsText = ""
                        showCreateCampaignDialog = true
                    },
                    onRequestConfirmSend = { campaign -> confirmingCampaign = campaign },
                    onDeleteDraft = onDeleteCampaignDraft
                )
            }
        }

        if (selectedTab == 1) {
            FloatingActionButton(
                onClick = {
                    prefillSmsText = ""
                    showCreateCampaignDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("create_sms_campaign_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "ایجاد کمپین پیامکی جدید")
            }
        }
    }

    if (showCreateCampaignDialog) {
        SmsCampaignComposerDialog(
            customers = customers,
            currency = activeBusiness.currency,
            smsProvider = smsProvider,
            initialBody = prefillSmsText,
            isSubmitting = isMutating,
            onDismiss = { showCreateCampaignDialog = false },
            onSaveDraft = { title, body, selectedCustomers ->
                onCreateSmsDraft(title, body, selectedCustomers) {
                    showCreateCampaignDialog = false
                }
            }
        )
    }

    val pendingConfirm = confirmingCampaign
    if (pendingConfirm != null) {
        AlertDialog(
            onDismissRequest = { confirmingCampaign = null },
            title = { Text("تأیید نهایی ارسال کمپین پیامکی") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ارسال پیامک عملیات حساس است و پس از تأیید، وضعیت کمپین نهایی می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    Text("عنوان کمپین: ${pendingConfirm.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("تعداد گیرندگان: ${formatNumberPersian(pendingConfirm.recipientCount)} نفر", style = MaterialTheme.typography.bodySmall)
                    Text("هزینه تخمینی: ${formatCurrencyPersian(pendingConfirm.estimatedCostDecimal(), activeBusiness.currency)}", style = MaterialTheme.typography.bodySmall)
                    Text("سرویس‌دهنده: ${pendingConfirm.providerName}", style = MaterialTheme.typography.bodySmall)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = pendingConfirm.messageBody,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isMutating,
                    onClick = {
                        val phones = customers.map { it.phone }.take(pendingConfirm.recipientCount.toInt().coerceAtLeast(1))
                        confirmingCampaign = null
                        onConfirmAndSendCampaign(pendingConfirm, phones)
                    },
                    modifier = Modifier.testTag("confirm_send_sms_button")
                ) {
                    Text("تأیید و ارسال کمپین")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingCampaign = null }) {
                    Text("انصراف")
                }
            }
        )
    }
}

@Composable
private fun ContentGeneratorTab(
    products: List<Product>,
    generatedContents: List<GeneratedContent>,
    streamState: AiStreamUiState,
    onGenerate: (ContentType, ContentTone, String, Product?) -> Unit,
    onUseForSms: (String) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var selectedType by remember { mutableStateOf(ContentType.INSTAGRAM) }
    var selectedTone by remember { mutableStateOf(ContentTone.PROFESSIONAL) }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }
    var brief by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SaasCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeader(
                        title = "تولید محتوای تبلیغاتی با Gemini",
                        subtitle = "کپشن، پیامک یا توضیحات حرفه‌ای آماده انتشار بسازید"
                    )

                    Text("نوع محتوا", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ContentType.entries.forEach { type ->
                            FilterChip(
                                selected = selectedType == type,
                                onClick = { selectedType = type },
                                label = { Text(type.persianLabel) }
                            )
                        }
                    }

                    Text("لحن نوشتار", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ContentTone.entries.forEach { tone ->
                            FilterChip(
                                selected = selectedTone == tone,
                                onClick = { selectedTone = tone },
                                label = { Text(tone.persianLabel) }
                            )
                        }
                    }

                    if (products.isNotEmpty()) {
                        Text("محصول مرتبط (اختیاری)", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedProduct == null,
                                onClick = { selectedProduct = null },
                                label = { Text("عمومی") }
                            )
                            products.take(10).forEach { prod ->
                                FilterChip(
                                    selected = selectedProduct?.id == prod.id,
                                    onClick = { selectedProduct = prod },
                                    label = { Text(prod.name) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = brief,
                        onValueChange = { brief = it },
                        label = { Text("موضوع، تخفیف یا هدف کمپین") },
                        placeholder = { Text("مثلاً: تخفیف ۲۰ درصدی آخر هفته برای مشتریان وفادار") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("content_brief_input")
                    )

                    Button(
                        onClick = { onGenerate(selectedType, selectedTone, brief, selectedProduct) },
                        enabled = brief.isNotBlank() && !streamState.isLoading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_content_button")
                    ) {
                        if (streamState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("در حال نگارش با Gemini...")
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("تولید محتوای هوشمند")
                        }
                    }

                    if (streamState.errorMessage != null) {
                        Text(
                            text = streamState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        if (streamState.streamingText.isNotBlank()) {
            item {
                SaasCard(
                    borderColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (streamState.isLoading) "در حال تولید..." else "خروجی آماده",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = streamState.streamingText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (!streamState.isLoading) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(streamState.streamingText))
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("کپی متن")
                                }
                                Button(
                                    onClick = { onUseForSms(streamState.streamingText) },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("استفاده در کمپین پیامکی")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (generatedContents.isNotEmpty()) {
            item {
                SectionHeader(title = "تاریخچه محتواهای تولیدشده")
            }
            items(generatedContents, key = { it.id }) { item ->
                SaasCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "${item.contentTypeEnum().persianLabel} • ${item.toneEnum().persianLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = formatRelativeTimePersian(item.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = item.generatedText,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { clipboardManager.setText(AnnotatedString(item.generatedText)) }) {
                                Text("کپی")
                            }
                            TextButton(onClick = { onUseForSms(item.generatedText) }) {
                                Text("ساخت کمپین پیامکی")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmsCampaignsTab(
    business: Business,
    campaigns: List<SmsCampaign>,
    customers: List<Customer>,
    smsProvider: SmsProvider,
    onOpenCreate: () -> Unit,
    onRequestConfirmSend: (SmsCampaign) -> Unit,
    onDeleteDraft: (SmsCampaign) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.Sms, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ارائه‌دهنده فعال: ${smsProvider.providerName}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "تعرفه تخمینی هر بخش پیامک: ${formatCurrencyPersian(smsProvider.unitCostPerSegmentToman, business.currency)} • معماری قابل تعویض بدون نیاز به دسترسی پیامک دستگاه",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (campaigns.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Campaign,
                    title = "هنوز کمپین پیامکی ایجاد نشده",
                    description = if (customers.isEmpty())
                        "ابتدا در بخش «مدیریت > مشتریان» حداقل یک مشتری ثبت کنید، یا هم‌اکنون اولین پیش‌نویس کمپین را بسازید."
                    else
                        "مشتریان هدف را انتخاب کنید، متن پیامک را بنویسید، هزینه تخمینی را ببینید و پس از تأیید نهایی ارسال کنید.",
                    actionLabel = "ایجاد کمپین پیامکی",
                    onAction = onOpenCreate
                )
            }
        } else {
            items(campaigns, key = { it.id }) { camp ->
                val status = camp.statusEnum()
                val statusColor = when (status) {
                    CampaignStatus.SENT -> MaterialTheme.colorScheme.primaryContainer
                    CampaignStatus.DRAFT -> AmberContainer
                    CampaignStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
                }
                val statusTextColor = when (status) {
                    CampaignStatus.SENT -> MaterialTheme.colorScheme.onPrimaryContainer
                    CampaignStatus.DRAFT -> Color(0xFF78350F)
                    CampaignStatus.FAILED -> MaterialTheme.colorScheme.onErrorContainer
                }

                SaasCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = camp.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(shape = RoundedCornerShape(8.dp), color = statusColor) {
                                Text(
                                    text = status.persianLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusTextColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = camp.messageBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "گیرندگان: ${formatNumberPersian(camp.recipientCount)} نفر",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "هزینه تخمینی: ${formatCurrencyPersian(camp.estimatedCostDecimal(), business.currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (camp.deliverySummary.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = camp.deliverySummary,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }

                        if (status != CampaignStatus.SENT) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { onRequestConfirmSend(camp) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("dispatch_campaign_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("تأیید و ارسال نهایی")
                                }
                                IconButton(onClick = { onDeleteDraft(camp) }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "حذف پیش‌نویس",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmsCampaignComposerDialog(
    customers: List<Customer>,
    currency: String,
    smsProvider: SmsProvider,
    initialBody: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSaveDraft: (title: String, body: String, selectedCustomers: List<Customer>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember(initialBody) { mutableStateOf(initialBody) }
    val selectedIds = remember { mutableStateListOf<String>().apply { addAll(customers.map { it.id }) } }
    var error by remember { mutableStateOf<String?>(null) }

    val selectedCustomers = customers.filter { it.id in selectedIds }
    val segments = smsProvider.calculateSegments(body)
    val estimatedCost = smsProvider.calculateEstimatedCost(selectedCustomers.size, body)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ایجاد کمپین پیامکی جدید") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = { Text("عنوان کمپین *") },
                    placeholder = { Text("مثلاً: تخفیف یلدا برای مشتریان VIP") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("sms_title_input")
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it.take(600); error = null },
                    label = { Text("متن پیامک *") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("sms_body_input")
                )
                Text(
                    text = "${body.length.toString().toPersianDigits()} کاراکتر • ${segments.toString().toPersianDigits()} بخش پیامک • هزینه تخمینی: ${formatCurrencyPersian(estimatedCost, currency)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "انتخاب مشتریان هدف (${formatNumberPersian(selectedCustomers.size.toLong())})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (customers.isNotEmpty()) {
                        TextButton(onClick = {
                            if (selectedIds.size == customers.size) selectedIds.clear()
                            else {
                                selectedIds.clear()
                                selectedIds.addAll(customers.map { it.id })
                            }
                        }) {
                            Text(if (selectedIds.size == customers.size) "لغو همه" else "انتخاب همه")
                        }
                    }
                }

                if (customers.isEmpty()) {
                    Text(
                        text = "مشتری ثبت‌شده‌ای وجود ندارد. ابتدا مشتری اضافه کنید یا کمپین را به‌صورت پیش‌نویس ذخیره کنید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberAccent
                    )
                } else {
                    Column(
                        modifier = Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        customers.forEach { customer ->
                            val checked = customer.id in selectedIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (checked) selectedIds.remove(customer.id) else selectedIds.add(customer.id)
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        if (isChecked) {
                                            if (customer.id !in selectedIds) selectedIds.add(customer.id)
                                        } else {
                                            selectedIds.remove(customer.id)
                                        }
                                    }
                                )
                                Column {
                                    Text(customer.fullName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    Text("${customer.phone} • ${customer.segmentEnum().persianLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    when {
                        title.trim().isEmpty() -> error = "عنوان کمپین را وارد کنید."
                        body.trim().isEmpty() -> error = "متن پیامک را وارد کنید."
                        else -> onSaveDraft(title, body, selectedCustomers)
                    }
                },
                modifier = Modifier.testTag("save_sms_draft_button")
            ) {
                Text(if (isSubmitting) "در حال ثبت..." else "ذخیره پیش‌نویس")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
