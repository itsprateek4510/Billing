package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.AppDatabase
import com.example.data.local.AppSettings
import com.example.data.local.BillDiscountState
import com.example.data.local.BillItemEntity
import com.example.data.local.BillWithItems
import com.example.data.local.CategoryEntity
import com.example.data.local.DraftCartItemEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.ProductEntity
import com.example.data.local.ProductVariationEntity
import com.example.data.local.ProductWithVariations
import com.example.util.DiscountTypes
import com.example.util.MoneyMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.math.BigDecimal
import java.util.UUID

data class DailySalesSummary(
    val dateKey: String,
    val totalSales: BigDecimal,
    val billCount: Int,
    val averageBillValue: BigDecimal
)

class CartBillRepository(
    private val context: Context,
    val db: AppDatabase,
    val prefs: PreferencesRepository
) {
    private val categoryDao = db.categoryDao()
    private val productDao = db.productDao()
    private val billDao = db.billDao()
    private val draftCartDao = db.draftCartDao()

    val categories: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val allProducts: Flow<List<ProductWithVariations>> = productDao.observeAllWithVariations()
    val activeProducts: Flow<List<ProductWithVariations>> = productDao.observeActiveWithVariations()
    val allBills: Flow<List<BillWithItems>> = billDao.observeAllBillsWithItems()
    val draftCartItems: Flow<List<DraftCartItemEntity>> = draftCartDao.observeAll()
    val draftBillDiscount: Flow<BillDiscountState> = prefs.draftBillDiscountFlow
    val settings: Flow<AppSettings> = prefs.settingsFlow

    fun observeBill(billId: Long): Flow<BillWithItems?> = billDao.observeBillWithItems(billId)

    suspend fun getBillWithItems(billId: Long): BillWithItems? = billDao.getBillWithItems(billId)

    suspend fun saveCategory(name: String, iconKey: String = "custom", existingId: Long = 0L, existingSortOrder: Int? = null): Long {
        val cleaned = name.trim()
        require(cleaned.isNotEmpty()) { "Category name cannot be empty" }
        return if (existingId == 0L) {
            val nextOrder = (categoryDao.getAll().maxOfOrNull { it.sortOrder } ?: -1) + 1
            categoryDao.insert(CategoryEntity(name = cleaned, sortOrder = nextOrder, iconKey = iconKey))
        } else {
            val entity = CategoryEntity(
                id = existingId,
                name = cleaned,
                sortOrder = existingSortOrder ?: 0,
                iconKey = iconKey
            )
            categoryDao.update(entity)
            existingId
        }
    }

    suspend fun deleteCategory(category: CategoryEntity) {
        categoryDao.delete(category)
    }

    suspend fun saveProduct(
        productId: Long,
        categoryId: Long?,
        name: String,
        sellingPrice: BigDecimal,
        description: String,
        isActive: Boolean,
        sortOrder: Int,
        imagePath: String?,
        variations: List<Pair<String, BigDecimal>>
    ): Long {
        val product = ProductEntity(
            id = productId,
            categoryId = categoryId,
            name = name.trim(),
            sellingPrice = sellingPrice,
            description = description.trim(),
            isActive = isActive,
            sortOrder = sortOrder,
            imagePath = imagePath
        )
        val variationEntities = variations
            .filter { it.first.isNotBlank() && it.second > BigDecimal.ZERO }
            .mapIndexed { idx, (vName, vPrice) ->
                ProductVariationEntity(
                    productId = productId,
                    name = vName.trim(),
                    price = vPrice,
                    sortOrder = idx
                )
            }
        return productDao.saveProductWithVariations(product, variationEntities)
    }

    suspend fun toggleProductActive(product: ProductEntity) {
        productDao.updateProduct(product.copy(isActive = !product.isActive))
    }

    suspend fun deleteProduct(product: ProductEntity) {
        // Delete local copied image file if present; past bills remain intact (no FK)
        product.imagePath?.let { path ->
            runCatching { File(path).takeIf { it.exists() }?.delete() }
        }
        productDao.deleteProduct(product)
    }

    suspend fun swapProductOrder(first: ProductEntity, second: ProductEntity, orderedList: List<ProductEntity>) {
        val updated = orderedList.mapIndexed { idx, prod ->
            val targetOrder = when (prod.id) {
                first.id -> orderedList.indexOfFirst { it.id == second.id }
                second.id -> orderedList.indexOfFirst { it.id == first.id }
                else -> idx
            }
            prod.copy(sortOrder = targetOrder)
        }
        productDao.updateProducts(updated)
    }

    /** Copies a Photo Picker URI into internal app storage so no storage permissions are needed. */
    suspend fun copyImageToInternalStorage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "product_images").apply { if (!exists()) mkdirs() }
            val dest = File(dir, "prod_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext null
            dest.absolutePath
        }.getOrNull()
    }

    // --- Draft Cart Operations (persisted so crashes/restarts don't drop active orders) ---

    suspend fun addMenuItemToCart(product: ProductEntity, variation: ProductVariationEntity?) {
        val existing = draftCartDao.findMatchingMenuItem(product.id, variation?.id)
        if (existing != null) {
            draftCartDao.update(
                existing.copy(
                    quantity = existing.quantity.add(BigDecimal.ONE),
                    unitPrice = variation?.price ?: product.sellingPrice,
                    productName = product.name,
                    variationName = variation?.name
                )
            )
        } else {
            draftCartDao.insert(
                DraftCartItemEntity(
                    productId = product.id,
                    variationId = variation?.id,
                    productName = product.name,
                    variationName = variation?.name,
                    unitPrice = variation?.price ?: product.sellingPrice,
                    quantity = BigDecimal.ONE,
                    isCustomItem = false
                )
            )
        }
    }

    suspend fun addCustomItemToCart(
        name: String,
        unitPrice: BigDecimal,
        quantity: BigDecimal,
        saveToMenu: Boolean,
        categoryId: Long?
    ) {
        var savedProductId: Long? = null
        if (saveToMenu) {
            savedProductId = saveProduct(
                productId = 0L,
                categoryId = categoryId,
                name = name,
                sellingPrice = unitPrice,
                description = "",
                isActive = true,
                sortOrder = 0,
                imagePath = null,
                variations = emptyList()
            )
        }
        draftCartDao.insert(
            DraftCartItemEntity(
                productId = savedProductId,
                variationId = null,
                productName = name.trim(),
                variationName = null,
                unitPrice = unitPrice,
                quantity = quantity,
                isCustomItem = !saveToMenu
            )
        )
    }

    suspend fun updateCartItemQuantity(item: DraftCartItemEntity, newQty: BigDecimal) {
        if (newQty <= BigDecimal.ZERO) {
            draftCartDao.delete(item)
        } else {
            draftCartDao.update(item.copy(quantity = newQty.stripTrailingZeros()))
        }
    }

    suspend fun incrementCartItem(item: DraftCartItemEntity) {
        draftCartDao.update(item.copy(quantity = item.quantity.add(BigDecimal.ONE).stripTrailingZeros()))
    }

    suspend fun decrementCartItem(item: DraftCartItemEntity) {
        val next = item.quantity.subtract(BigDecimal.ONE)
        if (next <= BigDecimal.ZERO) {
            draftCartDao.delete(item)
        } else {
            draftCartDao.update(item.copy(quantity = next.stripTrailingZeros()))
        }
    }

    suspend fun setCartItemDiscount(item: DraftCartItemEntity, type: String, value: BigDecimal) {
        draftCartDao.update(
            item.copy(
                discountType = type,
                discountValue = value.stripTrailingZeros()
            )
        )
    }

    suspend fun clearCartItemDiscount(item: DraftCartItemEntity) {
        draftCartDao.update(
            item.copy(
                discountType = DiscountTypes.NONE,
                discountValue = MoneyMath.ZERO
            )
        )
    }

    suspend fun setBillDiscount(type: String, value: BigDecimal) {
        prefs.setDraftBillDiscount(type, value)
    }

    suspend fun clearBillDiscount() {
        prefs.clearDraftBillDiscount()
    }

    suspend fun removeCartItem(item: DraftCartItemEntity) {
        draftCartDao.delete(item)
        if (draftCartDao.getAll().isEmpty()) {
            prefs.clearDraftBillDiscount()
        }
    }

    suspend fun clearCart() {
        draftCartDao.clearAll()
        prefs.clearDraftBillDiscount()
    }

    // --- Atomic Bill Checkout ---

    suspend fun completeCurrentBill(): Result<BillWithItems> = withContext(Dispatchers.IO) {
        val cart = draftCartDao.getAll()
        if (cart.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Cannot complete an empty bill."))
        }
        val settings = prefs.getSettings()
        val billDiscountState = prefs.getDraftBillDiscount()
        val now = System.currentTimeMillis()
        val dateKey = MoneyMath.toDateKey(now)
        val billItems = cart.map { item ->
            val discAmt = item.discountAmount
            val netTotal = item.netLineTotal
            val effectiveType = if (item.hasDiscount) item.discountType else DiscountTypes.NONE
            val effectiveVal = if (item.hasDiscount) item.discountValue else MoneyMath.ZERO
            BillItemEntity(
                billId = 0L,
                productId = item.productId,
                productNameSnapshot = item.productName,
                variationNameSnapshot = item.variationName,
                unitPriceSnapshot = item.unitPrice,
                quantity = item.quantity,
                lineTotal = netTotal,
                isCustomItem = item.isCustomItem,
                discountType = effectiveType,
                discountValue = effectiveVal,
                discountAmount = discAmt
            )
        }
        val subtotal = MoneyMath.sum(billItems.map { it.lineTotal })
        val billDiscAmt = MoneyMath.calculateDiscountAmount(subtotal, billDiscountState.type, billDiscountState.value)
        val hasBillDisc = billDiscountState.isActive && billDiscAmt > BigDecimal.ZERO
        val grandTotal = MoneyMath.applyDiscount(subtotal, billDiscountState.type, billDiscountState.value)

        val billId = billDao.createBillTransaction(
            createdAtMillis = now,
            dateKey = dateKey,
            subtotalAmount = subtotal,
            discountType = if (hasBillDisc) billDiscountState.type else DiscountTypes.NONE,
            discountValue = if (hasBillDisc) billDiscountState.value else MoneyMath.ZERO,
            discountAmount = billDiscAmt,
            totalAmount = grandTotal,
            itemCount = billItems.size,
            shopNameSnapshot = settings.shopName,
            items = billItems
        )
        draftCartDao.clearAll()
        prefs.clearDraftBillDiscount()
        val saved = billDao.getBillWithItems(billId)
            ?: return@withContext Result.failure(IllegalStateException("Bill saved but could not be reloaded."))
        Result.success(saved)
    }

    suspend fun recordPrintResult(billId: Long, status: String, error: String?, incrementCount: Boolean) {
        billDao.updatePrintStatus(
            billId = billId,
            status = status,
            error = error,
            incCount = if (incrementCount) 1 else 0
        )
    }

    suspend fun deleteBill(billId: Long) {
        billDao.deleteBillById(billId)
    }

    companion object {
        fun computeDailySummaries(bills: List<BillWithItems>): List<DailySalesSummary> {
            return bills
                .groupBy { it.bill.dateKey }
                .entries
                .sortedByDescending { it.key }
                .map { (dateKey, dayBills) ->
                    val total = MoneyMath.sum(dayBills.map { it.bill.totalAmount })
                    val count = dayBills.size
                    DailySalesSummary(
                        dateKey = dateKey,
                        totalSales = total,
                        billCount = count,
                        averageBillValue = MoneyMath.average(total, count)
                    )
                }
        }
    }
}
