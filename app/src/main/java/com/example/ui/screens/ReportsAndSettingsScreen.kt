package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.formatCurrencyPersian
import com.example.core.formatNumberPersian
import com.example.data.model.AiFeature
import com.example.data.model.AiUsageLog
import com.example.data.model.Business
import com.example.data.model.Customer
import com.example.data.model.CustomerSegment
import com.example.data.model.Product
import com.example.data.model.SmsCampaign
import com.example.ui.components.SaasCard
import com.example.ui.components.SectionHeader
import com.example.ui.viewmodel.AiStreamUiState
import java.math.BigDecimal

@Composable
fun ReportsAndSettingsScreen(
    userDisplayName: String,
    userEmail: String,
    businesses: List<Business>,
    activeBusiness: Business?,
    products: List<Product>,
    customers: List<Customer>,
    campaigns: List<SmsCampaign>,
    aiUsageLogs: List<AiUsageLog>,
    insightStreamState: AiStreamUiState,
    onGenerateInsight: () -> Unit,
    onSelectBusiness: (String) -> Unit,
    onCreateBusiness: () -> Unit,
    onEditBusiness: (Business) -> Unit,
    onDeleteBusiness: (Business) -> Unit,
    onSignOutClick: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("گزارش‌ها و آمار") },
                modifier = Modifier.testTag("tab_reports")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("کسب‌وکارها و حساب") },
                modifier = Modifier.testTag("tab_settings")
            )
        }

        if (selectedTab == 0) {
            ReportsTab(
                activeBusiness = activeBusiness,
                products = products,
                customers = customers,
                campaigns = campaigns,
                aiUsageLogs = aiUsageLogs,
                insightStreamState = insightStreamState,
                onGenerateInsight = onGenerateInsight
            )
        } else {
            BusinessesAndAccountTab(
                userDisplayName = userDisplayName,
                userEmail = userEmail,
                businesses = businesses,
                activeBusiness = activeBusiness,
                onSelectBusiness = onSelectBusiness,
                onCreateBusiness = onCreateBusiness,
                onEditBusiness = onEditBusiness,
                onDeleteBusiness = onDeleteBusiness,
                onSignOutClick = onSignOutClick
            )
        }
    }
}

@Composable
private fun ReportsTab(
    activeBusiness: Business?,
    products: List<Product>,
    customers: List<Customer>,
    campaigns: List<SmsCampaign>,
    aiUsageLogs: List<AiUsageLog>,
    insightStreamState: AiStreamUiState,
    onGenerateInsight: () -> Unit
) {
    val currency = activeBusiness?.currency ?: "تومان"
    val totalInventoryVal = products.fold(BigDecimal.ZERO) { acc, p -> acc.add(p.totalStockValue()) }
    val totalSpent = customers.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.totalSpentDecimal()) }
    val totalSmsCost = campaigns.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.estimatedCostDecimal()) }
    val totalTokens = aiUsageLogs.sumOf { it.estimatedTokens }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // AI Executive Insight Card
        item {
            SaasCard(
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "تحلیل هوشمند مدیریتی با Gemini",
                        subtitle = "بررسی خودکار وضعیت انبار، مشتریان و پیشنهاد اقدام هفته آینده"
                    )
                    Button(
                        onClick = onGenerateInsight,
                        enabled = activeBusiness != null && !insightStreamState.isLoading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_insight_button")
                    ) {
                        if (insightStreamState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("در حال تحلیل داده‌های کسب‌وکار...")
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("تولید گزارش تحلیلی هوشمند")
                        }
                    }

                    if (insightStreamState.streamingText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = insightStreamState.streamingText,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    if (insightStreamState.errorMessage != null) {
                        Text(
                            text = insightStreamState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // Financial & Operational Summary
        item {
            SaasCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(title = "خلاصه مالی و عملیاتی")
                    SummaryRow("ارزش کل موجودی انبار", formatCurrencyPersian(totalInventoryVal, currency))
                    SummaryRow("مجموع خرید ثبت‌شده مشتریان", formatCurrencyPersian(totalSpent, currency))
                    SummaryRow("برآورد هزینه کمپین‌های پیامکی", formatCurrencyPersian(totalSmsCost, currency))
                    SummaryRow("کل مصرف هوش مصنوعی", "${formatNumberPersian(aiUsageLogs.size.toLong())} درخواست (${formatNumberPersian(totalTokens)} توکن)")
                }
            }
        }

        // Customer Segment Breakdown
        item {
            SaasCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(title = "تفکیک گروه‌های مشتریان")
                    val totalCust = customers.size.coerceAtLeast(1)
                    CustomerSegment.entries.forEach { seg ->
                        val count = customers.count { it.segmentEnum() == seg }
                        val progress = count.toFloat() / totalCust.toFloat()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(seg.persianLabel, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "${formatNumberPersian(count.toLong())} نفر",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(100.dp))
                            )
                        }
                    }
                }
            }
        }

        // AI Usage Breakdown
        item {
            SaasCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(title = "مصرف هوش مصنوعی به تفکیک ماژول")
                    val totalCalls = aiUsageLogs.size.coerceAtLeast(1)
                    AiFeature.entries.forEach { feat ->
                        val count = aiUsageLogs.count { it.featureEnum() == feat }
                        val progress = count.toFloat() / totalCalls.toFloat()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(feat.persianLabel, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "${formatNumberPersian(count.toLong())} بار",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(100.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BusinessesAndAccountTab(
    userDisplayName: String,
    userEmail: String,
    businesses: List<Business>,
    activeBusiness: Business?,
    onSelectBusiness: (String) -> Unit,
    onCreateBusiness: () -> Unit,
    onEditBusiness: (Business) -> Unit,
    onDeleteBusiness: (Business) -> Unit,
    onSignOutClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // User Account Card
        item {
            SaasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = "حساب کاربری",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userDisplayName.ifBlank { "مدیر کسب‌وکار" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = userEmail.ifBlank { "حساب متصل به Google" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Businesses Management Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "مدیریت کسب‌وکارها (${formatNumberPersian(businesses.size.toLong())})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "هر کسب‌وکار دیتابیس و گزارش کاملاً مجزا دارد",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onCreateBusiness,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("settings_add_business_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("افزودن")
                }
            }
        }

        items(businesses, key = { it.id }) { biz ->
            val isActive = biz.id == activeBusiness?.id
            SaasCard(
                containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surface,
                borderColor = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectBusiness(biz.id) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Business,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = biz.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${biz.industry} • واحد پول: ${biz.currency}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isActive) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = "فعال",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { onEditBusiness(biz) }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "ویرایش کسب‌وکار")
                    }
                    IconButton(onClick = { onDeleteBusiness(biz) }) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "حذف کسب‌وکار",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // Sign Out Button
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onSignOutClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("خروج از حساب کاربری", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
