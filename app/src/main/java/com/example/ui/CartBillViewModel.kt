package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.backup.BackupManager
import com.example.data.backup.BackupScope
import com.example.data.local.AppSettings
import com.example.data.local.BillDiscountState
import com.example.data.local.BillEntity
import com.example.data.local.BillWithItems
import com.example.data.local.CategoryEntity
import com.example.data.local.DraftCartItemEntity
import com.example.data.local.ProductEntity
import com.example.data.local.ProductWithVariations
import com.example.data.local.ThemeMode
import com.example.data.repository.CartBillRepository
import com.example.data.repository.DailySalesSummary
import com.example.printer.BluetoothPrinterManager
import com.example.printer.ConnectionStatus
import com.example.printer.DiscoveredPrinter
import com.example.printer.EscPosFormatter
import com.example.printer.PrinterState
import com.example.printer.PrinterTransport
import com.example.util.DiscountTypes
import com.example.util.MoneyMath
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal

enum class AppScreen {
    DASHBOARD,
    QUICK_BILL,
    MANAGE_MENU,
    BILL_HISTORY,
    PRINTER_SETTINGS,
    DAILY_SALES,
    SETTINGS_BACKUP
}

data class CheckoutResultState(
    val billWithItems: BillWithItems,
    val isPrinting: Boolean = false,
    val printStatus: String = BillEntity.PRINT_STATUS_PENDING,
    val printMessage: String? = null
)

data class DashboardMetrics(
    val todaySales: BigDecimal = MoneyMath.ZERO,
    val todayBillsCount: Int = 0,
    val todayAverage: BigDecimal = MoneyMath.ZERO
)

