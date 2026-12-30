package com.example.printer

import com.example.data.local.AppSettings
import com.example.data.local.BillWithItems
import com.example.util.DiscountTypes
import com.example.util.MoneyMath
import java.io.ByteArrayOutputStream
import java.math.BigDecimal

/**
 * Formats minimal, ultra-clean ESC/POS receipts for 58mm (32 chars) and 80mm (48 chars) thermal printers.
 * Includes discount lines ONLY when discounts are actually applied.
 */
object EscPosFormatter {
    private val CMD_INIT = byteArrayOf(0x1B, 0x40)
    private val CMD_ALIGN_LEFT = byteArrayOf(0x1B, 0x61, 0x00)
    private val CMD_ALIGN_CENTER = byteArrayOf(0x1B, 0x61, 0x01)
    private val CMD_BOLD_ON = byteArrayOf(0x1B, 0x45, 0x01)
    private val CMD_BOLD_OFF = byteArrayOf(0x1B, 0x45, 0x00)
    private val CMD_CUT_PARTIAL = byteArrayOf(0x1D, 0x56, 0x42, 0x00)

    fun columnsForWidth(paperWidthMm: Int): Int = if (paperWidthMm >= 80) 48 else 32

    private fun asciiSafeCurrency(symbol: String): String = when (symbol) {
        "₹" -> "Rs."
        "£" -> "GBP "
        "€" -> "EUR "
        else -> symbol
    }

    private fun sanitizeAscii(text: String): String {
        return text
            .replace("₹", "Rs.")
            .replace("–", "-")
            .replace("—", "-")
            .replace("’", "'")
            .replace("“", "\"")
            .replace("”", "\"")
            .map { if (it.code in 32..126) it else ' ' }
            .joinToString("")
            .trim()
    }

    private fun formatKeyValueRow(label: String, value: String, width: Int): String {
        val spaces = (width - label.length - value.length).coerceAtLeast(1)
        return label + " ".repeat(spaces) + value
    }

    private fun formatLineItemColumns(
        name: String,
        qty: String,
        price: String,
        width: Int
    ): List<String> {
        val qtyColWidth = if (width >= 48) 8 else 6
        val priceColWidth = if (width >= 48) 11 else 9
        val nameColWidth = width - qtyColWidth - priceColWidth

        val wrappedName = wrapText(name, nameColWidth)
        val lines = mutableListOf<String>()
        wrappedName.forEachIndexed { index, part ->
            val namePart = part.padEnd(nameColWidth, ' ')
            if (index == 0) {
                val qtyPart = qty.take(qtyColWidth).padStart(qtyColWidth, ' ')
                val pricePart = price.take(priceColWidth).padStart(priceColWidth, ' ')
                lines.add(namePart + qtyPart + pricePart)
            } else {
                lines.add(namePart)
            }
        }
        return lines
    }

    private fun wrapText(text: String, maxWidth: Int): List<String> {
        if (text.length <= maxWidth) return listOf(text)
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = ""
        for (word in words) {
            if (word.length > maxWidth) {
                if (current.isNotEmpty()) {
                    lines.add(current)
                    current = ""
                }
                word.chunked(maxWidth).forEach { chunk -> lines.add(chunk) }
            } else if (current.isEmpty()) {
                current = word
            } else if (current.length + 1 + word.length <= maxWidth) {
                current = "$current $word"
            } else {
                lines.add(current)
                current = word
            }
        }
        if (current.isNotEmpty()) lines.add(current)
        return lines.ifEmpty { listOf("") }
    }

