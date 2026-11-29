package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.signOut
import com.example.data.model.Business
import com.example.data.model.UiState
import com.example.ui.components.BusinessFormDialog
import com.example.ui.components.BusinessSwitcherSheet
import com.example.ui.viewmodel.MainViewModel

private enum class AppDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD("داشبورد", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    CATALOG("مدیریت", Icons.Filled.Inventory2, Icons.Outlined.Inventory2, "nav_catalog"),
    ASSISTANT("دستیار AI", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_assistant"),
    MARKETING("بازاریابی", Icons.Filled.Campaign, Icons.Outlined.Campaign, "nav_marketing"),
    REPORTS("گزارش‌ها", Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_reports")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppShell(
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val businessesState by viewModel.businessesState.collectAsStateWithLifecycle()
    val businesses by viewModel.businesses.collectAsStateWithLifecycle()
    val activeBusiness by viewModel.activeBusiness.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversation by viewModel.activeConversation.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val generatedContents by viewModel.generatedContents.collectAsStateWithLifecycle()
    val smsCampaigns by viewModel.smsCampaigns.collectAsStateWithLifecycle()
    val aiUsageLogs by viewModel.aiUsageLogs.collectAsStateWithLifecycle()
    val activityLogs by viewModel.activityLogs.collectAsStateWithLifecycle()
    val assistantStreamState by viewModel.assistantStreamState.collectAsStateWithLifecycle()
    val contentStreamState by viewModel.contentStreamState.collectAsStateWithLifecycle()
    val insightStreamState by viewModel.insightStreamState.collectAsStateWithLifecycle()
    val pendingSmsBody by viewModel.pendingSmsBody.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()

    var currentDestIndex by rememberSaveable { mutableIntStateOf(0) }
    var catalogInitialTab by rememberSaveable { mutableIntStateOf(0) }
    var marketingInitialTab by rememberSaveable { mutableIntStateOf(0) }

    var showBusinessSwitcher by remember { mutableStateOf(false) }
    var showBusinessDialog by remember { mutableStateOf(false) }
    var editingBusiness by remember { mutableStateOf<Business?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back navigation returns to Dashboard from secondary destinations
    BackHandler(enabled = currentDestIndex != 0) {
        currentDestIndex = 0
    }

    val currentDestination = AppDestination.entries[currentDestIndex.coerceIn(0, AppDestination.entries.lastIndex)]

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 720.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .clickable { showBusinessSwitcher = true }
                                .testTag("active_business_switcher")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Business,
                                    contentDescription = "انتخاب کسب‌وکار",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = activeBusiness?.name ?: "ایجاد کسب‌وکار",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 180.dp)
                                )
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                editingBusiness = null
                                showBusinessDialog = true
                            },
                            modifier = Modifier.testTag("topbar_add_business_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddBusiness,
                                contentDescription = "افزودن کسب‌وکار جدید"
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        AppDestination.entries.forEachIndexed { index, dest ->
                            val selected = currentDestIndex == index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestIndex = index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        AppDestination.entries.forEachIndexed { index, dest ->
                            val selected = currentDestIndex == index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestIndex = index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val state = businessesState) {
                        is UiState.Loading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        is UiState.Error -> {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = state.message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        is UiState.Success -> {
                            when (currentDestination) {
                                AppDestination.DASHBOARD -> DashboardScreen(
                                    activeBusiness = activeBusiness,
                                    products = products,
                                    customers = customers,
                                    campaigns = smsCampaigns,
                                    aiUsageLogs = aiUsageLogs,
                                    activityLogs = activityLogs,
                                    onCreateBusinessClick = {
                                        editingBusiness = null
                                        showBusinessDialog = true
                                    },
                                    onNavigateToCatalog = { tab ->
                                        catalogInitialTab = tab
                                        currentDestIndex = AppDestination.CATALOG.ordinal
                                    },
                                    onNavigateToAssistant = {
                                        currentDestIndex = AppDestination.ASSISTANT.ordinal
                                    },
                                    onNavigateToMarketing = { tab ->
                                        marketingInitialTab = tab
                                        currentDestIndex = AppDestination.MARKETING.ordinal
                                    },
                                    onNavigateToReports = {
                                        currentDestIndex = AppDestination.REPORTS.ordinal
                                    }
                                )

                                AppDestination.CATALOG -> CatalogScreen(
                                    activeBusiness = activeBusiness,
                                    initialTab = catalogInitialTab,
                                    products = products,
                                    customers = customers,
                                    isMutating = isMutating,
                                    onCreateBusinessClick = {
                                        editingBusiness = null
                                        showBusinessDialog = true
                                    },
                                    onSaveProduct = { id, name, sku, cat, price, stock, thresh, desc, active, done ->
                                        viewModel.saveProduct(id, name, sku, cat, price, stock, thresh, desc, active, done)
                                    },
                                    onDeleteProduct = { viewModel.deleteProduct(it) },
                                    onSaveCustomer = { id, name, phone, email, seg, spent, notes, done ->
                                        viewModel.saveCustomer(id, name, phone, email, seg, spent, notes, done)
                                    },
                                    onDeleteCustomer = { viewModel.deleteCustomer(it) }
                                )

                                AppDestination.ASSISTANT -> AssistantScreen(
                                    activeBusiness = activeBusiness,
                                    conversations = conversations,
                                    activeConversation = activeConversation,
                                    messages = messages,
                                    streamState = assistantStreamState,
                                    onCreateBusinessClick = {
                                        editingBusiness = null
                                        showBusinessDialog = true
                                    },
                                    onSelectConversation = { viewModel.selectConversation(it) },
                                    onNewConversation = { viewModel.startNewConversation() },
                                    onSendMessage = { viewModel.sendAssistantMessage(it) },
                                    onClearError = { viewModel.clearAssistantError() }
                                )

                                AppDestination.MARKETING -> MarketingScreen(
                                    activeBusiness = activeBusiness,
                                    initialTab = marketingInitialTab,
                                    products = products,
                                    customers = customers,
                                    generatedContents = generatedContents,
                                    campaigns = smsCampaigns,
                                    contentStreamState = contentStreamState,
                                    smsProvider = viewModel.smsProvider,
                                    pendingSmsBody = pendingSmsBody,
                                    isMutating = isMutating,
                                    onCreateBusinessClick = {
                                        editingBusiness = null
                                        showBusinessDialog = true
                                    },
                                    onGenerateContent = { type, tone, brief, prod ->
                                        viewModel.generateMarketingContent(type, tone, brief, prod)
                                    },
                                    onSendToSmsComposer = { viewModel.sendGeneratedTextToSmsComposer(it) },
                                    onConsumePendingSmsBody = { viewModel.consumePendingSmsBody() },
                                    onCreateSmsDraft = { title, body, recips, done ->
                                        viewModel.createSmsCampaignDraft(title, body, recips) { done() }
                                    },
                                    onConfirmAndSendCampaign = { camp, phones ->
                                        viewModel.confirmAndDispatchSmsCampaign(camp, phones)
                                    },
                                    onDeleteCampaignDraft = { viewModel.deleteSmsCampaignDraft(it) }
                                )

                                AppDestination.REPORTS -> ReportsAndSettingsScreen(
                                    userDisplayName = viewModel.userDisplayName,
                                    userEmail = viewModel.userEmail,
                                    businesses = businesses,
                                    activeBusiness = activeBusiness,
                                    products = products,
                                    customers = customers,
                                    campaigns = smsCampaigns,
                                    aiUsageLogs = aiUsageLogs,
                                    insightStreamState = insightStreamState,
                                    onGenerateInsight = { viewModel.generateExecutiveInsight() },
                                    onSelectBusiness = { viewModel.selectBusiness(it) },
                                    onCreateBusiness = {
                                        editingBusiness = null
                                        showBusinessDialog = true
                                    },
                                    onEditBusiness = { biz ->
                                        editingBusiness = biz
                                        showBusinessDialog = true
                                    },
                                    onDeleteBusiness = { biz -> viewModel.deleteBusiness(biz.id) },
                                    onSignOutClick = {
                                        signOut(credentialManager = credentialManager, scope = scope)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBusinessSwitcher) {
        BusinessSwitcherSheet(
            businesses = businesses,
            activeBusinessId = activeBusiness?.id,
            onSelectBusiness = { viewModel.selectBusiness(it.id) },
            onCreateNew = {
                editingBusiness = null
                showBusinessDialog = true
            },
            onEditBusiness = { biz ->
                editingBusiness = biz
                showBusinessDialog = true
            },
            onDismiss = { showBusinessSwitcher = false }
        )
    }

    if (showBusinessDialog) {
        BusinessFormDialog(
            existingBusiness = editingBusiness,
            isSubmitting = isMutating,
            onDismiss = { showBusinessDialog = false },
            onSave = { name, industry, phone, currency, description ->
                val target = editingBusiness
                if (target == null) {
                    viewModel.createBusiness(name, industry, phone, currency, description) {
                        showBusinessDialog = false
                    }
                } else {
                    viewModel.updateBusiness(target.id, name, industry, phone, currency, description) {
                        showBusinessDialog = false
                    }
                }
            }
        )
    }
}
