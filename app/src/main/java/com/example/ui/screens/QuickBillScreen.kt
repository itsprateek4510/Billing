package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AppSettings
import com.example.data.local.BillDiscountState
import com.example.data.local.BillEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.DraftCartItemEntity
import com.example.data.local.ProductWithVariations
import com.example.printer.ConnectionStatus
import com.example.printer.EscPosFormatter
import com.example.printer.PrinterState
import com.example.ui.CheckoutResultState
import com.example.ui.components.CartBillTopBar
import com.example.ui.components.DiscountDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ReceiptPaperCard
import com.example.util.MoneyMath
import java.io.File
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickBillScreen(
    settings: AppSettings,
    categories: List<CategoryEntity>,
    products: List<ProductWithVariations>,
    cartItems: List<DraftCartItemEntity>,
    cartSubtotal: BigDecimal,
    billDiscount: BillDiscountState,
    billDiscountAmount: BigDecimal,
    cartTotal: BigDecimal,
    cartCountByProductId: Map<Long, BigDecimal>,
    printerState: PrinterState,
    isProcessingCheckout: Boolean,
    checkoutResult: CheckoutResultState?,
    onBack: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenPrinterSettings: () -> Unit,
    onAddProduct: (ProductWithVariations, Int?) -> Unit,
    onAddCustomItem: (String, String, String, Boolean, Long?, () -> Unit) -> Unit,
    onIncrementItem: (DraftCartItemEntity) -> Unit,
    onDecrementItem: (DraftCartItemEntity) -> Unit,
    onSetItemQty: (DraftCartItemEntity, String) -> Unit,
    onApplyItemDiscount: (DraftCartItemEntity, String, String) -> Unit,
    onClearItemDiscount: (DraftCartItemEntity) -> Unit,
    onApplyBillDiscount: (String, String) -> Unit,
    onClearBillDiscount: () -> Unit,
    onRemoveItem: (DraftCartItemEntity) -> Unit,
    onClearCart: () -> Unit,
    onCompleteBill: () -> Unit,
    onRetryPrint: () -> Unit,
    onDismissCheckoutResult: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var variationTarget by remember { mutableStateOf<ProductWithVariations?>(null) }
    var showCustomItemDialog by remember { mutableStateOf(false) }
    var showCartSheet by remember { mutableStateOf(false) }
    var editQtyTarget by remember { mutableStateOf<DraftCartItemEntity?>(null) }
    var itemDiscountTarget by remember { mutableStateOf<DraftCartItemEntity?>(null) }
    var showBillDiscountDialog by remember { mutableStateOf(false) }
    var confirmClearCart by remember { mutableStateOf(false) }

    val filteredProducts = remember(products, selectedCategoryId, searchQuery) {
        products.filter { pwv ->
            val matchCat = selectedCategoryId == null || pwv.product.categoryId == selectedCategoryId
            val matchSearch = searchQuery.isBlank() ||
                pwv.product.name.contains(searchQuery, ignoreCase = true) ||
                pwv.variations.any { it.name.contains(searchQuery, ignoreCase = true) }
            matchCat && matchSearch
        }
    }

    val totalUnitsLabel = remember(cartItems) {
        if (cartItems.isEmpty()) "0 items"
        else "${cartItems.size} ${if (cartItems.size == 1) "item" else "items"}"
    }

    val hasBillDiscount = billDiscount.isActive && billDiscountAmount > BigDecimal.ZERO
    val billDiscButtonLabel = remember(hasBillDiscount, billDiscount, billDiscountAmount, settings.currencySymbol) {
        if (!hasBillDiscount) "Discount"
        else "-${MoneyMath.formatDiscountLabel(billDiscount.type, billDiscount.value, settings.currencySymbol)} (${MoneyMath.formatAmount(billDiscountAmount, settings.currencySymbol)})"
    }

    Scaffold(
        topBar = {
            CartBillTopBar(
                title = "New Bill",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = onOpenPrinterSettings,
                        modifier = Modifier.testTag("billing_printer_icon")
                    ) {
                        Icon(
                            imageVector = if (printerState.connectionStatus == ConnectionStatus.CONNECTED) {
                                Icons.Filled.BluetoothConnected
                            } else {
                                Icons.Filled.BluetoothDisabled
                            },
                            contentDescription = stringResource(R.string.cd_printer),
                            tint = if (printerState.connectionStatus == ConnectionStatus.CONNECTED) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    if (cartItems.isNotEmpty()) {
                        IconButton(
                            onClick = { confirmClearCart = true },
                            modifier = Modifier.testTag("billing_clear_cart_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "Clear bill",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWide = maxWidth >= 760.dp
            val gridColumns = when {
                maxWidth >= 980.dp -> 3
                maxWidth >= 760.dp -> 2
                maxWidth >= 540.dp -> 3
                else -> 2
            }

            Row(modifier = Modifier.fillMaxSize()) {
                // LEFT / MAIN: Search + Categories + Product Grid + Mobile Sticky Order Bar
                Column(
                    modifier = Modifier
                        .weight(if (isWide) 1.35f else 1f)
                        .fillMaxHeight()
                ) {
                    // Search + Custom Item Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search menu...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_clear_search))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("billing_search_input")
                        )

                        Surface(
                            onClick = { showCustomItemDialog = true },
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("billing_add_custom_item_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Icon(Icons.Filled.AddCircleOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Custom", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    // Category Filter Strip
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedCategoryId == null,
                                onClick = { selectedCategoryId = null },
                                label = { Text("All Items") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("category_chip_all")
                            )
                        }
                        items(categories, key = { it.id }) { cat ->
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = { selectedCategoryId = cat.id },
                                label = { Text(cat.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("category_chip_${cat.id}")
                            )
                        }
                    }

                    // Product Buttons Grid
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (products.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Filled.RestaurantMenu,
                                title = "Your menu is empty",
                                subtitle = "Add your own Mini Pancakes & French Fries items in Manage Menu, or bill instantly with Custom Item.",
                                action = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(onClick = onOpenMenu) {
                                            Text("Manage Menu")
                                        }
                                        OutlinedButton(onClick = { showCustomItemDialog = true }) {
                                            Text("Custom Item")
                                        }
                                    }
                                },
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else if (filteredProducts.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Filled.Search,
                                title = "No matching items",
                                subtitle = "Try a different search or switch category.",
                                action = {
                                    OutlinedButton(onClick = { showCustomItemDialog = true }) {
                                        Text("Add as Custom Item")
                                    }
                                },
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(gridColumns),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filteredProducts, key = { it.product.id }) { pwv ->
                                    val qtyInCart = cartCountByProductId[pwv.product.id] ?: BigDecimal.ZERO
                                    val category = categories.find { it.id == pwv.product.categoryId }
                                    QuickProductTile(
                                        item = pwv,
                                        category = category,
                                        currencySymbol = settings.currencySymbol,
                                        qtyInCart = qtyInCart,
                                        onClick = {
                                            if (pwv.sortedVariations.isNotEmpty()) {
                                                variationTarget = pwv
                                            } else {
                                                onAddProduct(pwv, null)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Sticky Mobile Order Bar
                    if (!isWide) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shadowElevation = 10.dp,
                            tonalElevation = 3.dp,
                            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(enabled = cartItems.isNotEmpty()) { showCartSheet = true }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (cartItems.isNotEmpty()) MaterialTheme.colorScheme.primaryContainer
                                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ShoppingBag,
                                                contentDescription = stringResource(R.string.cd_cart),
                                                tint = if (cartItems.isNotEmpty()) MaterialTheme.colorScheme.onPrimaryContainer
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = totalUnitsLabel,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                if (cartItems.isNotEmpty()) {
                                                    Icon(
                                                        imageVector = Icons.Filled.ExpandLess,
                                                        contentDescription = "View order items",
                                                        modifier = Modifier.size(18.dp),
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                            Text(
                                                text = if (cartItems.isEmpty()) "Tap products to start" else "Tap to edit qty & item disc.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        if (hasBillDiscount) {
                                            Text(
                                                text = "Sub ${MoneyMath.formatAmount(cartSubtotal, settings.currencySymbol)}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    textDecoration = TextDecoration.LineThrough
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            Text(
                                                text = "TOTAL",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = MoneyMath.formatAmount(cartTotal, settings.currencySymbol),
                                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                Spacer(Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Easy 1-tap Total Bill Discount Button
                                    Surface(
                                        onClick = { showBillDiscountDialog = true },
                                        enabled = cartItems.isNotEmpty(),
                                        color = if (hasBillDiscount) MaterialTheme.colorScheme.tertiaryContainer
                                        else MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = if (hasBillDiscount) MaterialTheme.colorScheme.onTertiaryContainer
                                        else MaterialTheme.colorScheme.onSecondaryContainer,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .height(54.dp)
                                            .testTag("billing_total_discount_button")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        ) {
                                            Icon(Icons.Filled.LocalOffer, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (hasBillDiscount) "-${MoneyMath.formatDiscountLabel(billDiscount.type, billDiscount.value, settings.currencySymbol)}" else "Discount",
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    Button(
                                        onClick = onCompleteBill,
                                        enabled = cartItems.isNotEmpty() && !isProcessingCheckout,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.tertiary,
                                            contentColor = MaterialTheme.colorScheme.onTertiary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(54.dp)
                                            .testTag("complete_bill_button")
                                    ) {
                                        if (isProcessingCheckout) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(22.dp),
                                                strokeWidth = 2.5.dp,
                                                color = MaterialTheme.colorScheme.onTertiary
                                            )
                                        } else {
                                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(20.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "Complete Bill",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // RIGHT SIDE PANE (Tablets / Wide foldables only)
                if (isWide) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "Current Order ($totalUnitsLabel)",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(Modifier.height(12.dp))
                            if (cartItems.isEmpty()) {
                                EmptyStatePanel(
                                    icon = Icons.Filled.ShoppingBag,
                                    title = "Empty Bill",
                                    subtitle = "Tap any item on the left to add it to this bill.",
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    items(cartItems, key = { it.id }) { item ->
                                        CartLineRow(
                                            item = item,
                                            currencySymbol = settings.currencySymbol,
                                            onIncrement = { onIncrementItem(item) },
                                            onDecrement = { onDecrementItem(item) },
                                            onTapQty = { editQtyTarget = item },
                                            onTapDiscount = { itemDiscountTarget = item },
                                            onRemove = { onRemoveItem(item) }
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                            // Bill-level discount row
                            BillDiscountSummaryRow(
                                subtotal = cartSubtotal,
                                hasBillDiscount = hasBillDiscount,
                                billDiscountLabel = billDiscButtonLabel,
                                currencySymbol = settings.currencySymbol,
                                enabled = cartItems.isNotEmpty(),
                                onClick = { showBillDiscountDialog = true }
                            )

                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("TOTAL", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = MoneyMath.formatAmount(cartTotal, settings.currencySymbol),
                                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = onCompleteBill,
                                enabled = cartItems.isNotEmpty() && !isProcessingCheckout,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                    contentColor = MaterialTheme.colorScheme.onTertiary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("complete_bill_button_wide")
                            ) {
                                Icon(Icons.Filled.Print, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Complete Bill", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            }
        }
    }

    // Variation Selector Bottom Sheet (Method B products)
    variationTarget?.let { productWithVars ->
        ModalBottomSheet(
            onDismissRequest = { variationTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = productWithVars.product.name,
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Select a variation to add",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                productWithVars.sortedVariations.forEachIndexed { idx, v ->
                    Surface(
                        onClick = {
                            onAddProduct(productWithVars, idx)
                            variationTarget = null
                        },
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("variation_option_$idx")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = v.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = MoneyMath.formatAmount(v.price, settings.currencySymbol),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    // Expandable Mobile Cart Bottom Sheet
    if (showCartSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCartSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Current Bill ($totalUnitsLabel)", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = {
                        showCartSheet = false
                        confirmClearCart = true
                    }) {
                        Text("Clear All", color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (cartItems.isEmpty()) {
                    Text(
                        text = "No items in bill.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((cartItems.size * 108).coerceAtMost(320).dp)
                    ) {
                        items(cartItems, key = { it.id }) { item ->
                            CartLineRow(
                                item = item,
                                currencySymbol = settings.currencySymbol,
                                onIncrement = { onIncrementItem(item) },
                                onDecrement = { onDecrementItem(item) },
                                onTapQty = { editQtyTarget = item },
                                onTapDiscount = { itemDiscountTarget = item },
                                onRemove = { onRemoveItem(item) }
                            )
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                BillDiscountSummaryRow(
                    subtotal = cartSubtotal,
                    hasBillDiscount = hasBillDiscount,
                    billDiscountLabel = billDiscButtonLabel,
                    currencySymbol = settings.currencySymbol,
                    enabled = cartItems.isNotEmpty(),
                    onClick = { showBillDiscountDialog = true }
                )

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("GRAND TOTAL", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = MoneyMath.formatAmount(cartTotal, settings.currencySymbol),
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        showCartSheet = false
                        onCompleteBill()
                    },
                    enabled = cartItems.isNotEmpty() && !isProcessingCheckout,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Complete Bill", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

    // Per-Item Discount Dialog
    itemDiscountTarget?.let { target ->
        DiscountDialog(
            title = "Item Discount",
            subtitle = "${target.displayName} (${MoneyMath.formatQuantity(target.quantity)} × ${MoneyMath.formatAmount(target.unitPrice, settings.currencySymbol)})",
            baseAmount = target.grossLineTotal,
            currencySymbol = settings.currencySymbol,
            initialType = target.discountType,
            initialValue = target.discountValue,
            onDismiss = { itemDiscountTarget = null },
            onApply = { type, valStr ->
                onApplyItemDiscount(target, type, valStr)
                itemDiscountTarget = null
            },
            onRemove = {
                onClearItemDiscount(target)
                itemDiscountTarget = null
            }
        )
    }

    // Total Bill Discount Dialog
    if (showBillDiscountDialog) {
        DiscountDialog(
            title = "Total Bill Discount",
            subtitle = "Applies to bill subtotal (${MoneyMath.formatAmount(cartSubtotal, settings.currencySymbol)})",
            baseAmount = cartSubtotal,
            currencySymbol = settings.currencySymbol,
            initialType = billDiscount.type,
            initialValue = billDiscount.value,
            onDismiss = { showBillDiscountDialog = false },
            onApply = { type, valStr ->
                onApplyBillDiscount(type, valStr)
                showBillDiscountDialog = false
            },
            onRemove = {
                onClearBillDiscount()
                showBillDiscountDialog = false
            }
        )
    }

    // Custom Item Dialog with Save to Menu switch
    if (showCustomItemDialog) {
        CustomItemDialog(
            categories = categories,
            defaultCategoryId = selectedCategoryId ?: categories.firstOrNull()?.id,
            currencySymbol = settings.currencySymbol,
            onDismiss = { showCustomItemDialog = false },
            onAdd = { name, price, qty, saveToMenu, catId ->
                onAddCustomItem(name, price, qty, saveToMenu, catId) {
                    showCustomItemDialog = false
                }
            }
        )
    }

    // Edit Exact/Decimal Quantity Dialog
    editQtyTarget?.let { target ->
        EditQuantityDialog(
            itemName = target.displayName,
            initialQty = MoneyMath.formatQuantity(target.quantity),
            onDismiss = { editQtyTarget = null },
            onSave = { qtyStr ->
                onSetItemQty(target, qtyStr)
                editQtyTarget = null
            }
        )
    }

    // Confirm Clear Cart
    if (confirmClearCart) {
        AlertDialog(
            onDismissRequest = { confirmClearCart = false },
            title = { Text("Clear current bill?") },
            text = { Text("All items and discounts in this open order will be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearCart = false
                    onClearCart()
                }) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearCart = false }) { Text("Cancel") }
            }
        )
    }

    // Checkout Result & Retry Print Dialog (Never creates duplicate bills!)
    checkoutResult?.let { result ->
        val previewText = remember(result.billWithItems, settings) {
            EscPosFormatter.buildReceiptPreviewText(result.billWithItems, settings, useDisplayCurrency = true)
        }
        AlertDialog(
            onDismissRequest = { if (!result.isPrinting) onDismissCheckoutResult() },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    when {
                        result.isPrinting -> CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                        result.printStatus == BillEntity.PRINT_STATUS_PRINTED -> Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        result.printStatus == BillEntity.PRINT_STATUS_FAILED -> Icon(
                            Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        else -> Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("Bill #${result.billWithItems.bill.billNumber}")
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = result.printMessage ?: "Bill saved safely.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (result.printStatus == BillEntity.PRINT_STATUS_FAILED) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    ReceiptPaperCard(
                        receiptText = previewText,
                        paperWidthMm = settings.paperWidthMm
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onDismissCheckoutResult,
                    enabled = !result.isPrinting,
                    modifier = Modifier.testTag("checkout_done_button")
                ) {
                    Text("Next Bill")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (result.printStatus == BillEntity.PRINT_STATUS_FAILED || result.printStatus == BillEntity.PRINT_STATUS_NO_PRINTER) {
                        if (printerState.connectionStatus == ConnectionStatus.CONNECTED) {
                            OutlinedButton(
                                onClick = onRetryPrint,
                                enabled = !result.isPrinting,
                                modifier = Modifier.testTag("checkout_retry_print_button")
                            ) {
                                Text("Retry Print")
                            }
                        } else {
                            TextButton(onClick = {
                                onDismissCheckoutResult()
                                onOpenPrinterSettings()
                            }) {
                                Text("Connect Printer")
                            }
                        }
                    } else if (result.printStatus == BillEntity.PRINT_STATUS_PRINTED) {
                        TextButton(onClick = onRetryPrint, enabled = !result.isPrinting) {
                            Text("Print Copy")
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun BillDiscountSummaryRow(
    subtotal: BigDecimal,
    hasBillDiscount: Boolean,
    billDiscountLabel: String,
    currencySymbol: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (hasBillDiscount) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Subtotal", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = MoneyMath.formatAmount(subtotal, currencySymbol),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Bill Discount",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                onClick = onClick,
                enabled = enabled,
                color = if (hasBillDiscount) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (hasBillDiscount) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                shape = CircleShape,
                modifier = Modifier.testTag("cart_bill_discount_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Icon(Icons.Filled.LocalOffer, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (hasBillDiscount) billDiscountLabel else "+ Add Discount",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickProductTile(
    item: ProductWithVariations,
    category: CategoryEntity?,
    currencySymbol: String,
    qtyInCart: BigDecimal,
    onClick: () -> Unit
) {
    val hasVars = item.sortedVariations.isNotEmpty()
    val priceText = if (hasVars) {
        val minP = item.sortedVariations.minOf { it.price }
        val maxP = item.sortedVariations.maxOf { it.price }
        if (minP.compareTo(maxP) == 0) MoneyMath.formatAmount(minP, currencySymbol)
        else "From ${MoneyMath.formatAmount(minP, currencySymbol)}"
    } else {
        MoneyMath.formatAmount(item.product.sellingPrice, currencySymbol)
    }

    val fallbackArtRes = when (category?.iconKey) {
        "pancakes" -> R.drawable.img_pancakes_thumb
        "fries" -> R.drawable.img_fries_thumb
        else -> null
    }
    val hasCustomPhoto = item.product.imagePath?.let { File(it).exists() } == true

    Surface(
        onClick = onClick,
        color = if (qtyInCart > BigDecimal.ZERO) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        else MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = if (qtyInCart > BigDecimal.ZERO) 2.dp else 1.dp,
            color = if (qtyInCart > BigDecimal.ZERO) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant
        ),
        tonalElevation = if (qtyInCart > BigDecimal.ZERO) 3.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(142.dp)
            .testTag("product_tile_${item.product.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    if (hasCustomPhoto) {
                        AsyncImage(
                            model = File(item.product.imagePath!!),
                            contentDescription = item.product.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else if (fallbackArtRes != null) {
                        Image(
                            painter = painterResource(id = fallbackArtRes),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RestaurantMenu,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    if (qtyInCart > BigDecimal.ZERO) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "×${MoneyMath.formatQuantity(qtyInCart)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    } else if (hasVars) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = CircleShape
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = "${item.sortedVariations.size}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                Column {
                    Text(
                        text = item.product.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = priceText,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CartLineRow(
    item: DraftCartItemEntity,
    currencySymbol: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onTapQty: () -> Unit,
    onTapDiscount: () -> Unit,
    onRemove: () -> Unit
) {
    val gross = item.grossLineTotal
    val net = item.netLineTotal
    val hasDisc = item.hasDiscount

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (hasDisc) {
                            Text(
                                text = MoneyMath.formatAmount(gross, currencySymbol),
                                style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.LineThrough),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = MoneyMath.formatAmount(net, currencySymbol),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                text = "${MoneyMath.formatAmount(item.unitPrice, currencySymbol)} each = ${MoneyMath.formatAmount(net, currencySymbol)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onDecrement,
                    modifier = Modifier.testTag("cart_dec_${item.id}")
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.cd_decrease_qty))
                }

                Surface(
                    onClick = onTapQty,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = MoneyMath.formatQuantity(item.quantity),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                IconButton(
                    onClick = onIncrement,
                    modifier = Modifier.testTag("cart_inc_${item.id}")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cd_increase_qty))
                }

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("cart_remove_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_remove),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Easy per-item discount chip row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onTapDiscount,
                    color = if (hasDisc) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (hasDisc) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    shape = CircleShape,
                    modifier = Modifier.testTag("cart_item_discount_${item.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Filled.LocalOffer, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (hasDisc) {
                                "-${MoneyMath.formatDiscountLabel(item.discountType, item.discountValue, currencySymbol)} (-${MoneyMath.formatAmount(item.discountAmount, currencySymbol)})"
                            } else {
                                "Item Discount"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomItemDialog(
    categories: List<CategoryEntity>,
    defaultCategoryId: Long?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onAdd: (name: String, price: String, qty: String, saveToMenu: Boolean, categoryId: Long?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("1") }
    var saveToMenu by remember { mutableStateOf(false) }
    var selectedCatId by remember { mutableStateOf(defaultCategoryId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Item") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Product name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_item_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text("Price ($currencySymbol)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_item_price_input")
                    )
                    OutlinedTextField(
                        value = qty,
                        onValueChange = { qty = it },
                        label = { Text("Quantity") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("custom_item_qty_input")
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Save to Menu", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Keep permanently for future orders",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = saveToMenu,
                            onCheckedChange = { saveToMenu = it },
                            modifier = Modifier.testTag("custom_item_save_to_menu_switch")
                        )
                    }
                }
                if (saveToMenu && categories.isNotEmpty()) {
                    Text("Category", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(categories, key = { it.id }) { cat ->
                            FilterChip(
                                selected = selectedCatId == cat.id,
                                onClick = { selectedCatId = cat.id },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name, price, qty, saveToMenu, selectedCatId) },
                modifier = Modifier.testTag("custom_item_confirm_button")
            ) {
                Text("Add to Bill")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditQuantityDialog(
    itemName: String,
    initialQty: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var qtyText by remember { mutableStateOf(initialQty) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set Quantity") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(itemName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Quantity (supports decimals e.g. 1.5)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(qtyText) }) { Text("Update") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
