package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.formatCurrencyPersian
import com.example.core.formatNumberPersian
import com.example.core.toEnglishDigits
import com.example.data.model.Business
import com.example.data.model.Customer
import com.example.data.model.CustomerSegment
import com.example.data.model.Product
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SaasCard
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.EmeraldPrimary

@Composable
fun CatalogScreen(
    activeBusiness: Business?,
    initialTab: Int,
    products: List<Product>,
    customers: List<Customer>,
    isMutating: Boolean,
    onCreateBusinessClick: () -> Unit,
    onSaveProduct: (
        existingId: String?, name: String, sku: String, category: String,
        priceInput: String, stock: Long, threshold: Long, desc: String, active: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteProduct: (Product) -> Unit,
    onSaveCustomer: (
        existingId: String?, fullName: String, phone: String, email: String,
        segment: CustomerSegment, totalSpentInput: String, notes: String,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteCustomer: (Customer) -> Unit
) {
    if (activeBusiness == null) {
        Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            EmptyStateCard(
                icon = Icons.Outlined.Inventory2,
                title = "ابتدا کسب‌وکار ایجاد کنید",
                description = "برای ثبت محصولات و مشتریان، لازم است یک کسب‌وکار فعال داشته باشید.",
                actionLabel = "ایجاد کسب‌وکار",
                onAction = onCreateBusinessClick
            )
        }
        return
    }

    var selectedTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var searchQuery by remember { mutableStateOf("") }
    var onlyLowStock by remember { mutableStateOf(false) }
    var selectedSegmentFilter by remember { mutableStateOf<CustomerSegment?>(null) }

    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showProductDialog by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var showCustomerDialog by remember { mutableStateOf(false) }

    val filteredProducts = remember(products, searchQuery, onlyLowStock) {
        products.filter { p ->
            val matchesQuery = searchQuery.isBlank() ||
                p.name.contains(searchQuery, ignoreCase = true) ||
                p.category.contains(searchQuery, ignoreCase = true) ||
                p.sku.contains(searchQuery, ignoreCase = true)
            val matchesStock = !onlyLowStock || p.lowStockAlert()
            matchesQuery && matchesStock
        }
    }

    val filteredCustomers = remember(customers, searchQuery, selectedSegmentFilter) {
        customers.filter { c ->
            val matchesQuery = searchQuery.isBlank() ||
                c.fullName.contains(searchQuery, ignoreCase = true) ||
                c.phone.contains(searchQuery, ignoreCase = true)
            val matchesSegment = selectedSegmentFilter == null || c.segmentEnum() == selectedSegmentFilter
            matchesQuery && matchesSegment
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
                    onClick = { selectedTab = 0; searchQuery = "" },
                    text = { Text("محصولات (${formatNumberPersian(products.size.toLong())})") },
                    modifier = Modifier.testTag("tab_products")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1; searchQuery = "" },
                    text = { Text("مشتریان (${formatNumberPersian(customers.size.toLong())})") },
                    modifier = Modifier.testTag("tab_customers")
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(if (selectedTab == 0) "جستجوی نام محصول، کد SKU یا دسته‌بندی..." else "جستجوی نام یا شماره تماس مشتری...")
                    },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "جستجو") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedTab == 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !onlyLowStock,
                            onClick = { onlyLowStock = false },
                            label = { Text("همه محصولات") }
                        )
                        FilterChip(
                            selected = onlyLowStock,
                            onClick = { onlyLowStock = true },
                            label = { Text("کم‌موجودها (${formatNumberPersian(products.count { it.lowStockAlert() }.toLong())})") },
                            leadingIcon = {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedSegmentFilter == null,
                            onClick = { selectedSegmentFilter = null },
                            label = { Text("همه") }
                        )
                        CustomerSegment.entries.forEach { seg ->
                            FilterChip(
                                selected = selectedSegmentFilter == seg,
                                onClick = { selectedSegmentFilter = seg },
                                label = { Text(seg.persianLabel) }
                            )
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                if (filteredProducts.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Outlined.Inventory2,
                            title = if (products.isEmpty()) "هنوز محصولی ثبت نشده" else "محصولی یافت نشد",
                            description = "محصولات، قیمت‌های دقیق و آستانه کم‌موجودی کسب‌وکار «${activeBusiness.name}» را اینجا مدیریت کنید.",
                            actionLabel = "افزودن محصول جدید",
                            onAction = { editingProduct = null; showProductDialog = true }
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp, top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredProducts, key = { it.id }) { product ->
                            ProductItemCard(
                                product = product,
                                currency = activeBusiness.currency,
                                onEdit = { editingProduct = product; showProductDialog = true },
                                onDelete = { onDeleteProduct(product) }
                            )
                        }
                    }
                }
            } else {
                if (filteredCustomers.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Outlined.PeopleOutline,
                            title = if (customers.isEmpty()) "هنوز مشتری‌ای ثبت نشده" else "مشتری‌ای یافت نشد",
                            description = "اطلاعات تماس، دسته‌بندی VIP و سابقه خرید مشتریان خود را برای ارسال کمپین پیامکی ذخیره کنید.",
                            actionLabel = "افزودن مشتری جدید",
                            onAction = { editingCustomer = null; showCustomerDialog = true }
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp, top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredCustomers, key = { it.id }) { customer ->
                            CustomerItemCard(
                                customer = customer,
                                currency = activeBusiness.currency,
                                onEdit = { editingCustomer = customer; showCustomerDialog = true },
                                onDelete = { onDeleteCustomer(customer) }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                if (selectedTab == 0) {
                    editingProduct = null
                    showProductDialog = true
                } else {
                    editingCustomer = null
                    showCustomerDialog = true
                }
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("catalog_add_fab")
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = if (selectedTab == 0) "افزودن محصول" else "افزودن مشتری"
            )
        }
    }

    if (showProductDialog) {
        ProductFormDialog(
            existing = editingProduct,
            currency = activeBusiness.currency,
            isSubmitting = isMutating,
            onDismiss = { showProductDialog = false },
            onSave = { name, sku, category, price, stock, threshold, desc, active ->
                onSaveProduct(editingProduct?.id, name, sku, category, price, stock, threshold, desc, active) {
                    showProductDialog = false
                }
            }
        )
    }

    if (showCustomerDialog) {
        CustomerFormDialog(
            existing = editingCustomer,
            currency = activeBusiness.currency,
            isSubmitting = isMutating,
            onDismiss = { showCustomerDialog = false },
            onSave = { fullName, phone, email, segment, totalSpent, notes ->
                onSaveCustomer(editingCustomer?.id, fullName, phone, email, segment, totalSpent, notes) {
                    showCustomerDialog = false
                }
            }
        )
    }
}

