package com.example.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.AppSettings
import com.example.data.local.BillEntity
import com.example.data.local.BillItemEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.ProductEntity
import com.example.data.local.ProductVariationEntity
import com.example.data.local.ThemeMode
import com.example.util.DiscountTypes
import com.example.util.MoneyMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal

enum class BackupScope { FULL, MENU_ONLY, BILLS_ONLY }

data class RestoreSummary(
    val categoriesRestored: Int,
    val productsRestored: Int,
    val billsRestored: Int
)

class BackupManager(
    private val context: Context,
    private val db: AppDatabase,
    private val prefs: PreferencesRepository
) {
    suspend fun exportToUri(uri: Uri, scope: BackupScope): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject().apply {
                put("app", "CartBill")
                put("version", 2)
                put("scope", scope.name)
                put("exportedAtMillis", System.currentTimeMillis())
            }

            if (scope == BackupScope.FULL || scope == BackupScope.MENU_ONLY) {
                val categories = db.categoryDao().getAll()
                val productsWithVars = db.productDao().getAllWithVariations()

                val catArr = JSONArray()
                categories.forEach { cat ->
                    catArr.put(JSONObject().apply {
                        put("id", cat.id)
                        put("name", cat.name)
                        put("sortOrder", cat.sortOrder)
                        put("iconKey", cat.iconKey)
                    })
                }
                root.put("categories", catArr)

                val prodArr = JSONArray()
                productsWithVars.forEach { pwv ->
                    val p = pwv.product
                    val varArr = JSONArray()
                    pwv.sortedVariations.forEach { v ->
                        varArr.put(JSONObject().apply {
                            put("name", v.name)
                            put("price", v.price.stripTrailingZeros().toPlainString())
                            put("sortOrder", v.sortOrder)
                        })
                    }
                    prodArr.put(JSONObject().apply {
                        put("id", p.id)
                        put("categoryId", p.categoryId ?: JSONObject.NULL)
                        put("name", p.name)
                        put("sellingPrice", p.sellingPrice.stripTrailingZeros().toPlainString())
                        put("description", p.description)
                        put("isActive", p.isActive)
                        put("sortOrder", p.sortOrder)
                        put("variations", varArr)
                    })
                }
                root.put("products", prodArr)
            }

            if (scope == BackupScope.FULL || scope == BackupScope.BILLS_ONLY) {
                val bills = db.billDao().getAllBillsWithItems()
                val billArr = JSONArray()
                bills.forEach { bwi ->
                    val b = bwi.bill
                    val itemArr = JSONArray()
                    bwi.items.forEach { item ->
                        itemArr.put(JSONObject().apply {
                            put("productNameSnapshot", item.productNameSnapshot)
                            put("variationNameSnapshot", item.variationNameSnapshot ?: JSONObject.NULL)
                            put("unitPriceSnapshot", item.unitPriceSnapshot.stripTrailingZeros().toPlainString())
                            put("quantity", item.quantity.stripTrailingZeros().toPlainString())
                            put("lineTotal", item.lineTotal.stripTrailingZeros().toPlainString())
                            put("isCustomItem", item.isCustomItem)
                            put("discountType", item.discountType)
                            put("discountValue", item.discountValue.stripTrailingZeros().toPlainString())
                            put("discountAmount", item.discountAmount.stripTrailingZeros().toPlainString())
                        })
                    }
                    billArr.put(JSONObject().apply {
                        put("billNumber", b.billNumber)
                        put("createdAtMillis", b.createdAtMillis)
                        put("dateKey", b.dateKey)
                        put("subtotalAmount", b.subtotalAmount.stripTrailingZeros().toPlainString())
                        put("discountType", b.discountType)
                        put("discountValue", b.discountValue.stripTrailingZeros().toPlainString())
                        put("discountAmount", b.discountAmount.stripTrailingZeros().toPlainString())
                        put("totalAmount", b.totalAmount.stripTrailingZeros().toPlainString())
                        put("itemCount", b.itemCount)
                        put("shopNameSnapshot", b.shopNameSnapshot)
                        put("printStatus", b.printStatus)
                        put("printCount", b.printCount)
                        put("items", itemArr)
                    })
                }
                root.put("bills", billArr)
            }

            if (scope == BackupScope.FULL) {
                val s = prefs.getSettings()
                root.put("settings", JSONObject().apply {
                    put("shopName", s.shopName)
                    put("currencySymbol", s.currencySymbol)
                    put("paperWidthMm", s.paperWidthMm)
                    put("autoPrintOnComplete", s.autoPrintOnComplete)
                    put("centerShopName", s.centerShopName)
                    put("boldTotal", s.boldTotal)
                    put("feedLinesAfterPrint", s.feedLinesAfterPrint)
                    put("extraTopBlankLines", s.extraTopBlankLines)
                    put("themeMode", s.themeMode.name)
                })
            }

            val jsonString = root.toString(2)
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(jsonString.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Unable to open destination file for writing.")

            when (scope) {
                BackupScope.FULL -> "Full backup saved successfully."
                BackupScope.MENU_ONLY -> "Menu exported successfully."
                BackupScope.BILLS_ONLY -> "Bill history exported successfully."
            }
        }
    }

    suspend fun restoreFromUri(uri: Uri): Result<RestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Unable to read backup file.")

            val root = JSONObject(content)
            val appTag = root.optString("app")
            if (appTag != "CartBill") {
                error("Selected file is not a valid CartBill backup.")
            }

            var catCount = 0
            var prodCount = 0
            var billCount = 0

            val hasMenu = root.has("categories") || root.has("products")
            val hasBills = root.has("bills")

            db.withTransaction {
                val categoryIdMap = mutableMapOf<Long, Long>()

                if (hasMenu) {
                    db.productDao().deleteAllProducts()
                    db.categoryDao().deleteAll()

                    val catArr = root.optJSONArray("categories") ?: JSONArray()
                    for (i in 0 until catArr.length()) {
                        val obj = catArr.getJSONObject(i)
                        val oldId = obj.optLong("id", i.toLong() + 1)
                        val newId = db.categoryDao().insert(
                            CategoryEntity(
                                name = obj.getString("name"),
                                sortOrder = obj.optInt("sortOrder", i),
                                iconKey = obj.optString("iconKey", "custom")
                            )
                        )
                        categoryIdMap[oldId] = newId
                        catCount++
                    }

                    val prodArr = root.optJSONArray("products") ?: JSONArray()
                    for (i in 0 until prodArr.length()) {
                        val obj = prodArr.getJSONObject(i)
                        val oldCatId = if (obj.isNull("categoryId")) null else obj.optLong("categoryId")
                        val mappedCatId = oldCatId?.let { categoryIdMap[it] }
                        val prodId = db.productDao().insertProduct(
                            ProductEntity(
                                categoryId = mappedCatId,
                                name = obj.getString("name"),
                                sellingPrice = obj.getString("sellingPrice").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                                description = obj.optString("description", ""),
                                isActive = obj.optBoolean("isActive", true),
                                sortOrder = obj.optInt("sortOrder", i),
                                imagePath = null
                            )
                        )
                        val varArr = obj.optJSONArray("variations") ?: JSONArray()
                        val variations = mutableListOf<ProductVariationEntity>()
                        for (j in 0 until varArr.length()) {
                            val vObj = varArr.getJSONObject(j)
                            variations.add(
                                ProductVariationEntity(
                                    productId = prodId,
                                    name = vObj.getString("name"),
                                    price = vObj.getString("price").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                                    sortOrder = vObj.optInt("sortOrder", j)
                                )
                            )
                        }
                        if (variations.isNotEmpty()) {
                            db.productDao().insertVariations(variations)
                        }
                        prodCount++
                    }
                }

                if (hasBills) {
                    db.billDao().deleteAllBills()
                    val billArr = root.optJSONArray("bills") ?: JSONArray()
                    for (i in 0 until billArr.length()) {
                        val bObj = billArr.getJSONObject(i)
                        val totalAmt = bObj.getString("totalAmount").toBigDecimalOrNull() ?: BigDecimal.ZERO
                        val subtotalAmt = if (bObj.has("subtotalAmount")) {
                            bObj.optString("subtotalAmount").toBigDecimalOrNull() ?: totalAmt
                        } else {
                            totalAmt
                        }
                        val newBillId = db.billDao().insertBill(
                            BillEntity(
                                billNumber = bObj.getInt("billNumber"),
                                createdAtMillis = bObj.getLong("createdAtMillis"),
                                dateKey = bObj.getString("dateKey"),
                                totalAmount = totalAmt,
                                itemCount = bObj.optInt("itemCount", 0),
                                shopNameSnapshot = bObj.optString("shopNameSnapshot", "My Food Cart"),
                                printStatus = bObj.optString("printStatus", BillEntity.PRINT_STATUS_PRINTED),
                                printError = null,
                                printCount = bObj.optInt("printCount", 0),
                                subtotalAmount = subtotalAmt,
                                discountType = bObj.optString("discountType", DiscountTypes.NONE),
                                discountValue = bObj.optString("discountValue", "0").toBigDecimalOrNull() ?: MoneyMath.ZERO,
                                discountAmount = bObj.optString("discountAmount", "0").toBigDecimalOrNull() ?: MoneyMath.ZERO
                            )
                        )
                        val itemArr = bObj.optJSONArray("items") ?: JSONArray()
                        val items = mutableListOf<BillItemEntity>()
                        for (j in 0 until itemArr.length()) {
                            val iObj = itemArr.getJSONObject(j)
                            items.add(
                                BillItemEntity(
                                    billId = newBillId,
                                    productId = null,
                                    productNameSnapshot = iObj.getString("productNameSnapshot"),
                                    variationNameSnapshot = if (iObj.isNull("variationNameSnapshot")) null else iObj.optString("variationNameSnapshot"),
                                    unitPriceSnapshot = iObj.getString("unitPriceSnapshot").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                                    quantity = iObj.getString("quantity").toBigDecimalOrNull() ?: BigDecimal.ONE,
                                    lineTotal = iObj.getString("lineTotal").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                                    isCustomItem = iObj.optBoolean("isCustomItem", false),
                                    discountType = iObj.optString("discountType", DiscountTypes.NONE),
                                    discountValue = iObj.optString("discountValue", "0").toBigDecimalOrNull() ?: MoneyMath.ZERO,
                                    discountAmount = iObj.optString("discountAmount", "0").toBigDecimalOrNull() ?: MoneyMath.ZERO
                                )
                            )
                        }
                        if (items.isNotEmpty()) {
                            db.billDao().insertBillItems(items)
                        }
                        billCount++
                    }
                }
            }

            if (root.has("settings")) {
                val sObj = root.getJSONObject("settings")
                prefs.restoreSettings(
                    AppSettings(
                        shopName = sObj.optString("shopName", "My Food Cart"),
                        currencySymbol = sObj.optString("currencySymbol", "₹"),
                        paperWidthMm = sObj.optInt("paperWidthMm", 58),
                        autoPrintOnComplete = sObj.optBoolean("autoPrintOnComplete", true),
                        centerShopName = sObj.optBoolean("centerShopName", true),
                        boldTotal = sObj.optBoolean("boldTotal", true),
                        feedLinesAfterPrint = sObj.optInt("feedLinesAfterPrint", 3),
                        extraTopBlankLines = sObj.optInt("extraTopBlankLines", 0),
                        themeMode = runCatching {
                            ThemeMode.valueOf(sObj.optString("themeMode", ThemeMode.SYSTEM.name))
                        }.getOrDefault(ThemeMode.SYSTEM)
                    )
                )
            }

            RestoreSummary(catCount, prodCount, billCount)
        }
    }
}
