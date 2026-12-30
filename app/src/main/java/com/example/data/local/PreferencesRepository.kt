package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.util.DiscountTypes
import com.example.util.MoneyMath
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.math.BigDecimal

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "cartbill_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class BillDiscountState(
    val type: String = DiscountTypes.NONE,
    val value: BigDecimal = MoneyMath.ZERO
) {
    val isActive: Boolean
        get() = MoneyMath.hasDiscount(type, value)
}

data class AppSettings(
    val shopName: String = "My Food Cart",
    val currencySymbol: String = "₹",
    val savedPrinterAddress: String? = null,
    val savedPrinterName: String? = null,
    val savedPrinterTransport: String = "CLASSIC", // CLASSIC or BLE
    val paperWidthMm: Int = 58, // 58 or 80
    val autoPrintOnComplete: Boolean = true,
    val centerShopName: Boolean = true,
    val boldTotal: Boolean = true,
    val feedLinesAfterPrint: Int = 3,
    val extraTopBlankLines: Int = 0,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val SHOP_NAME = stringPreferencesKey("shop_name")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val SAVED_PRINTER_ADDRESS = stringPreferencesKey("saved_printer_address")
        val SAVED_PRINTER_NAME = stringPreferencesKey("saved_printer_name")
        val SAVED_PRINTER_TRANSPORT = stringPreferencesKey("saved_printer_transport")
        val PAPER_WIDTH_MM = intPreferencesKey("paper_width_mm")
        val AUTO_PRINT_ON_COMPLETE = booleanPreferencesKey("auto_print_on_complete")
        val CENTER_SHOP_NAME = booleanPreferencesKey("center_shop_name")
        val BOLD_TOTAL = booleanPreferencesKey("bold_total")
        val FEED_LINES_AFTER_PRINT = intPreferencesKey("feed_lines_after_print")
        val EXTRA_TOP_BLANK_LINES = intPreferencesKey("extra_top_blank_lines")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DRAFT_BILL_DISCOUNT_TYPE = stringPreferencesKey("draft_bill_discount_type")
        val DRAFT_BILL_DISCOUNT_VALUE = stringPreferencesKey("draft_bill_discount_value")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            shopName = prefs[Keys.SHOP_NAME] ?: "My Food Cart",
            currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: "₹",
            savedPrinterAddress = prefs[Keys.SAVED_PRINTER_ADDRESS],
            savedPrinterName = prefs[Keys.SAVED_PRINTER_NAME],
            savedPrinterTransport = prefs[Keys.SAVED_PRINTER_TRANSPORT] ?: "CLASSIC",
            paperWidthMm = prefs[Keys.PAPER_WIDTH_MM] ?: 58,
            autoPrintOnComplete = prefs[Keys.AUTO_PRINT_ON_COMPLETE] ?: true,
            centerShopName = prefs[Keys.CENTER_SHOP_NAME] ?: true,
            boldTotal = prefs[Keys.BOLD_TOTAL] ?: true,
            feedLinesAfterPrint = (prefs[Keys.FEED_LINES_AFTER_PRINT] ?: 3).coerceIn(1, 6),
            extraTopBlankLines = (prefs[Keys.EXTRA_TOP_BLANK_LINES] ?: 0).coerceIn(0, 3),
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM)
        )
    }

    val draftBillDiscountFlow: Flow<BillDiscountState> = context.dataStore.data.map { prefs ->
        val type = prefs[Keys.DRAFT_BILL_DISCOUNT_TYPE] ?: DiscountTypes.NONE
        val value = prefs[Keys.DRAFT_BILL_DISCOUNT_VALUE]?.toBigDecimalOrNull() ?: MoneyMath.ZERO
        BillDiscountState(type = type, value = value)
    }

    suspend fun getSettings(): AppSettings = settingsFlow.first()

    suspend fun getDraftBillDiscount(): BillDiscountState = draftBillDiscountFlow.first()

    suspend fun setDraftBillDiscount(type: String, value: BigDecimal) {
        context.dataStore.edit {
            it[Keys.DRAFT_BILL_DISCOUNT_TYPE] = type
            it[Keys.DRAFT_BILL_DISCOUNT_VALUE] = value.stripTrailingZeros().toPlainString()
        }
    }

    suspend fun clearDraftBillDiscount() {
        context.dataStore.edit {
            it[Keys.DRAFT_BILL_DISCOUNT_TYPE] = DiscountTypes.NONE
            it[Keys.DRAFT_BILL_DISCOUNT_VALUE] = "0"
        }
    }

    suspend fun updateShopName(name: String) {
        val cleaned = name.trim().ifEmpty { "My Food Cart" }
        context.dataStore.edit { it[Keys.SHOP_NAME] = cleaned }
    }

    suspend fun updateCurrencySymbol(symbol: String) {
        context.dataStore.edit { it[Keys.CURRENCY_SYMBOL] = symbol }
    }

    suspend fun savePrinter(address: String, name: String, transport: String) {
        context.dataStore.edit {
            it[Keys.SAVED_PRINTER_ADDRESS] = address
            it[Keys.SAVED_PRINTER_NAME] = name
            it[Keys.SAVED_PRINTER_TRANSPORT] = transport
        }
    }

    suspend fun clearSavedPrinter() {
        context.dataStore.edit {
            it.remove(Keys.SAVED_PRINTER_ADDRESS)
            it.remove(Keys.SAVED_PRINTER_NAME)
        }
    }

    suspend fun updatePaperWidth(widthMm: Int) {
        context.dataStore.edit { it[Keys.PAPER_WIDTH_MM] = if (widthMm == 80) 80 else 58 }
    }

    suspend fun updateAutoPrint(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_PRINT_ON_COMPLETE] = enabled }
    }

    suspend fun updateCenterShopName(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CENTER_SHOP_NAME] = enabled }
    }

    suspend fun updateBoldTotal(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BOLD_TOTAL] = enabled }
    }

    suspend fun updateFeedLines(lines: Int) {
        context.dataStore.edit { it[Keys.FEED_LINES_AFTER_PRINT] = lines.coerceIn(1, 6) }
    }

    suspend fun updateTopBlankLines(lines: Int) {
        context.dataStore.edit { it[Keys.EXTRA_TOP_BLANK_LINES] = lines.coerceIn(0, 3) }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun restoreSettings(settings: AppSettings) {
        context.dataStore.edit {
            it[Keys.SHOP_NAME] = settings.shopName
            it[Keys.CURRENCY_SYMBOL] = settings.currencySymbol
            it[Keys.PAPER_WIDTH_MM] = if (settings.paperWidthMm == 80) 80 else 58
            it[Keys.AUTO_PRINT_ON_COMPLETE] = settings.autoPrintOnComplete
            it[Keys.CENTER_SHOP_NAME] = settings.centerShopName
            it[Keys.BOLD_TOTAL] = settings.boldTotal
            it[Keys.FEED_LINES_AFTER_PRINT] = settings.feedLinesAfterPrint.coerceIn(1, 6)
            it[Keys.EXTRA_TOP_BLANK_LINES] = settings.extraTopBlankLines.coerceIn(0, 3)
            it[Keys.THEME_MODE] = settings.themeMode.name
        }
    }
}
