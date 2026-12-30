package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.ThemeMode
import com.example.ui.AppScreen
import com.example.ui.CartBillViewModel
import com.example.ui.screens.BillHistoryScreen
import com.example.ui.screens.DailySalesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ManageMenuScreen
import com.example.ui.screens.PrinterSettingsScreen
import com.example.ui.screens.QuickBillScreen
import com.example.ui.screens.SettingsBackupScreen
import com.example.ui.theme.CartBillTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as CartBillApp

        setContent {
            val vm: CartBillViewModel = viewModel(
                factory = CartBillViewModel.factory(
                    repository = app.repository,
                    printerManager = app.printerManager,
                    backupManager = app.backupManager
                )
            )

            val settings by vm.settings.collectAsStateWithLifecycle()
            val currentScreen by vm.currentScreen.collectAsStateWithLifecycle()
            val categories by vm.categories.collectAsStateWithLifecycle()
            val allProducts by vm.allProducts.collectAsStateWithLifecycle()
            val activeProducts by vm.activeProducts.collectAsStateWithLifecycle()
            val cartItems by vm.draftCartItems.collectAsStateWithLifecycle()
            val cartSubtotal by vm.cartSubtotal.collectAsStateWithLifecycle()
            val billDiscount by vm.draftBillDiscount.collectAsStateWithLifecycle()
            val billDiscountAmount by vm.cartBillDiscountAmount.collectAsStateWithLifecycle()
            val cartTotal by vm.cartTotal.collectAsStateWithLifecycle()
            val cartCountByProduct by vm.cartCountByProductId.collectAsStateWithLifecycle()
            val allBills by vm.allBills.collectAsStateWithLifecycle()
            val dailySummaries by vm.dailySummaries.collectAsStateWithLifecycle()
            val todayMetrics by vm.todayMetrics.collectAsStateWithLifecycle()
            val printerState by vm.printerState.collectAsStateWithLifecycle()
            val checkoutResult by vm.checkoutResult.collectAsStateWithLifecycle()
            val isProcessingCheckout by vm.isProcessingCheckout.collectAsStateWithLifecycle()
            val isBackupBusy by vm.isBackupBusy.collectAsStateWithLifecycle()
            val dateFilter by vm.selectedDateFilter.collectAsStateWithLifecycle()

            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(Unit) {
                vm.messages.collect { msg ->
                    snackbarHostState.showSnackbar(msg)
                }
            }

            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            CartBillTheme(darkTheme = darkTheme) {
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.navigationBarsPadding()
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        Crossfade(
                            targetState = currentScreen,
                            animationSpec = tween(durationMillis = 160),
                            label = "screen_crossfade"
                        ) { screen ->
                            when (screen) {
                                AppScreen.DASHBOARD -> DashboardScreen(
                                    settings = settings,
                                    metrics = todayMetrics,
                                    printerState = printerState,
                                    openCartCount = cartItems.size,
                                    onNavigate = vm::navigateTo
                                )

                                AppScreen.QUICK_BILL -> QuickBillScreen(
                                    settings = settings,
                                    categories = categories,
                                    products = activeProducts,
                                    cartItems = cartItems,
                                    cartSubtotal = cartSubtotal,
                                    billDiscount = billDiscount,
                                    billDiscountAmount = billDiscountAmount,
                                    cartTotal = cartTotal,
                                    cartCountByProductId = cartCountByProduct,
                                    printerState = printerState,
                                    isProcessingCheckout = isProcessingCheckout,
                                    checkoutResult = checkoutResult,
                                    onBack = vm::navigateBack,
                                    onOpenMenu = { vm.navigateTo(AppScreen.MANAGE_MENU) },
                                    onOpenPrinterSettings = { vm.navigateTo(AppScreen.PRINTER_SETTINGS) },
                                    onAddProduct = vm::addProductToCart,
                                    onAddCustomItem = vm::addCustomItem,
                                    onIncrementItem = vm::incrementCartItem,
                                    onDecrementItem = vm::decrementCartItem,
                                    onSetItemQty = vm::setCartItemQuantity,
                                    onApplyItemDiscount = vm::applyItemDiscount,
                                    onClearItemDiscount = vm::clearItemDiscount,
                                    onApplyBillDiscount = vm::applyBillDiscount,
                                    onClearBillDiscount = vm::clearBillDiscount,
                                    onRemoveItem = vm::removeCartItem,
                                    onClearCart = vm::clearCart,
                                    onCompleteBill = vm::completeBill,
                                    onRetryPrint = vm::retryCheckoutPrint,
                                    onDismissCheckoutResult = vm::dismissCheckoutResult
                                )

                                AppScreen.MANAGE_MENU -> ManageMenuScreen(
                                    settings = settings,
                                    categories = categories,
                                    products = allProducts,
                                    onBack = vm::navigateBack,
                                    onSaveCategory = vm::saveCategory,
                                    onDeleteCategory = vm::deleteCategory,
                                    onSaveProduct = vm::saveProduct,
                                    onToggleActive = vm::toggleProductActive,
                                    onDeleteProduct = vm::deleteProduct,
                                    onMoveProduct = vm::moveProduct,
                                    onImportPhoto = vm::importProductPhoto
                                )

                                AppScreen.BILL_HISTORY -> BillHistoryScreen(
                                    settings = settings,
                                    bills = allBills,
                                    dateFilter = dateFilter,
                                    onClearDateFilter = vm::clearHistoryDateFilter,
                                    onBack = vm::navigateBack,
                                    onReprintBill = vm::reprintBill,
                                    onDeleteBill = vm::deleteBill
                                )

                                AppScreen.PRINTER_SETTINGS -> PrinterSettingsScreen(
                                    settings = settings,
                                    printerState = printerState,
                                    requiredPermissions = vm.printerManager.requiredPermissions(),
                                    onBack = vm::navigateBack,
                                    onRefreshStatus = { vm.printerManager.refreshStatus() },
                                    onStartScan = vm::startPrinterScan,
                                    onStopScan = vm::stopPrinterScan,
                                    onConnectPrinter = vm::connectPrinter,
                                    onReconnectSaved = vm::reconnectSavedPrinter,
                                    onDisconnect = vm::disconnectPrinter,
                                    onForgetSaved = vm::forgetSavedPrinter,
                                    onTestPrint = vm::testPrint,
                                    onUpdatePaperWidth = vm::updatePaperWidth,
                                    onUpdateAutoPrint = vm::updateAutoPrint,
                                    onUpdateCenterShopName = vm::updateCenterShopName,
                                    onUpdateBoldTotal = vm::updateBoldTotal,
                                    onUpdateFeedLines = vm::updateFeedLines,
                                    onUpdateTopBlankLines = vm::updateTopBlankLines
                                )

                                AppScreen.DAILY_SALES -> DailySalesScreen(
                                    settings = settings,
                                    todayMetrics = todayMetrics,
                                    dailySummaries = dailySummaries,
                                    onBack = vm::navigateBack,
                                    onOpenDateBills = vm::openHistoryForDate
                                )

                                AppScreen.SETTINGS_BACKUP -> SettingsBackupScreen(
                                    settings = settings,
                                    isBackupBusy = isBackupBusy,
                                    onBack = vm::navigateBack,
                                    onSaveShopName = vm::updateShopName,
                                    onUpdateCurrency = vm::updateCurrencySymbol,
                                    onUpdateThemeMode = vm::updateThemeMode,
                                    onExport = vm::exportBackup,
                                    onRestore = vm::restoreBackup
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
