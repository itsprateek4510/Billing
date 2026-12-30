package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.util.DiscountTypes
import com.example.util.MoneyMath
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface ProductDao {
    @Transaction
    @Query("SELECT * FROM products ORDER BY sortOrder ASC, id ASC")
    fun observeAllWithVariations(): Flow<List<ProductWithVariations>>

    @Transaction
    @Query("SELECT * FROM products WHERE isActive = 1 ORDER BY sortOrder ASC, id ASC")
    fun observeActiveWithVariations(): Flow<List<ProductWithVariations>>

    @Transaction
    @Query("SELECT * FROM products ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllWithVariations(): List<ProductWithVariations>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity): Long

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Update
    suspend fun updateProducts(products: List<ProductEntity>)

    @Delete
    suspend fun deleteProduct(product: ProductEntity)

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deleteProductById(id: Long)

    @Query("DELETE FROM products")
    suspend fun deleteAllProducts()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVariations(variations: List<ProductVariationEntity>)

    @Query("DELETE FROM product_variations WHERE productId = :productId")
    suspend fun deleteVariationsForProduct(productId: Long)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM products")
    suspend fun nextSortOrder(): Int

    @Transaction
    suspend fun saveProductWithVariations(
        product: ProductEntity,
        variations: List<ProductVariationEntity>
    ): Long {
        val productId = if (product.id == 0L) {
            insertProduct(product.copy(sortOrder = if (product.sortOrder == 0) nextSortOrder() else product.sortOrder))
        } else {
            updateProduct(product)
            product.id
        }
        deleteVariationsForProduct(productId)
        if (variations.isNotEmpty()) {
            insertVariations(
                variations.mapIndexed { idx, v ->
                    v.copy(id = 0L, productId = productId, sortOrder = idx)
                }
            )
        }
        return productId
    }
}

@Dao
interface BillDao {
    @Transaction
    @Query("SELECT * FROM bills ORDER BY createdAtMillis DESC, id DESC")
    fun observeAllBillsWithItems(): Flow<List<BillWithItems>>

    @Transaction
    @Query("SELECT * FROM bills WHERE dateKey = :dateKey ORDER BY createdAtMillis DESC, id DESC")
    fun observeBillsForDate(dateKey: String): Flow<List<BillWithItems>>

    @Transaction
    @Query("SELECT * FROM bills WHERE id = :billId LIMIT 1")
    suspend fun getBillWithItems(billId: Long): BillWithItems?

    @Transaction
    @Query("SELECT * FROM bills WHERE id = :billId LIMIT 1")
    fun observeBillWithItems(billId: Long): Flow<BillWithItems?>

    @Transaction
    @Query("SELECT * FROM bills ORDER BY createdAtMillis ASC, id ASC")
    suspend fun getAllBillsWithItems(): List<BillWithItems>

    @Query("SELECT COALESCE(MAX(billNumber), 0) + 1 FROM bills")
    suspend fun nextBillNumber(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBill(bill: BillEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBillItems(items: List<BillItemEntity>)

    @Query("UPDATE bills SET printStatus = :status, printError = :error, printCount = printCount + :incCount WHERE id = :billId")
    suspend fun updatePrintStatus(billId: Long, status: String, error: String?, incCount: Int)

    @Query("DELETE FROM bills")
    suspend fun deleteAllBills()

    @Query("SELECT * FROM bills WHERE id = :billId")
    suspend fun getBillById(billId: Long): BillEntity?

    @Query("DELETE FROM bills WHERE id = :billId")
    suspend fun deleteBillById(billId: Long)

    @Transaction
    suspend fun createBillTransaction(
        createdAtMillis: Long,
        dateKey: String,
        subtotalAmount: BigDecimal,
        discountType: String = DiscountTypes.NONE,
        discountValue: BigDecimal = MoneyMath.ZERO,
        discountAmount: BigDecimal = MoneyMath.ZERO,
        totalAmount: BigDecimal,
        itemCount: Int,
        shopNameSnapshot: String,
        items: List<BillItemEntity>
    ): Long {
        val number = nextBillNumber()
        val billId = insertBill(
            BillEntity(
                billNumber = number,
                createdAtMillis = createdAtMillis,
                dateKey = dateKey,
                totalAmount = totalAmount,
                itemCount = itemCount,
                shopNameSnapshot = shopNameSnapshot,
                printStatus = BillEntity.PRINT_STATUS_PENDING,
                printError = null,
                printCount = 0,
                subtotalAmount = subtotalAmount,
                discountType = discountType,
                discountValue = discountValue,
                discountAmount = discountAmount
            )
        )
        insertBillItems(items.map { it.copy(id = 0L, billId = billId) })
        return billId
    }
}

@Dao
interface DraftCartDao {
    @Query("SELECT * FROM draft_cart_items ORDER BY createdAtMillis ASC, id ASC")
    fun observeAll(): Flow<List<DraftCartItemEntity>>

    @Query("SELECT * FROM draft_cart_items ORDER BY createdAtMillis ASC, id ASC")
    suspend fun getAll(): List<DraftCartItemEntity>

    @Query("SELECT * FROM draft_cart_items WHERE productId = :productId AND ((variationId IS NULL AND :variationId IS NULL) OR variationId = :variationId) AND isCustomItem = 0 LIMIT 1")
    suspend fun findMatchingMenuItem(productId: Long, variationId: Long?): DraftCartItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DraftCartItemEntity): Long

    @Update
    suspend fun update(item: DraftCartItemEntity)

    @Delete
    suspend fun delete(item: DraftCartItemEntity)

    @Query("DELETE FROM draft_cart_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM draft_cart_items")
    suspend fun clearAll()
}
