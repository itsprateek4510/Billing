package com.example.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object MoneyMath {
    val ZERO: BigDecimal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)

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
