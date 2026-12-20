package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AppSettings
import com.example.data.local.CategoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.ProductWithVariations
import com.example.ui.components.CartBillTopBar
import com.example.ui.components.EmptyStatePanel
import com.example.util.MoneyMath
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageMenuScreen(
    settings: AppSettings,
    categories: List<CategoryEntity>,
    products: List<ProductWithVariations>,
    onBack: () -> Unit,
    onSaveCategory: (String, String, CategoryEntity?) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onSaveProduct: (
        productId: Long,
        categoryId: Long?,
        name: String,
        priceText: String,
        description: String,
        isActive: Boolean,
        sortOrder: Int,
        imagePath: String?,
        variations: List<Pair<String, String>>,
        onSaved: () -> Unit
    ) -> Unit,
    onToggleActive: (ProductEntity) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit,
    onMoveProduct: (ProductEntity, Int, List<ProductEntity>) -> Unit,
    onImportPhoto: (android.net.Uri, (String?) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var editingProduct by remember { mutableStateOf<ProductWithVariations?>(null) }
    var showNewProductSheet by remember { mutableStateOf(false) }
    var showCategoriesSheet by remember { mutableStateOf(false) }
    var deleteProductTarget by remember { mutableStateOf<ProductEntity?>(null) }

    val filteredProducts = remember(products, selectedCategoryId, searchQuery) {
        products.filter { pwv ->
            val matchCat = selectedCategoryId == null || pwv.product.categoryId == selectedCategoryId
            val matchSearch = searchQuery.isBlank() ||
                pwv.product.name.contains(searchQuery, ignoreCase = true) ||
                pwv.variations.any { it.name.contains(searchQuery, ignoreCase = true) }
            matchCat && matchSearch
        }
    }

    val orderedAllEntities = remember(products) { products.map { it.product } }

    Scaffold(
        topBar = {
            CartBillTopBar(
                title = "Manage Menu",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { showCategoriesSheet = true },
                        modifier = Modifier.testTag("manage_categories_button")
                    ) {
                        Icon(Icons.Filled.Category, contentDescription = "Manage categories")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingProduct = null
                    showNewProductSheet = true
                },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add Product") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_product_fab")
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
            ) {
                // Search field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search products or variations...") },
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
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("menu_search_input")
                )

                // Category filter chips + quick manage categories chip
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = { selectedCategoryId = null },
                            label = { Text("All (${products.size})") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                    items(categories, key = { it.id }) { cat ->
                        val count = products.count { it.product.categoryId == cat.id }
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text("${cat.name} ($count)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                // Product List
                if (products.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Filled.RestaurantMenu,
                        title = "Build your own menu",
                        subtitle = "Create individual items (e.g., Chocolate Mini Pancakes) or add one product with size/flavor variations (e.g., Small / Medium / Large). You control every name and price.",
                        action = {
                            Button(onClick = {
                                editingProduct = null
                                showNewProductSheet = true
                            }) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Add First Product")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                } else if (filteredProducts.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Filled.Search,
                        title = "No products in this filter",
                        subtitle = "Switch categories or tap Add Product.",
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    val canReorder = searchQuery.isBlank() && selectedCategoryId == null
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        itemsIndexed(filteredProducts, key = { _, pwv -> pwv.product.id }) { index, pwv ->
                            val category = categories.find { it.id == pwv.product.categoryId }
                            MenuProductCard(
                                pwv = pwv,
                                category = category,
                                currencySymbol = settings.currencySymbol,
                                showReorder = canReorder,
                                canMoveUp = index > 0,
                                canMoveDown = index < filteredProducts.lastIndex,
                                onMoveUp = { onMoveProduct(pwv.product, -1, orderedAllEntities) },
                                onMoveDown = { onMoveProduct(pwv.product, +1, orderedAllEntities) },
                                onToggleActive = { onToggleActive(pwv.product) },
                                onEdit = {
                                    editingProduct = pwv
                                    showNewProductSheet = true
                                },
                                onDelete = { deleteProductTarget = pwv.product }
                            )
                        }
                    }
                }
            }
        }
    }

    // Add / Edit Product Sheet (Supports both simple items and items with variations + Photo Picker)
    if (showNewProductSheet) {
        ProductEditorSheet(
            initial = editingProduct,
            categories = categories,
            defaultCategoryId = selectedCategoryId ?: categories.firstOrNull()?.id,
            currencySymbol = settings.currencySymbol,
            onDismiss = { showNewProductSheet = false },
            onImportPhoto = onImportPhoto,
            onSave = { name, catId, price, desc, active, imagePath, variations ->
                onSaveProduct(
                    editingProduct?.product?.id ?: 0L,
                    catId,
                    name,
                    price,
                    desc,
                    active,
                    editingProduct?.product?.sortOrder ?: 0,
                    imagePath,
                    variations
                ) {
                    showNewProductSheet = false
                }
            }
        )
    }

    // Category Management Bottom Sheet
    if (showCategoriesSheet) {
        ManageCategoriesSheet(
            categories = categories,
            onDismiss = { showCategoriesSheet = false },
            onSaveCategory = onSaveCategory,
            onDeleteCategory = onDeleteCategory
        )
    }

    // Delete product confirmation
    deleteProductTarget?.let { prod ->
        AlertDialog(
            onDismissRequest = { deleteProductTarget = null },
            title = { Text("Delete \"${prod.name}\"?") },
            text = { Text("This removes the product from your menu. Previous bills using this item will remain completely unchanged.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteProduct(prod)
                    deleteProductTarget = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteProductTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MenuProductCard(
    pwv: ProductWithVariations,
    category: CategoryEntity?,
    currencySymbol: String,
    showReorder: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleActive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val p = pwv.product
    val hasVars = pwv.sortedVariations.isNotEmpty()
    val hasCustomPhoto = p.imagePath?.let { File(it).exists() } == true
    val fallbackArtRes = when (category?.iconKey) {
        "pancakes" -> R.drawable.img_pancakes_thumb
        "fries" -> R.drawable.img_fries_thumb
        else -> null
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (p.isActive) 1f else 0.62f)
            .testTag("menu_product_card_${p.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasCustomPhoto) {
                    AsyncImage(
                        model = File(p.imagePath!!),
                        contentDescription = stringResource(R.string.cd_product_photo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else if (fallbackArtRes != null) {
                    Image(
                        painter = painterResource(id = fallbackArtRes),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestaurantMenu,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = p.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        category?.let {
                            Text(
                                text = it.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (hasVars) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = CircleShape
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(11.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = "${pwv.sortedVariations.size} variations",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                    if (!hasVars) {
                        Text(
                            text = MoneyMath.formatAmount(p.sellingPrice, currencySymbol),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(
                            text = pwv.sortedVariations.joinToString(" • ") {
                                "${it.name}: ${MoneyMath.formatAmount(it.price, currencySymbol)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Switch(
                    checked = p.isActive,
                    onCheckedChange = { onToggleActive() },
                    modifier = Modifier.testTag("menu_toggle_${p.id}")
                )
            }

            if (p.description.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = p.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showReorder) {
                    Row {
                        IconButton(
                            onClick = onMoveUp,
                            enabled = canMoveUp,
                            modifier = Modifier.testTag("menu_up_${p.id}")
                        ) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = stringResource(R.string.cd_move_up))
                        }
                        IconButton(
                            onClick = onMoveDown,
                            enabled = canMoveDown,
                            modifier = Modifier.testTag("menu_down_${p.id}")
                        ) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = stringResource(R.string.cd_move_down))
                        }
                    }
                } else {
                    Text(
                        text = if (p.isActive) "Active" else "Hidden",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }

                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("menu_edit_${p.id}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.cd_edit))
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("menu_delete_${p.id}")
                    ) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditorSheet(
    initial: ProductWithVariations?,
    categories: List<CategoryEntity>,
    defaultCategoryId: Long?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onImportPhoto: (android.net.Uri, (String?) -> Unit) -> Unit,
    onSave: (
        name: String,
        categoryId: Long?,
        price: String,
        description: String,
        isActive: Boolean,
        imagePath: String?,
        variations: List<Pair<String, String>>
    ) -> Unit
) {
    var name by remember { mutableStateOf(initial?.product?.name ?: "") }
    var categoryId by remember { mutableStateOf(initial?.product?.categoryId ?: defaultCategoryId) }
    var price by remember {
        mutableStateOf(
            initial?.product?.sellingPrice?.stripTrailingZeros()?.toPlainString() ?: ""
        )
    }
    var description by remember { mutableStateOf(initial?.product?.description ?: "") }
    var isActive by remember { mutableStateOf(initial?.product?.isActive ?: true) }
    var imagePath by remember { mutableStateOf(initial?.product?.imagePath) }
    var useVariations by remember { mutableStateOf(initial?.sortedVariations?.isNotEmpty() == true) }
    val variations = remember {
        mutableStateListOf<Pair<String, String>>().apply {
            if (initial?.sortedVariations?.isNotEmpty() == true) {
                initial.sortedVariations.forEach {
                    add(it.name to it.price.stripTrailingZeros().toPlainString())
                }
            } else {
                add("" to "")
                add("" to "")
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportPhoto(uri) { savedPath ->
                if (savedPath != null) imagePath = savedPath
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "Add Product" else "Edit Product",
                style = MaterialTheme.typography.headlineSmall
            )

            // Optional photo picker row (Zero broad storage permissions!)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (imagePath != null && File(imagePath!!).exists()) {
                    AsyncImage(
                        model = File(imagePath!!),
                        contentDescription = stringResource(R.string.cd_product_photo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.AddPhotoAlternate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                ) {
                    Text(if (imagePath == null) "Add Photo (Optional)" else "Change Photo")
                }
                if (imagePath != null) {
                    IconButton(onClick = { imagePath = null }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_clear_photo))
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Product name *") },
                placeholder = { Text("e.g. Nutella Mini Pancakes or French Fries") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_name_input")
            )

            if (categories.isNotEmpty()) {
                Text("Category", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = categoryId == cat.id,
                            onClick = { categoryId = cat.id },
                            label = { Text(cat.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            // Toggle between Method A (single price) and Method B (selectable variations)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Has Variations", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "e.g. Small / Medium / Large or Classic / Peri Peri / Cheese",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = useVariations,
                        onCheckedChange = { useVariations = it },
                        modifier = Modifier.testTag("product_use_variations_switch")
                    )
                }
            }

            if (!useVariations) {
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it },
                    label = { Text("Selling price ($currencySymbol) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_price_input")
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Variations & Prices", style = MaterialTheme.typography.labelLarge)
                    variations.forEachIndexed { index, (vName, vPrice) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = vName,
                                onValueChange = { variations[index] = it to vPrice },
                                label = { Text("Variation") },
                                placeholder = { Text("Small") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("variation_name_$index")
                            )
                            OutlinedTextField(
                                value = vPrice,
                                onValueChange = { variations[index] = vName to it },
                                label = { Text("Price") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .testTag("variation_price_$index")
                            )
                            IconButton(
                                onClick = { if (variations.size > 1) variations.removeAt(index) },
                                enabled = variations.size > 1
                            ) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Remove variation",
                                    tint = if (variations.size > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                    TextButton(
                        onClick = { variations.add("" to "") },
                        modifier = Modifier.testTag("add_variation_row_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Variation")
                    }
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description (optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Show in Quick Billing", style = MaterialTheme.typography.titleSmall)
                Switch(checked = isActive, onCheckedChange = { isActive = it })
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = {
                    val activeVars = if (useVariations) variations.toList() else emptyList()
                    onSave(name, categoryId, price, description, isActive, imagePath, activeVars)
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_product_button")
            ) {
                Text(if (initial == null) "Save Product" else "Update Product", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManageCategoriesSheet(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSaveCategory: (String, String, CategoryEntity?) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var editingCat by remember { mutableStateOf<CategoryEntity?>(null) }
    var iconKey by remember { mutableStateOf("custom") }
    var deleteTarget by remember { mutableStateOf<CategoryEntity?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Manage Categories", style = MaterialTheme.typography.headlineSmall)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(if (editingCat == null) "New category name" else "Rename category") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("category_name_input")
                )
                Button(
                    onClick = {
                        onSaveCategory(newName, iconKey, editingCat)
                        newName = ""
                        editingCat = null
                        iconKey = "custom"
                    },
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("save_category_button")
                ) {
                    Text(if (editingCat == null) "Add" else "Save")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("pancakes" to "Pancakes", "fries" to "Fries", "custom" to "General").forEach { (key, label) ->
                    FilterChip(
                        selected = iconKey == key,
                        onClick = { iconKey = key },
                        label = { Text(label) }
                    )
                }
            }

            HorizontalDivider()

            if (categories.isEmpty()) {
                Text(
                    "No categories yet. Add one above.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                categories.forEach { cat ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(cat.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                editingCat = cat
                                newName = cat.name
                                iconKey = cat.iconKey
                            }) {
                                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.cd_edit))
                            }
                            IconButton(onClick = { deleteTarget = cat }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { cat ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete category \"${cat.name}\"?") },
            text = { Text("Products inside will stay in your menu as uncategorized.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteCategory(cat)
                    deleteTarget = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}
