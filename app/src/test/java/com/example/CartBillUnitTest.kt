package com.example

import com.example.data.local.AppSettings
import com.example.data.local.BillEntity
import com.example.data.local.BillItemEntity
import com.example.data.local.BillWithItems
import com.example.printer.EscPosFormatter
import com.example.util.DiscountTypes
import com.example.util.MoneyMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class CartBillUnitTest {

    @Test
    fun moneyMath_handlesDecimalQuantitiesAccurately() {
        val qty = MoneyMath.parsePositiveDecimal("1.5")!!
        val price = MoneyMath.parseMoney("80.50")!!
        val line = MoneyMath.lineTotal(qty, price)
        assertEquals(BigDecimal("120.75"), line)
        assertEquals("1.5", MoneyMath.formatQuantity(qty))
        assertEquals("₹120.75", MoneyMath.formatAmount(line, "₹"))
    }

    @Test
    fun moneyMath_rejectsInvalidInputs() {
        assertNull(MoneyMath.parseMoney(""))
        assertNull(MoneyMath.parseMoney("0"))
        assertNull(MoneyMath.parseMoney("-25"))
        assertNull(MoneyMath.parseMoney("abc"))
        assertNull(MoneyMath.parsePositiveDecimal("0"))
        assertNull(MoneyMath.parsePositiveDecimal("-1.5"))
    }

    @Test
    fun moneyMath_sumAndAverageAreExact() {
        val total = MoneyMath.sum(listOf(BigDecimal("120"), BigDecimal("80.50"), BigDecimal("49.50")))
        assertEquals(BigDecimal("250.00"), total)
        assertEquals("₹250", MoneyMath.formatAmount(total, "₹"))
        assertEquals(BigDecimal("125.00"), MoneyMath.average(total, 2))
        assertEquals(BigDecimal("0.00"), MoneyMath.average(total, 0))
    }

    @Test
    fun moneyMath_percentAndFixedDiscounts_areExactAndClamped() {
        // 10% off ₹120 = ₹12 off -> ₹108
        assertEquals(BigDecimal("12.00"), MoneyMath.calculateDiscountAmount(BigDecimal("120"), DiscountTypes.PERCENT, BigDecimal("10")))
        assertEquals(BigDecimal("108.00"), MoneyMath.applyDiscount(BigDecimal("120"), DiscountTypes.PERCENT, BigDecimal("10")))

        // 12.5% off ₹80 = ₹10 off -> ₹70
        assertEquals(BigDecimal("10.00"), MoneyMath.calculateDiscountAmount(BigDecimal("80"), DiscountTypes.PERCENT, BigDecimal("12.5")))
        assertEquals(BigDecimal("70.00"), MoneyMath.applyDiscount(BigDecimal("80"), DiscountTypes.PERCENT, BigDecimal("12.5")))

        // ₹25 off ₹80 = ₹55
        assertEquals(BigDecimal("25.00"), MoneyMath.calculateDiscountAmount(BigDecimal("80"), DiscountTypes.AMOUNT, BigDecimal("25")))
        assertEquals(BigDecimal("55.00"), MoneyMath.applyDiscount(BigDecimal("80"), DiscountTypes.AMOUNT, BigDecimal("25")))

        // Clamped so total never goes below zero
        assertEquals(BigDecimal("50.00"), MoneyMath.calculateDiscountAmount(BigDecimal("50"), DiscountTypes.AMOUNT, BigDecimal("99")))
        assertEquals(BigDecimal("0.00"), MoneyMath.applyDiscount(BigDecimal("50"), DiscountTypes.AMOUNT, BigDecimal("99")))
        assertEquals(BigDecimal("0.00"), MoneyMath.applyDiscount(BigDecimal("50"), DiscountTypes.PERCENT, BigDecimal("150")))
    }

    @Test
    fun receiptFormatter_58mmAnd80mm_containOnlyRequiredFields() {
        val bill = BillWithItems(
            bill = BillEntity(
                billNumber = 42,
                createdAtMillis = 1765803600000L,
                dateKey = "2026-12-15",
                totalAmount = BigDecimal("200.00"),
                itemCount = 2,
                shopNameSnapshot = "MY FOOD CART"
            ),
            items = listOf(
                BillItemEntity(
                    billId = 1,
                    productNameSnapshot = "Mini Pancakes",
                    unitPriceSnapshot = BigDecimal("60.00"),
                    quantity = BigDecimal("2"),
                    lineTotal = BigDecimal("120.00")
                ),
                BillItemEntity(
                    billId = 1,
                    productNameSnapshot = "French Fries",
                    variationNameSnapshot = "Peri Peri",
                    unitPriceSnapshot = BigDecimal("80.00"),
                    quantity = BigDecimal("1"),
                    lineTotal = BigDecimal("80.00")
                )
            )
        )

        val settings58 = AppSettings(shopName = "MY FOOD CART", paperWidthMm = 58, currencySymbol = "₹")
        val preview58 = EscPosFormatter.buildReceiptPreviewText(bill, settings58, useDisplayCurrency = false)
        assertTrue(preview58.contains("MY FOOD CART"))
        assertTrue(preview58.contains("Date:"))
        assertTrue(preview58.contains("Time:"))
        assertTrue(preview58.contains("PRODUCT"))
        assertTrue(preview58.contains("Mini Pancakes"))
        assertTrue(preview58.contains("Peri Peri"))
        assertTrue(preview58.contains("TOTAL:"))
        assertTrue(preview58.contains("Rs.200"))
        // No discount lines when no discounts applied
        assertFalse(preview58.contains("DISCOUNT", ignoreCase = true))
        assertFalse(preview58.contains("SUBTOTAL", ignoreCase = true))
        // Strictly no GST / customer / invoice clutter
        assertFalse(preview58.contains("GST", ignoreCase = true))
        assertFalse(preview58.contains("HSN", ignoreCase = true))
        assertFalse(preview58.contains("Customer", ignoreCase = true))

        val bytes58 = EscPosFormatter.buildReceiptBytes(bill, settings58)
        assertTrue(bytes58.isNotEmpty())
        assertEquals(0x1B.toByte(), bytes58[0]) // ESC
        assertEquals(0x40.toByte(), bytes58[1]) // @ init

        val settings80 = settings58.copy(paperWidthMm = 80)
        val preview80 = EscPosFormatter.buildReceiptPreviewText(bill, settings80, useDisplayCurrency = false)
        assertTrue(preview80.contains("-".repeat(48)))
        val bytes80 = EscPosFormatter.buildReceiptBytes(bill, settings80)
        assertTrue(bytes80.size > bytes58.size)
    }

    @Test
    fun receiptFormatter_printsItemAndBillDiscountsCleanly() {
        val bill = BillWithItems(
            bill = BillEntity(
                billNumber = 43,
                createdAtMillis = 1765803600000L,
                dateKey = "2026-12-15",
                subtotalAmount = BigDecimal("173.00"),
                discountType = DiscountTypes.AMOUNT,
                discountValue = BigDecimal("23.00"),
                discountAmount = BigDecimal("23.00"),
                totalAmount = BigDecimal("150.00"),
                itemCount = 2,
                shopNameSnapshot = "MY FOOD CART"
            ),
            items = listOf(
                BillItemEntity(
                    billId = 2,
                    productNameSnapshot = "Mini Pancakes",
                    unitPriceSnapshot = BigDecimal("60.00"),
                    quantity = BigDecimal("2"),
                    lineTotal = BigDecimal("108.00"),
                    discountType = DiscountTypes.PERCENT,
                    discountValue = BigDecimal("10"),
                    discountAmount = BigDecimal("12.00")
                ),
                BillItemEntity(
                    billId = 2,
                    productNameSnapshot = "French Fries",
                    unitPriceSnapshot = BigDecimal("80.00"),
                    quantity = BigDecimal("1"),
                    lineTotal = BigDecimal("65.00"),
                    discountType = DiscountTypes.AMOUNT,
                    discountValue = BigDecimal("15.00"),
                    discountAmount = BigDecimal("15.00")
                )
            )
        )

        val settings = AppSettings(shopName = "MY FOOD CART", paperWidthMm = 58, currencySymbol = "₹")
        val preview = EscPosFormatter.buildReceiptPreviewText(bill, settings, useDisplayCurrency = false)
        assertTrue(preview.contains("Disc (10%)"))
        assertTrue(preview.contains("-Rs.12"))
        assertTrue(preview.contains("-Rs.15"))
        assertTrue(preview.contains("SUBTOTAL:"))
        assertTrue(preview.contains("Rs.173"))
        assertTrue(preview.contains("DISCOUNT:"))
        assertTrue(preview.contains("-Rs.23"))
        assertTrue(preview.contains("TOTAL:"))
        assertTrue(preview.contains("Rs.150"))
    }
}