    /** Generates human-readable receipt text matching the exact thermal printer column layout. */
    fun buildReceiptPreviewText(
        billWithItems: BillWithItems,
        settings: AppSettings,
        useDisplayCurrency: Boolean = true
    ): String {
        val width = columnsForWidth(settings.paperWidthMm)
        val divider = "-".repeat(width)
        val sb = StringBuilder()

        val shopName = billWithItems.bill.shopNameSnapshot.ifBlank { settings.shopName }
        val currency = if (useDisplayCurrency) settings.currencySymbol else asciiSafeCurrency(settings.currencySymbol)

        repeat(settings.extraTopBlankLines) { sb.append('\n') }
        sb.appendLine(divider)
        val header = if (settings.centerShopName) {
            shopName.take(width).let { s ->
                val pad = ((width - s.length) / 2).coerceAtLeast(0)
                " ".repeat(pad) + s
            }
        } else {
            shopName.take(width)
        }
        sb.appendLine(header)
        sb.appendLine(divider)

        sb.appendLine("Date: ${MoneyMath.formatReceiptDate(billWithItems.bill.createdAtMillis)}")
        sb.appendLine("Time: ${MoneyMath.formatReceiptTime(billWithItems.bill.createdAtMillis)}")
        sb.appendLine(divider)

        formatLineItemColumns("PRODUCT", "QTY", "PRICE", width).forEach { sb.appendLine(it) }
        sb.appendLine()

        billWithItems.items.forEach { item ->
            val displayName = if (item.variationNameSnapshot.isNullOrBlank()) {
                item.productNameSnapshot
            } else {
                "${item.productNameSnapshot} (${item.variationNameSnapshot})"
            }
            val qtyStr = MoneyMath.formatQuantity(item.quantity)
            val hasItemDisc = item.discountAmount > BigDecimal.ZERO &&
                MoneyMath.hasDiscount(item.discountType, item.discountValue)
            val grossLine = MoneyMath.lineTotal(item.quantity, item.unitPriceSnapshot)
            val shownPrice = if (hasItemDisc) grossLine else item.lineTotal
            val priceStr = MoneyMath.formatAmount(shownPrice, currency)
            formatLineItemColumns(displayName, qtyStr, priceStr, width).forEach { sb.appendLine(it) }
            if (hasItemDisc) {
                val discLabel = if (item.discountType == DiscountTypes.PERCENT) {
                    "  Disc (${MoneyMath.formatQuantity(item.discountValue)}%)"
                } else {
                    "  Disc"
                }
                val discVal = "-${MoneyMath.formatAmount(item.discountAmount, currency)}"
                sb.appendLine(formatKeyValueRow(discLabel, discVal, width))
            }
        }

        sb.appendLine(divider)
        val bill = billWithItems.bill
        val hasBillDisc = bill.discountAmount > BigDecimal.ZERO &&
            MoneyMath.hasDiscount(bill.discountType, bill.discountValue)
        if (hasBillDisc) {
            sb.appendLine(formatKeyValueRow("SUBTOTAL:", MoneyMath.formatAmount(bill.subtotalAmount, currency), width))
            val discLabel = if (bill.discountType == DiscountTypes.PERCENT) {
                "DISCOUNT (${MoneyMath.formatQuantity(bill.discountValue)}%):"
            } else {
                "DISCOUNT:"
            }
            sb.appendLine(formatKeyValueRow(discLabel, "-${MoneyMath.formatAmount(bill.discountAmount, currency)}", width))
            sb.appendLine(divider)
        }
        val totalVal = MoneyMath.formatAmount(bill.totalAmount, currency)
        sb.appendLine(formatKeyValueRow("TOTAL:", totalVal, width))

        return sb.toString().trimEnd()
    }

