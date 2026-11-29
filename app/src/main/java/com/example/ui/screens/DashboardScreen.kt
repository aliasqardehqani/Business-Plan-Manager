package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.formatCurrencyPersian
import com.example.core.formatNumberPersian
import com.example.core.formatRelativeTimePersian
import com.example.core.toPersianDigits
import com.example.data.model.ActivityLog
import com.example.data.model.AiUsageLog
import com.example.data.model.Business
import com.example.data.model.Customer
import com.example.data.model.Product
import com.example.data.model.SmsCampaign
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.SaasCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueContainer
import java.math.BigDecimal

@Composable
fun DashboardScreen(
    activeBusiness: Business?,
    products: List<Product>,
    customers: List<Customer>,
    campaigns: List<SmsCampaign>,
    aiUsageLogs: List<AiUsageLog>,
    activityLogs: List<ActivityLog>,
    onCreateBusinessClick: () -> Unit,
    onNavigateToCatalog: (initialTab: Int) -> Unit,
    onNavigateToAssistant: () -> Unit,
    onNavigateToMarketing: (initialTab: Int) -> Unit,
    onNavigateToReports: () -> Unit
) {
    if (activeBusiness == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyStateCard(
                icon = Icons.Outlined.AddBusiness,
                title = "اولین کسب‌وکار خود را بسازید",
                description = "هر کسب‌وکار فضای ابری کاملاً مجزا برای محصولات، مشتریان، دستیار هوش مصنوعی و کمپین‌های پیامکی دارد.",
                actionLabel = "ایجاد کسب‌وکار جدید",
                onAction = onCreateBusinessClick
            )
        }
        return
    }

    val lowStockCount = products.count { it.lowStockAlert() }
    val totalStockValue = products.fold(BigDecimal.ZERO) { acc, p -> acc.add(p.totalStockValue()) }
    val totalCustomerSpent = customers.fold(BigDecimal.ZERO) { acc, c -> acc.add(c.totalSpentDecimal()) }
    val totalAiTokens = aiUsageLogs.sumOf { it.estimatedTokens }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Executive Hero Summary Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(EmeraldDeep, EmeraldPrimary)
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeBusiness.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${activeBusiness.industry} • داده‌های کاملاً مجزا",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.82f)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(100.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = activeBusiness.roleEnum().persianLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HeroStatTile(
                                label = "ارزش موجودی انبار",
                                value = formatCurrencyPersian(totalStockValue, activeBusiness.currency),
                                modifier = Modifier.weight(1f)
                            )
                            HeroStatTile(
                                label = "مجموع خرید مشتریان",
                                value = formatCurrencyPersian(totalCustomerSpent, activeBusiness.currency),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // KPI Grid (2 columns + AI usage highlight)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "شاخص‌های کلیدی عملکرد",
                    subtitle = "نمای زنده از وضعیت کسب‌وکار فعال"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        title = "تعداد محصولات",
                        value = formatNumberPersian(products.size.toLong()),
                        subtitle = "${formatNumberPersian(products.count { it.active }.toLong())} محصول فعال",
                        icon = Icons.Outlined.Inventory2,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_products"),
                        onClick = { onNavigateToCatalog(0) }
                    )
                    KpiMetricCard(
                        title = "تعداد مشتریان",
                        value = formatNumberPersian(customers.size.toLong()),
                        subtitle = "${formatNumberPersian(customers.count { it.segment == "VIP" }.toLong())} مشتری VIP",
                        icon = Icons.Outlined.PeopleOutline,
                        accentColor = InfoBlue,
                        containerTint = InfoBlueContainer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_customers"),
                        onClick = { onNavigateToCatalog(1) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        title = "محصولات کم‌موجود",
                        value = formatNumberPersian(lowStockCount.toLong()),
                        subtitle = if (lowStockCount > 0) "نیازمند تأمین موجودی" else "موجودی در وضعیت مطلوب",
                        icon = Icons.Outlined.WarningAmber,
                        accentColor = if (lowStockCount > 0) AmberAccent else EmeraldPrimary,
                        containerTint = if (lowStockCount > 0) AmberContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_low_stock"),
                        onClick = { onNavigateToCatalog(0) }
                    )
                    KpiMetricCard(
                        title = "کمپین‌های پیامکی",
                        value = formatNumberPersian(campaigns.size.toLong()),
                        subtitle = "${formatNumberPersian(campaigns.count { it.status == "SENT" }.toLong())} ارسال‌شده",
                        icon = Icons.Outlined.Campaign,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_campaigns"),
                        onClick = { onNavigateToMarketing(1) }
                    )
                }

                // AI Usage Metric Banner
                SaasCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToAssistant() }
                        .testTag("kpi_ai_usage")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = "میزان استفاده از هوش مصنوعی",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "میزان استفاده از هوش مصنوعی",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${formatNumberPersian(aiUsageLogs.size.toLong())} درخواست ثبت‌شده • حدود ${formatNumberPersian(totalAiTokens)} توکن",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Gemini",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Executive Activity / Operations Bar Chart
        item {
            BusinessOverviewChartCard(
                products = products,
                customers = customers,
                campaigns = campaigns,
                aiUsageLogs = aiUsageLogs,
                activityLogs = activityLogs
            )
        }

        // Quick Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "دسترسی سریع به عملیات اصلی")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = "افزودن محصول",
                        icon = Icons.Outlined.Inventory2,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToCatalog(0) }
                    )
                    QuickActionTile(
                        title = "افزودن مشتری",
                        icon = Icons.Outlined.PersonAdd,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToCatalog(1) }
                    )
                    QuickActionTile(
                        title = "دستیار هوشمند",
                        icon = Icons.Outlined.AutoAwesome,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToAssistant
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = "تولید محتوا",
                        icon = Icons.Outlined.EditNote,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToMarketing(0) }
                    )
                    QuickActionTile(
                        title = "کمپین پیامکی",
                        icon = Icons.Outlined.Campaign,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToMarketing(1) }
                    )
                    QuickActionTile(
                        title = "گزارش و تحلیل",
                        icon = Icons.Outlined.BarChart,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateToReports
                    )
                }
            }
        }

        // Recent Activity Timeline
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "فعالیت‌های اخیر",
                    subtitle = "گزارش ثبت‌شده عملیات در ActivityLog"
                )
                if (activityLogs.isEmpty()) {
                    SaasCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "هنوز فعالیتی در این کسب‌وکار ثبت نشده است. با افزودن محصول یا مشتری، رویدادها اینجا نمایش داده می‌شوند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    SaasCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            activityLogs.take(6).forEach { log ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                    Text(
                                        text = log.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatRelativeTimePersian(log.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun HeroStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SaasCard(
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BusinessOverviewChartCard(
    products: List<Product>,
    customers: List<Customer>,
    campaigns: List<SmsCampaign>,
    aiUsageLogs: List<AiUsageLog>,
    activityLogs: List<ActivityLog>
) {
    val hasRealData = products.isNotEmpty() || customers.isNotEmpty() || campaigns.isNotEmpty() || aiUsageLogs.isNotEmpty()
    val chartBars: List<Pair<String, Int>> = if (hasRealData) {
        listOf(
            "محصولات" to products.size,
            "مشتریان" to customers.size,
            "کمپین‌ها" to campaigns.size,
            "هوش مصنوعی" to aiUsageLogs.size,
            "فعالیت‌ها" to activityLogs.size
        )
    } else {
        // Clearly labeled sample visual preview when no real data exists yet
        listOf(
            "محصولات" to 12,
            "مشتریان" to 18,
            "کمپین‌ها" to 4,
            "هوش مصنوعی" to 9,
            "فعالیت‌ها" to 15
        )
    }

    val maxVal = (chartBars.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
    val primaryColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val accentColor = AmberAccent

    SaasCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "نمودار فعالیت و منابع کسب‌وکار",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (hasRealData) "بر اساس داده‌های زنده دیتابیس ابری"
                        else "داده نمایشی نمونه (پس از ثبت اولین رکورد واقعی می‌شود)",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasRealData) MaterialTheme.colorScheme.primary else AmberAccent
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (hasRealData) MaterialTheme.colorScheme.primaryContainer else AmberContainer
                ) {
                    Text(
                        text = if (hasRealData) "داده واقعی" else "داده نمایشی",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasRealData) MaterialTheme.colorScheme.onPrimaryContainer else Color(0xFF78350F),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
            ) {
                val count = chartBars.size
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.44f).coerceAtMost(38.dp.toPx())
                val chartHeight = size.height - 8.dp.toPx()

                chartBars.forEachIndexed { idx, (_, value) ->
                    val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                    // Background track
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(left, 4.dp.toPx()),
                        size = Size(barWidth, chartHeight),
                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                    )
                    // Filled bar
                    val ratio = (value.toFloat() / maxVal.toFloat()).coerceIn(0.08f, 1f)
                    val filledHeight = chartHeight * ratio
                    val top = 4.dp.toPx() + (chartHeight - filledHeight)
                    drawRoundRect(
                        color = if (hasRealData) primaryColor else accentColor.copy(alpha = 0.72f),
                        topLeft = Offset(left, top),
                        size = Size(barWidth, filledHeight),
                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                chartBars.forEach { (label, value) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = value.toString().toPersianDigits(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