@Composable
private fun ProductItemCard(
    product: Product,
    currency: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isLow = product.lowStockAlert()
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = listOfNotNull(
                        product.category.ifBlank { null },
                        product.sku.ifBlank { null }?.let { "کد: $it" }
                    ).joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = "ویرایش محصول")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "حذف محصول",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatCurrencyPersian(product.priceDecimal(), currency),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isLow) AmberContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = if (isLow) "کم‌موجود: ${formatNumberPersian(product.stockQuantity)}"
                            else "موجودی: ${formatNumberPersian(product.stockQuantity)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLow) Color(0xFF78350F) else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (!product.active) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "غیرفعال",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerItemCard(
    customer: Customer,
    currency: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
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
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = customer.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (customer.segment == "VIP") AmberContainer
                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = customer.segmentEnum().persianLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (customer.segment == "VIP") Color(0xFF78350F)
                                else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Phone,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = customer.phone,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = "ویرایش مشتری")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "حذف مشتری",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "مجموع خرید: ${formatCurrencyPersian(customer.totalSpentDecimal(), currency)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (customer.notes.isNotBlank()) {
                Text(
                    text = customer.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProductFormDialog(
    existing: Product?,
    currency: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Long, Long, String, Boolean) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var sku by remember(existing) { mutableStateOf(existing?.sku.orEmpty()) }
    var category by remember(existing) { mutableStateOf(existing?.category.orEmpty()) }
    var priceText by remember(existing) { mutableStateOf(existing?.priceText ?: "") }
    var stockText by remember(existing) { mutableStateOf(existing?.stockQuantity?.toString() ?: "10") }
    var thresholdText by remember(existing) { mutableStateOf(existing?.lowStockThreshold?.toString() ?: "5") }
    var description by remember(existing) { mutableStateOf(existing?.description.orEmpty()) }
    var active by remember(existing) { mutableStateOf(existing?.active ?: true) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "افزودن محصول جدید" else "ویرایش محصول") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("نام محصول *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("دسته‌بندی") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it },
                        label = { Text("کد SKU") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it; error = null },
                    label = { Text("قیمت ($currency) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_price_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it },
                        label = { Text("موجودی") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = { thresholdText = it },
                        label = { Text("آستانه هشدار") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("توضیحات محصول") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("محصول فعال برای فروش", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    val cleanName = name.trim()
                    val stock = stockText.toEnglishDigits().toLongOrNull() ?: 0L
                    val threshold = thresholdText.toEnglishDigits().toLongOrNull() ?: 5L
                    if (cleanName.isEmpty()) {
                        error = "نام محصول را وارد کنید."
                    } else {
                        onSave(cleanName, sku, category, priceText.ifBlank { "0" }, stock, threshold, description, active)
                    }
                },
                modifier = Modifier.testTag("save_product_button")
            ) {
                Text(if (isSubmitting) "در حال ذخیره..." else "ذخیره محصول")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
private fun CustomerFormDialog(
    existing: Customer?,
    currency: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, CustomerSegment, String, String) -> Unit
) {
    var fullName by remember(existing) { mutableStateOf(existing?.fullName.orEmpty()) }
    var phone by remember(existing) { mutableStateOf(existing?.phone.orEmpty()) }
    var email by remember(existing) { mutableStateOf(existing?.email.orEmpty()) }
    var segment by remember(existing) { mutableStateOf(existing?.segmentEnum() ?: CustomerSegment.REGULAR) }
    var totalSpent by remember(existing) { mutableStateOf(existing?.totalSpentText ?: "0") }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "افزودن مشتری جدید" else "ویرایش مشتری") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; error = null },
                    label = { Text("نام و نام خانوادگی *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it; error = null },
                    label = { Text("شماره تماس *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_phone_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("ایمیل (اختیاری)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("دسته‌بندی مشتری", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CustomerSegment.entries.forEach { seg ->
                        FilterChip(
                            selected = segment == seg,
                            onClick = { segment = seg },
                            label = { Text(seg.persianLabel) }
                        )
                    }
                }
                OutlinedTextField(
                    value = totalSpent,
                    onValueChange = { totalSpent = it },
                    label = { Text("مجموع خرید ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("یادداشت‌های مشتری") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    when {
                        fullName.trim().isEmpty() -> error = "نام مشتری الزامی است."
                        phone.trim().isEmpty() -> error = "شماره تماس مشتری الزامی است."
                        else -> onSave(fullName, phone, email, segment, totalSpent.ifBlank { "0" }, notes)
                    }
                },
                modifier = Modifier.testTag("save_customer_button")
            ) {
                Text(if (isSubmitting) "در حال ذخیره..." else "ذخیره مشتری")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