    /** Generates raw ESC/POS bytes for 58mm or 80mm thermal printers. */
    fun buildReceiptBytes(billWithItems: BillWithItems, settings: AppSettings): ByteArray {
        val width = columnsForWidth(settings.paperWidthMm)
        val divider = "-".repeat(width)
        val out = ByteArrayOutputStream()
        val safeCurrency = asciiSafeCurrency(settings.currencySymbol)

        fun writeText(line: String) {
            out.write((sanitizeAscii(line) + "\n").toByteArray(Charsets.US_ASCII))
        }

        fun writeRawLine(line: String) {
            out.write((line + "\n").toByteArray(Charsets.US_ASCII))
        }

        out.write(CMD_INIT)
        repeat(settings.extraTopBlankLines) { out.write('\n'.code) }

        out.write(CMD_ALIGN_LEFT)
        writeRawLine(divider)

        out.write(if (settings.centerShopName) CMD_ALIGN_CENTER else CMD_ALIGN_LEFT)
        out.write(CMD_BOLD_ON)
        writeText(billWithItems.bill.shopNameSnapshot.ifBlank { settings.shopName })
        out.write(CMD_BOLD_OFF)

        out.write(CMD_ALIGN_LEFT)
        writeRawLine(divider)
        writeText("Date: ${MoneyMath.formatReceiptDate(billWithItems.bill.createdAtMillis)}")
        writeText("Time: ${MoneyMath.formatReceiptTime(billWithItems.bill.createdAtMillis)}")
        writeRawLine(divider)

        out.write(CMD_BOLD_ON)
        formatLineItemColumns("PRODUCT", "QTY", "PRICE", width).forEach { writeRawLine(it) }
        out.write(CMD_BOLD_OFF)
        out.write('\n'.code)

        billWithItems.items.forEach { item ->
            val rawName = if (item.variationNameSnapshot.isNullOrBlank()) {
                item.productNameSnapshot
            } else {
                "${item.productNameSnapshot} (${item.variationNameSnapshot})"
            }
            val safeName = sanitizeAscii(rawName)
            val qtyStr = MoneyMath.formatQuantity(item.quantity)
            val hasItemDisc = item.discountAmount > BigDecimal.ZERO &&
                MoneyMath.hasDiscount(item.discountType, item.discountValue)
            val grossLine = MoneyMath.lineTotal(item.quantity, item.unitPriceSnapshot)
            val shownPrice = if (hasItemDisc) grossLine else item.lineTotal
            val priceStr = MoneyMath.formatAmount(shownPrice, safeCurrency)
            formatLineItemColumns(safeName, qtyStr, priceStr, width).forEach { writeRawLine(it) }
            if (hasItemDisc) {
                val discLabel = if (item.discountType == DiscountTypes.PERCENT) {
                    "  Disc (${MoneyMath.formatQuantity(item.discountValue)}%)"
                } else {
                    "  Disc"
                }
                val discVal = "-${MoneyMath.formatAmount(item.discountAmount, safeCurrency)}"
                writeRawLine(formatKeyValueRow(discLabel, sanitizeAscii(discVal), width))
            }
        }

        writeRawLine(divider)
        val bill = billWithItems.bill
        val hasBillDisc = bill.discountAmount > BigDecimal.ZERO &&
            MoneyMath.hasDiscount(bill.discountType, bill.discountValue)
        if (hasBillDisc) {
            val subVal = sanitizeAscii(MoneyMath.formatAmount(bill.subtotalAmount, safeCurrency))
            writeRawLine(formatKeyValueRow("SUBTOTAL:", subVal, width))
            val discLabel = if (bill.discountType == DiscountTypes.PERCENT) {
                "DISCOUNT (${MoneyMath.formatQuantity(bill.discountValue)}%):"
            } else {
                "DISCOUNT:"
            }
            val discVal = sanitizeAscii("-${MoneyMath.formatAmount(bill.discountAmount, safeCurrency)}")
            writeRawLine(formatKeyValueRow(discLabel, discVal, width))
            writeRawLine(divider)
        }
        if (settings.boldTotal) out.write(CMD_BOLD_ON)
        val totalVal = sanitizeAscii(MoneyMath.formatAmount(bill.totalAmount, safeCurrency))
        writeRawLine(formatKeyValueRow("TOTAL:", totalVal, width))
        if (settings.boldTotal) out.write(CMD_BOLD_OFF)

        repeat(settings.feedLinesAfterPrint) { out.write('\n'.code) }
        if (settings.paperWidthMm >= 80) {
            out.write(CMD_CUT_PARTIAL)
        }
        return out.toByteArray()
    }

    /** Generates a clean ESC/POS test print ticket verifying width, alignment, and connection. */
    fun buildTestPrintBytes(settings: AppSettings): ByteArray {
        val width = columnsForWidth(settings.paperWidthMm)
        val divider = "-".repeat(width)
        val out = ByteArrayOutputStream()
        val now = System.currentTimeMillis()
        val safeCurrency = asciiSafeCurrency(settings.currencySymbol)

        out.write(CMD_INIT)
        repeat(settings.extraTopBlankLines) { out.write('\n'.code) }
        out.write(if (settings.centerShopName) CMD_ALIGN_CENTER else CMD_ALIGN_LEFT)
        out.write(CMD_BOLD_ON)
        out.write((sanitizeAscii(settings.shopName) + "\n").toByteArray(Charsets.US_ASCII))
        out.write(CMD_BOLD_OFF)
        out.write("TEST PRINT OK\n".toByteArray(Charsets.US_ASCII))

        out.write(CMD_ALIGN_LEFT)
        out.write("$divider\n".toByteArray(Charsets.US_ASCII))
        out.write("Date: ${MoneyMath.formatReceiptDate(now)}\n".toByteArray(Charsets.US_ASCII))
        out.write("Time: ${MoneyMath.formatReceiptTime(now)}\n".toByteArray(Charsets.US_ASCII))
        out.write("Paper: ${settings.paperWidthMm}mm ($width chars)\n".toByteArray(Charsets.US_ASCII))
        out.write("$divider\n".toByteArray(Charsets.US_ASCII))

        formatLineItemColumns("PRODUCT", "QTY", "PRICE", width).forEach {
            out.write("$it\n".toByteArray(Charsets.US_ASCII))
        }
        formatLineItemColumns("Sample Item", "1", MoneyMath.formatAmount(BigDecimal("100"), safeCurrency), width).forEach {
            out.write("$it\n".toByteArray(Charsets.US_ASCII))
        }
        out.write("$divider\n".toByteArray(Charsets.US_ASCII))
        repeat(settings.feedLinesAfterPrint) { out.write('\n'.code) }
        if (settings.paperWidthMm >= 80) out.write(CMD_CUT_PARTIAL)
        return out.toByteArray()
    }
}