class CartBillViewModel(
    private val repository: CartBillRepository,
    val printerManager: BluetoothPrinterManager,
    private val backupManager: BackupManager
) : ViewModel() {

    private val _currentScreen = MutableStateFlow(AppScreen.DASHBOARD)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _checkoutResult = MutableStateFlow<CheckoutResultState?>(null)
    val checkoutResult: StateFlow<CheckoutResultState?> = _checkoutResult.asStateFlow()

    private val _isProcessingCheckout = MutableStateFlow(false)
    val isProcessingCheckout: StateFlow<Boolean> = _isProcessingCheckout.asStateFlow()

    private val _isBackupBusy = MutableStateFlow(false)
    val isBackupBusy: StateFlow<Boolean> = _isBackupBusy.asStateFlow()

    private val _selectedDateFilter = MutableStateFlow<String?>(null)
    val selectedDateFilter: StateFlow<String?> = _selectedDateFilter.asStateFlow()

    val settings: StateFlow<AppSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val categories: StateFlow<List<CategoryEntity>> = repository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allProducts: StateFlow<List<ProductWithVariations>> = repository.allProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProducts: StateFlow<List<ProductWithVariations>> = repository.activeProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val draftCartItems: StateFlow<List<DraftCartItemEntity>> = repository.draftCartItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val draftBillDiscount: StateFlow<BillDiscountState> = repository.draftBillDiscount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BillDiscountState())

    /** Sum of all line totals after per-item discounts, before total-bill discount. */
    val cartSubtotal: StateFlow<BigDecimal> = draftCartItems
        .map { items -> MoneyMath.sum(items.map { it.netLineTotal }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MoneyMath.ZERO)

    val cartItemDiscountTotal: StateFlow<BigDecimal> = draftCartItems
        .map { items -> MoneyMath.sum(items.map { it.discountAmount }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MoneyMath.ZERO)

    val cartBillDiscountAmount: StateFlow<BigDecimal> = combine(cartSubtotal, draftBillDiscount) { subtotal, disc ->
        MoneyMath.calculateDiscountAmount(subtotal, disc.type, disc.value)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MoneyMath.ZERO)

    val cartTotal: StateFlow<BigDecimal> = combine(cartSubtotal, draftBillDiscount) { subtotal, disc ->
        MoneyMath.applyDiscount(subtotal, disc.type, disc.value)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MoneyMath.ZERO)

    val allBills: StateFlow<List<BillWithItems>> = repository.allBills
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dailySummaries: StateFlow<List<DailySalesSummary>> = allBills
        .map { CartBillRepository.computeDailySummaries(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayMetrics: StateFlow<DashboardMetrics> = allBills
        .map { bills ->
            val todayKey = MoneyMath.toDateKey(System.currentTimeMillis())
            val todays = bills.filter { it.bill.dateKey == todayKey }
            val total = MoneyMath.sum(todays.map { it.bill.totalAmount })
            DashboardMetrics(
                todaySales = total,
                todayBillsCount = todays.size,
                todayAverage = MoneyMath.average(total, todays.size)
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardMetrics())

    val printerState: StateFlow<PrinterState> = printerManager.state

    val cartCountByProductId: StateFlow<Map<Long, BigDecimal>> = draftCartItems
        .map { items ->
            val map = mutableMapOf<Long, BigDecimal>()
            items.forEach { item ->
                val pid = item.productId ?: return@forEach
                map[pid] = (map[pid] ?: BigDecimal.ZERO).add(item.quantity)
            }
            map
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // --- Navigation ---
    fun navigateTo(screen: AppScreen) {
        if (screen == AppScreen.PRINTER_SETTINGS) {
            printerManager.refreshStatus()
        }
        _currentScreen.value = screen
    }

    fun navigateBack() {
        _currentScreen.value = when (_currentScreen.value) {
            AppScreen.DASHBOARD -> AppScreen.DASHBOARD
            else -> AppScreen.DASHBOARD
        }
    }

    fun openHistoryForDate(dateKey: String) {
        _selectedDateFilter.value = dateKey
        _currentScreen.value = AppScreen.BILL_HISTORY
    }

    fun clearHistoryDateFilter() {
        _selectedDateFilter.value = null
    }

    // --- Categories ---
    fun saveCategory(name: String, iconKey: String = "custom", existing: CategoryEntity? = null) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) {
            emitMessage("Please enter a category name.")
            return
        }
        viewModelScope.launch {
            repository.saveCategory(
                name = cleaned,
                iconKey = iconKey,
                existingId = existing?.id ?: 0L,
                existingSortOrder = existing?.sortOrder
            )
            emitMessage(if (existing == null) "Category \"$cleaned\" added." else "Category updated.")
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.deleteCategory(category)
            emitMessage("Category \"${category.name}\" removed.")
        }
    }

    // --- Products & Variations ---
    fun saveProduct(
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
    ) {
        val cleanedName = name.trim()
        if (cleanedName.isEmpty()) {
            emitMessage("Enter a product name.")
            return
        }
        val parsedVariations = variations.mapNotNull { (vName, vPriceStr) ->
            if (vName.isBlank() && vPriceStr.isBlank()) return@mapNotNull null
            val vCleaned = vName.trim()
            if (vCleaned.isEmpty()) {
                emitMessage("Every variation needs a name.")
                return
            }
            val parsedPrice = MoneyMath.parseMoney(vPriceStr)
            if (parsedPrice == null) {
                emitMessage("Enter a valid price for \"$vCleaned\".")
                return
            }
            vCleaned to parsedPrice
        }

        val basePrice = if (parsedVariations.isNotEmpty()) {
            MoneyMath.parseMoney(priceText) ?: parsedVariations.minOf { it.second }
        } else {
            MoneyMath.parseMoney(priceText) ?: run {
                emitMessage("Enter a valid price greater than zero.")
                return
            }
        }

        viewModelScope.launch {
            repository.saveProduct(
                productId = productId,
                categoryId = categoryId,
                name = cleanedName,
                sellingPrice = basePrice,
                description = description,
                isActive = isActive,
                sortOrder = sortOrder,
                imagePath = imagePath,
                variations = parsedVariations
            )
            emitMessage(if (productId == 0L) "\"$cleanedName\" added to menu." else "\"$cleanedName\" updated.")
            onSaved()
        }
    }

    fun toggleProductActive(product: ProductEntity) {
        viewModelScope.launch {
            repository.toggleProductActive(product)
        }
    }

    fun deleteProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.deleteProduct(product)
            emitMessage("\"${product.name}\" deleted. Past bills are unaffected.")
        }
    }

    fun moveProduct(product: ProductEntity, direction: Int, currentList: List<ProductEntity>) {
        val idx = currentList.indexOfFirst { it.id == product.id }
        val targetIdx = idx + direction
        if (idx < 0 || targetIdx !in currentList.indices) return
        viewModelScope.launch {
            repository.swapProductOrder(product, currentList[targetIdx], currentList)
        }
    }

    fun importProductPhoto(uri: Uri, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val path = repository.copyImageToInternalStorage(uri)
            if (path == null) emitMessage("Could not load selected image.")
            onResult(path)
        }
    }

    // --- Cart & Quick Billing ---
    fun addProductToCart(productWithVars: ProductWithVariations, variationIndex: Int? = null) {
        viewModelScope.launch {
            val variation = variationIndex?.let { productWithVars.sortedVariations.getOrNull(it) }
            repository.addMenuItemToCart(productWithVars.product, variation)
        }
    }

    fun addCustomItem(
        name: String,
        priceText: String,
        qtyText: String,
        saveToMenu: Boolean,
        categoryId: Long?,
        onSuccess: () -> Unit
    ) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) {
            emitMessage("Enter an item name.")
            return
        }
        val price = MoneyMath.parseMoney(priceText)
        if (price == null) {
            emitMessage("Enter a valid price greater than zero.")
            return
        }
        val qty = MoneyMath.parsePositiveDecimal(qtyText)
        if (qty == null) {
            emitMessage("Enter a valid quantity greater than zero.")
            return
        }
        viewModelScope.launch {
            repository.addCustomItemToCart(cleaned, price, qty, saveToMenu, categoryId)
            emitMessage(if (saveToMenu) "\"$cleaned\" added & saved to menu." else "\"$cleaned\" added to bill.")
            onSuccess()
        }
    }

    fun incrementCartItem(item: DraftCartItemEntity) {
        viewModelScope.launch { repository.incrementCartItem(item) }
    }

    fun decrementCartItem(item: DraftCartItemEntity) {
        viewModelScope.launch { repository.decrementCartItem(item) }
    }

    fun setCartItemQuantity(item: DraftCartItemEntity, qtyText: String) {
        val qty = MoneyMath.parsePositiveDecimal(qtyText)
        if (qty == null) {
            emitMessage("Enter a valid quantity greater than zero.")
            return
        }
        viewModelScope.launch { repository.updateCartItemQuantity(item, qty) }
    }

    fun applyItemDiscount(item: DraftCartItemEntity, type: String, valueText: String) {
        val parsed = MoneyMath.parsePositiveDecimal(valueText)
        if (parsed == null) {
            emitMessage("Enter a valid discount greater than zero.")
            return
        }
        if (type == DiscountTypes.PERCENT && parsed > BigDecimal("100")) {
            emitMessage("Percentage discount cannot exceed 100%.")
            return
        }
        if (type == DiscountTypes.AMOUNT && parsed > item.grossLineTotal) {
            emitMessage("Discount cannot exceed the item price.")
            return
        }
        viewModelScope.launch {
            repository.setCartItemDiscount(item, type, parsed)
        }
    }

    fun clearItemDiscount(item: DraftCartItemEntity) {
        viewModelScope.launch { repository.clearCartItemDiscount(item) }
    }

    fun applyBillDiscount(type: String, valueText: String) {
        val subtotal = cartSubtotal.value
        if (subtotal <= BigDecimal.ZERO) {
            emitMessage("Add items before applying a bill discount.")
            return
        }
        val parsed = MoneyMath.parsePositiveDecimal(valueText)
        if (parsed == null) {
            emitMessage("Enter a valid discount greater than zero.")
            return
        }
        if (type == DiscountTypes.PERCENT && parsed > BigDecimal("100")) {
            emitMessage("Percentage discount cannot exceed 100%.")
            return
        }
        if (type == DiscountTypes.AMOUNT && parsed > subtotal) {
            emitMessage("Discount cannot exceed the bill subtotal.")
            return
        }
        viewModelScope.launch {
            repository.setBillDiscount(type, parsed)
        }
    }

    fun clearBillDiscount() {
        viewModelScope.launch { repository.clearBillDiscount() }
    }

    fun removeCartItem(item: DraftCartItemEntity) {
        viewModelScope.launch { repository.removeCartItem(item) }
    }

    fun clearCart() {
        viewModelScope.launch {
            repository.clearCart()
            emitMessage("Current bill cleared.")
        }
    }

    // --- Complete Bill & Print Flow (Never loses saved bills / No duplicate bills on retry) ---
    fun completeBill() {
        if (_isProcessingCheckout.value) return
        if (draftCartItems.value.isEmpty()) {
            emitMessage("Add at least one item before completing the bill.")
            return
        }
        _isProcessingCheckout.value = true
        viewModelScope.launch {
            val result = repository.completeCurrentBill()
            result.onFailure { err ->
                emitMessage(err.message ?: "Unable to complete bill.")
                _isProcessingCheckout.value = false
            }.onSuccess { savedBill ->
                val currentSettings = settings.value
                val shouldAutoPrint = currentSettings.autoPrintOnComplete
                val isConnected = printerState.value.connectionStatus == ConnectionStatus.CONNECTED

                if (!shouldAutoPrint) {
                    repository.recordPrintResult(savedBill.bill.id, BillEntity.PRINT_STATUS_NO_PRINTER, null, false)
                    _checkoutResult.value = CheckoutResultState(
                        billWithItems = savedBill,
                        isPrinting = false,
                        printStatus = BillEntity.PRINT_STATUS_NO_PRINTER,
                        printMessage = "Bill #${savedBill.bill.billNumber} saved. Auto-print is off."
                    )
                } else if (!isConnected) {
                    repository.recordPrintResult(
                        savedBill.bill.id,
                        BillEntity.PRINT_STATUS_NO_PRINTER,
                        "No printer connected",
                        false
                    )
                    _checkoutResult.value = CheckoutResultState(
                        billWithItems = savedBill,
                        isPrinting = false,
                        printStatus = BillEntity.PRINT_STATUS_NO_PRINTER,
                        printMessage = "Bill #${savedBill.bill.billNumber} saved! Connect a Bluetooth printer to print."
                    )
                } else {
                    _checkoutResult.value = CheckoutResultState(
                        billWithItems = savedBill,
                        isPrinting = true,
                        printStatus = BillEntity.PRINT_STATUS_PENDING,
                        printMessage = "Printing receipt..."
                    )
                    attemptPrintForBill(savedBill, isCheckoutDialog = true)
                }
                _isProcessingCheckout.value = false
            }
        }
    }

    private suspend fun attemptPrintForBill(billWithItems: BillWithItems, isCheckoutDialog: Boolean) {
        val currentSettings = settings.value
        val bytes = EscPosFormatter.buildReceiptBytes(billWithItems, currentSettings)
        val printResult = printerManager.printBytes(bytes)
        if (printResult.isSuccess) {
            repository.recordPrintResult(billWithItems.bill.id, BillEntity.PRINT_STATUS_PRINTED, null, true)
            val refreshed = repository.getBillWithItems(billWithItems.bill.id) ?: billWithItems
            if (isCheckoutDialog) {
                _checkoutResult.value = CheckoutResultState(
                    billWithItems = refreshed,
                    isPrinting = false,
                    printStatus = BillEntity.PRINT_STATUS_PRINTED,
                    printMessage = "Bill #${refreshed.bill.billNumber} saved and receipt printed!"
                )
            } else {
                emitMessage("Receipt for Bill #${refreshed.bill.billNumber} printed!")
            }
        } else {
            val errMsg = printResult.exceptionOrNull()?.message ?: "Printer disconnected"
            repository.recordPrintResult(billWithItems.bill.id, BillEntity.PRINT_STATUS_FAILED, errMsg, false)
            val refreshed = repository.getBillWithItems(billWithItems.bill.id) ?: billWithItems
            if (isCheckoutDialog) {
                _checkoutResult.value = CheckoutResultState(
                    billWithItems = refreshed,
                    isPrinting = false,
                    printStatus = BillEntity.PRINT_STATUS_FAILED,
                    printMessage = "Bill saved safely! Print failed: $errMsg"
                )
            } else {
                emitMessage("Print failed: $errMsg")
            }
        }
    }

    fun retryCheckoutPrint() {
        val current = _checkoutResult.value ?: return
        if (current.isPrinting) return
        viewModelScope.launch {
            _checkoutResult.value = current.copy(isPrinting = true, printMessage = "Retrying print...")
            attemptPrintForBill(current.billWithItems, isCheckoutDialog = true)
        }
    }

    fun dismissCheckoutResult() {
        _checkoutResult.value = null
    }

    fun reprintBill(billWithItems: BillWithItems) {
        if (printerState.value.connectionStatus != ConnectionStatus.CONNECTED) {
            emitMessage("Connect a Bluetooth printer first in Printer Settings.")
            return
        }
        viewModelScope.launch {
            attemptPrintForBill(billWithItems, isCheckoutDialog = false)
        }
    }

    fun deleteBill(billId: Long) {
        viewModelScope.launch {
            repository.deleteBill(billId)
            emitMessage("Bill deleted from history.")
        }
    }

    // --- Printer Settings ---
    fun startPrinterScan() = printerManager.startScan()
    fun stopPrinterScan() = printerManager.stopScan()

    fun connectPrinter(printer: DiscoveredPrinter) {
        viewModelScope.launch {
            val res = printerManager.connect(printer)
            res.onSuccess {
                repository.prefs.savePrinter(printer.address, printer.name, printer.transport.name)
                emitMessage("Connected to ${printer.name}.")
            }.onFailure { err ->
                emitMessage(err.message ?: "Failed to connect.")
            }
        }
    }

    fun reconnectSavedPrinter() {
        val s = settings.value
        val addr = s.savedPrinterAddress ?: run {
            emitMessage("No saved printer yet.")
            return
        }
        val transport = runCatching { PrinterTransport.valueOf(s.savedPrinterTransport) }.getOrDefault(PrinterTransport.CLASSIC)
        connectPrinter(
            DiscoveredPrinter(
                name = s.savedPrinterName ?: "Saved Printer",
                address = addr,
                isPaired = true,
                transport = transport
            )
        )
    }

    fun disconnectPrinter() {
        printerManager.disconnect()
        emitMessage("Printer disconnected.")
    }

    fun forgetSavedPrinter() {
        printerManager.disconnect()
        viewModelScope.launch {
            repository.prefs.clearSavedPrinter()
            emitMessage("Saved printer removed.")
        }
    }

    fun testPrint() {
        if (printerState.value.connectionStatus != ConnectionStatus.CONNECTED) {
            emitMessage("Connect a printer first before running a test print.")
            return
        }
        viewModelScope.launch {
            val bytes = EscPosFormatter.buildTestPrintBytes(settings.value)
            val res = printerManager.printBytes(bytes)
            res.onSuccess { emitMessage("Test receipt sent to printer!") }
                .onFailure { emitMessage(it.message ?: "Test print failed.") }
        }
    }

    // --- Preferences ---
    fun updateShopName(name: String) = viewModelScope.launch {
        repository.prefs.updateShopName(name)
        emitMessage("Shop name updated.")
    }

    fun updateCurrencySymbol(symbol: String) = viewModelScope.launch {
        repository.prefs.updateCurrencySymbol(symbol)
    }

    fun updatePaperWidth(widthMm: Int) = viewModelScope.launch {
        repository.prefs.updatePaperWidth(widthMm)
    }

    fun updateAutoPrint(enabled: Boolean) = viewModelScope.launch {
        repository.prefs.updateAutoPrint(enabled)
    }

    fun updateCenterShopName(enabled: Boolean) = viewModelScope.launch {
        repository.prefs.updateCenterShopName(enabled)
    }

    fun updateBoldTotal(enabled: Boolean) = viewModelScope.launch {
        repository.prefs.updateBoldTotal(enabled)
    }

    fun updateFeedLines(lines: Int) = viewModelScope.launch {
        repository.prefs.updateFeedLines(lines)
    }

    fun updateTopBlankLines(lines: Int) = viewModelScope.launch {
        repository.prefs.updateTopBlankLines(lines)
    }

    fun updateThemeMode(mode: ThemeMode) = viewModelScope.launch {
        repository.prefs.updateThemeMode(mode)
    }

    // --- Backup & Restore ---
    fun exportBackup(uri: Uri, scope: BackupScope) {
        viewModelScope.launch {
            _isBackupBusy.value = true
            backupManager.exportToUri(uri, scope)
                .onSuccess { emitMessage(it) }
                .onFailure { emitMessage("Export failed: ${it.message}") }
            _isBackupBusy.value = false
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            _isBackupBusy.value = true
            backupManager.restoreFromUri(uri)
                .onSuccess { summary ->
                    emitMessage("Restored ${summary.categoriesRestored} categories, ${summary.productsRestored} products, ${summary.billsRestored} bills.")
                }
                .onFailure { emitMessage("Restore failed: ${it.message}") }
            _isBackupBusy.value = false
        }
    }

    fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }

    override fun onCleared() {
        super.onCleared()
        printerManager.stopScan()
    }

    companion object {
        fun factory(
            repository: CartBillRepository,
            printerManager: BluetoothPrinterManager,
            backupManager: BackupManager
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CartBillViewModel(repository, printerManager, backupManager) as T
            }
        }
    }
}
