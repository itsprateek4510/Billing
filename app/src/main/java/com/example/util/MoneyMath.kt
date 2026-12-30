package com.example.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DiscountTypes {
    const val NONE = "NONE"
    const val PERCENT = "PERCENT"
    const val AMOUNT = "AMOUNT"
}

object MoneyMath {
    val ZERO: BigDecimal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
    private val HUNDRED: BigDecimal = BigDecimal("100")

    fun parsePositiveDecimal(raw: String): BigDecimal? {
        val cleaned = raw.trim().replace(",", ".")
        if (cleaned.isEmpty()) return null
        val value = cleaned.toBigDecimalOrNull() ?: return null
        if (value <= BigDecimal.ZERO) return null
        return value.stripTrailingZeros()
    }

    fun parseMoney(raw: String): BigDecimal? {
        val cleaned = raw.trim().replace(",", ".")
        if (cleaned.isEmpty()) return null
        val value = cleaned.toBigDecimalOrNull() ?: return null
        if (value <= BigDecimal.ZERO) return null
        return value.setScale(2, RoundingMode.HALF_UP)
    }

    fun lineTotal(quantity: BigDecimal, unitPrice: BigDecimal): BigDecimal {
        return quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP)
    }

    /**
     * Computes exact discount money amount for either a line item or the total bill.
     * Always clamped to [0, baseAmount] so totals can never become negative.
     */
    fun calculateDiscountAmount(
        baseAmount: BigDecimal,
        discountType: String,
        discountValue: BigDecimal
    ): BigDecimal {
        if (baseAmount <= BigDecimal.ZERO || discountValue <= BigDecimal.ZERO) return ZERO
        val computed = when (discountType) {
            DiscountTypes.PERCENT -> {
                val pct = discountValue.min(HUNDRED)
                baseAmount.multiply(pct).divide(HUNDRED, 2, RoundingMode.HALF_UP)
            }
            DiscountTypes.AMOUNT -> discountValue.setScale(2, RoundingMode.HALF_UP)
            else -> return ZERO
        }
        return computed.coerceIn(ZERO, baseAmount.setScale(2, RoundingMode.HALF_UP))
    }

    fun applyDiscount(
        baseAmount: BigDecimal,
        discountType: String,
        discountValue: BigDecimal
    ): BigDecimal {
        val safeBase = baseAmount.setScale(2, RoundingMode.HALF_UP)
        val disc = calculateDiscountAmount(safeBase, discountType, discountValue)
        return safeBase.subtract(disc).max(ZERO).setScale(2, RoundingMode.HALF_UP)
    }

    fun formatDiscountLabel(
        discountType: String,
        discountValue: BigDecimal,
        currencySymbol: String = ""
    ): String {
        return when (discountType) {
            DiscountTypes.PERCENT -> "${formatQuantity(discountValue)}%"
            DiscountTypes.AMOUNT -> formatAmount(discountValue, currencySymbol)
            else -> ""
        }
    }

    fun hasDiscount(discountType: String, discountValue: BigDecimal): Boolean {
        return (discountType == DiscountTypes.PERCENT || discountType == DiscountTypes.AMOUNT) &&
            discountValue > BigDecimal.ZERO
    }

    fun sum(values: Iterable<BigDecimal>): BigDecimal {
        var acc = BigDecimal.ZERO
        for (v in values) {
            acc = acc.add(v)
        }
        return acc.setScale(2, RoundingMode.HALF_UP)
    }

    fun average(total: BigDecimal, count: Int): BigDecimal {
        if (count <= 0) return ZERO
        return total.divide(BigDecimal.valueOf(count.toLong()), 2, RoundingMode.HALF_UP)
    }

    /** Formats money cleanly: drops ".00" when whole (e.g. 120), keeps decimals otherwise (e.g. 120.50). */
    fun formatAmount(amount: BigDecimal, currencySymbol: String = ""): String {
        val scaled = amount.setScale(2, RoundingMode.HALF_UP)
        val numberStr = if (scaled.stripTrailingZeros().scale() <= 0) {
            scaled.toBigInteger().toString()
        } else {
            scaled.toPlainString()
        }
        return if (currencySymbol.isBlank()) numberStr else "$currencySymbol$numberStr"
    }

    /** Formats quantity cleanly: "2" for 2.00, "1.5" for 1.50, "0.25" for 0.25. */
    fun formatQuantity(qty: BigDecimal): String {
        val stripped = qty.stripTrailingZeros()
        return if (stripped.scale() <= 0) stripped.toBigInteger().toString() else stripped.toPlainString()
    }

    fun formatReceiptDate(epochMillis: Long): String {
        return SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date(epochMillis))
    }

    fun formatReceiptTime(epochMillis: Long): String {
        return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(epochMillis)).uppercase(Locale.getDefault())
    }

    fun toDateKey(epochMillis: Long): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMillis))
    }

    fun formatDisplayDateKey(dateKey: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(dateKey) ?: return dateKey
            val todayKey = toDateKey(System.currentTimeMillis())
            if (dateKey == todayKey) {
                "Today (${SimpleDateFormat("dd MMM", Locale.getDefault()).format(date)})"
            } else {
                SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()).format(date)
            }
        } catch (_: Exception) {
            dateKey
        }
    }
}
