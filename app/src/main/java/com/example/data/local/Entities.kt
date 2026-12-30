package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.util.DiscountTypes
import com.example.util.MoneyMath
import java.math.BigDecimal

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int = 0,
    val iconKey: String = "custom"
)

@Entity(
    tableName = "products",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("categoryId")]
)
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long?,
    val name: String,
    val sellingPrice: BigDecimal,
    val description: String = "",
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val imagePath: String? = null
)

@Entity(
    tableName = "product_variations",
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("productId")]
)
data class ProductVariationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val name: String,
    val price: BigDecimal,
    val sortOrder: Int = 0
)

data class ProductWithVariations(
    @Embedded val product: ProductEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "productId"
    )
    val variations: List<ProductVariationEntity>
) {
    val sortedVariations: List<ProductVariationEntity>
        get() = variations.sortedWith(compareBy({ it.sortOrder }, { it.id }))
}

@Entity(
    tableName = "bills",
    indices = [Index("dateKey"), Index("billNumber")]
)
data class BillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val billNumber: Int,
    val createdAtMillis: Long,
    val dateKey: String,
    val totalAmount: BigDecimal,
    val itemCount: Int,
    val shopNameSnapshot: String,
    val printStatus: String = PRINT_STATUS_PENDING,
    val printError: String? = null,
    val printCount: Int = 0,
    val subtotalAmount: BigDecimal = totalAmount,
    val discountType: String = DiscountTypes.NONE,
    val discountValue: BigDecimal = MoneyMath.ZERO,
    val discountAmount: BigDecimal = MoneyMath.ZERO
) {
    companion object {
        const val PRINT_STATUS_PENDING = "PENDING"
        const val PRINT_STATUS_PRINTED = "PRINTED"
        const val PRINT_STATUS_FAILED = "FAILED"
        const val PRINT_STATUS_NO_PRINTER = "NO_PRINTER"
    }
}

@Entity(
    tableName = "bill_items",
    foreignKeys = [
        ForeignKey(
            entity = BillEntity::class,
            parentColumns = ["id"],
            childColumns = ["billId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("billId")]
)
data class BillItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val billId: Long,
    // Intentionally NOT a foreign key so deleting/editing products never changes past receipts
    val productId: Long? = null,
    val productNameSnapshot: String,
    val variationNameSnapshot: String? = null,
    val unitPriceSnapshot: BigDecimal,
    val quantity: BigDecimal,
    val lineTotal: BigDecimal,
    val isCustomItem: Boolean = false,
    val discountType: String = DiscountTypes.NONE,
    val discountValue: BigDecimal = MoneyMath.ZERO,
    val discountAmount: BigDecimal = MoneyMath.ZERO
)

data class BillWithItems(
    @Embedded val bill: BillEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "billId"
    )
    val items: List<BillItemEntity>
)

@Entity(tableName = "draft_cart_items")
data class DraftCartItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long? = null,
    val variationId: Long? = null,
    val productName: String,
    val variationName: String? = null,
    val unitPrice: BigDecimal,
    val quantity: BigDecimal,
    val isCustomItem: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val discountType: String = DiscountTypes.NONE,
    val discountValue: BigDecimal = MoneyMath.ZERO
) {
    val displayName: String
        get() = if (variationName.isNullOrBlank()) productName else "$productName ($variationName)"

    val grossLineTotal: BigDecimal
        get() = MoneyMath.lineTotal(quantity, unitPrice)

    val discountAmount: BigDecimal
        get() = MoneyMath.calculateDiscountAmount(grossLineTotal, discountType, discountValue)

    val netLineTotal: BigDecimal
        get() = MoneyMath.applyDiscount(grossLineTotal, discountType, discountValue)

    val hasDiscount: Boolean
        get() = MoneyMath.hasDiscount(discountType, discountValue) && discountAmount > BigDecimal.ZERO
}
