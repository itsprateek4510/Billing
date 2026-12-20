package com.example.ui.screens

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.BillEntity
import com.example.data.local.BillItemEntity
import com.example.data.local.BillWithItems
import com.example.printer.ConnectionStatus
import com.example.printer.DiscoveredPrinter
import com.example.printer.EscPosFormatter
import com.example.printer.PrinterState
import com.example.printer.PrinterTransport
import com.example.ui.components.CartBillTopBar
import com.example.ui.components.ReceiptPaperCard
import java.math.BigDecimal

@Composable
fun PrinterSettingsScreen(
    settings: AppSettings,
    printerState: PrinterState,
    requiredPermissions: Array<String>,
    onBack: () -> Unit,
    onRefreshStatus: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectPrinter: (DiscoveredPrinter) -> Unit,
    onReconnectSaved: () -> Unit,
    onDisconnect: () -> Unit,
    onForgetSaved: () -> Unit,
    onTestPrint: () -> Unit,
    onUpdatePaperWidth: (Int) -> Unit,
    onUpdateAutoPrint: (Boolean) -> Unit,
    onUpdateCenterShopName: (Boolean) -> Unit,
    onUpdateBoldTotal: (Boolean) -> Unit,
    onUpdateFeedLines: (Int) -> Unit,
    onUpdateTopBlankLines: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        onStopScan()
        onBack()
    }

    DisposableEffect(Unit) {
        onRefreshStatus()
        onDispose { onStopScan() }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        onRefreshStatus()
        if (grants.values.all { it }) {
            onStartScan()
        }
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshStatus()
    }

    val samplePreview = remember(settings) {
        val now = System.currentTimeMillis()
        val sampleBill = BillWithItems(
            bill = BillEntity(
                billNumber = 1,
                createdAtMillis = now,
                dateKey = "2026-12-15",
                totalAmount = BigDecimal("200"),
                itemCount = 2,
                shopNameSnapshot = settings.shopName
            ),
            items = listOf(
                BillItemEntity(
                    billId = 1,
                    productNameSnapshot = "Mini Pancakes",
                    unitPriceSnapshot = BigDecimal("60"),
                    quantity = BigDecimal("2"),
                    lineTotal = BigDecimal("120")
                ),
                BillItemEntity(
                    billId = 1,
                    productNameSnapshot = "French Fries",
                    unitPriceSnapshot = BigDecimal("80"),
                    quantity = BigDecimal("1"),
                    lineTotal = BigDecimal("80")
                )
            )
        )
        EscPosFormatter.buildReceiptPreviewText(sampleBill, settings, useDisplayCurrency = true)
    }

    Scaffold(
        topBar = {
            CartBillTopBar(
                title = "Printer Settings",
                onBack = {
                    onStopScan()
                    onBack()
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                // Active Connection Card
                item {
                    val isConnected = printerState.connectionStatus == ConnectionStatus.CONNECTED
                    val isConnecting = printerState.connectionStatus == ConnectionStatus.CONNECTING
                    Surface(
                        color = when {
                            isConnected -> MaterialTheme.colorScheme.tertiaryContainer
                            isConnecting -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.7f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isConnecting) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                                    } else {
                                        Icon(
                                            imageVector = if (isConnected) Icons.Filled.BluetoothConnected else Icons.Filled.BluetoothDisabled,
                                            contentDescription = null,
                                            tint = if (isConnected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when {
                                            isConnected -> "Connected"
                                            isConnecting -> "Connecting..."
                                            else -> "No Printer Connected"
                                        },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = when {
                                            isConnected -> "${printerState.connectedDevice?.name} (${printerState.connectedDevice?.transport?.name})"
                                            !printerState.bluetoothSupported -> "Bluetooth adapter unavailable on this device"
                                            !printerState.hasPermissions -> "Grant Bluetooth permission to scan & connect"
                                            !printerState.bluetoothEnabled -> "Turn on Bluetooth to connect your printer"
                                            else -> "Select a paired or nearby ESC/POS printer below"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (isConnected) {
                                    Button(
                                        onClick = onTestPrint,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("printer_test_print_button")
                                    ) {
                                        Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Test Print")
                                    }
                                    OutlinedButton(
                                        onClick = onDisconnect,
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.testTag("printer_disconnect_button")
                                    ) {
                                        Text("Disconnect")
                                    }
                                } else if (!printerState.hasPermissions) {
                                    Button(
                                        onClick = { permissionLauncher.launch(requiredPermissions) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("printer_grant_permission_button")
                                    ) {
                                        Text("Allow Bluetooth Access")
                                    }
                                } else if (!printerState.bluetoothEnabled && printerState.bluetoothSupported) {
                                    Button(
                                        onClick = { enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Turn On Bluetooth")
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            if (printerState.isScanning) onStopScan() else onStartScan()
                                        },
                                        enabled = printerState.bluetoothSupported,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("printer_scan_button")
                                    ) {
                                        Icon(Icons.Filled.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (printerState.isScanning) "Stop Scan" else "Scan for Printers")
                                    }
                                }
                            }

                            if (!printerState.lastError.isNullOrBlank()) {
                                Text(
                                    text = printerState.lastError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                // Saved Printer Card
                if (!settings.savedPrinterAddress.isNullOrBlank()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text("Saved Printer", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            text = settings.savedPrinterName ?: "Thermal Printer",
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${settings.savedPrinterAddress} • ${settings.savedPrinterTransport}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row {
                                    if (printerState.connectedDevice?.address != settings.savedPrinterAddress) {
                                        OutlinedButton(onClick = onReconnectSaved) {
                                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Reconnect")
                                        }
                                    }
                                    IconButton(onClick = onForgetSaved) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Forget saved printer", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                // Discovered / Paired Printers Header + List
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Available Printers", style = MaterialTheme.typography.titleMedium)
                        if (printerState.isScanning) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        }
                    }
                }

                if (printerState.discoveredDevices.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Pair your 58mm or 80mm thermal printer in Android Bluetooth settings or tap \"Scan for Printers\" above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(printerState.discoveredDevices, key = { it.address }) { device ->
                        val isThisConnected = printerState.connectedDevice?.address == device.address &&
                            printerState.connectionStatus == ConnectionStatus.CONNECTED
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                width = if (isThisConnected) 2.dp else 1.dp,
                                color = if (isThisConnected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Bluetooth,
                                        contentDescription = null,
                                        tint = if (isThisConnected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(device.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = buildString {
                                                append(device.address)
                                                append(" • ")
                                                append(if (device.transport == PrinterTransport.BLE) "BLE" else "Classic")
                                                if (device.isPaired) append(" • Paired")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (isThisConnected) {
                                    Text(
                                        text = "Active",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )
                                } else {
                                    Button(onClick = { onConnectPrinter(device) }) {
                                        Text("Connect")
                                    }
                                }
                            }
                        }
                    }
                }

                // Paper Width & Receipt Formatting Section
                item {
                    Spacer(Modifier.height(4.dp))
                    Text("Paper Width & Receipt Format", style = MaterialTheme.typography.titleMedium)
                }

                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Thermal Paper Size", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FilterChip(
                                    selected = settings.paperWidthMm == 58,
                                    onClick = { onUpdatePaperWidth(58) },
                                    label = { Text("58mm (32 chars)") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("paper_width_58")
                                )
                                FilterChip(
                                    selected = settings.paperWidthMm == 80,
                                    onClick = { onUpdatePaperWidth(80) },
                                    label = { Text("80mm (48 chars)") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("paper_width_80")
                                )
                            }

                            HorizontalDivider()

                            ToggleSettingRow("Auto-print on Complete Bill", "Saves bill first even if printer fails", settings.autoPrintOnComplete, onUpdateAutoPrint)
                            ToggleSettingRow("Center shop name", "Align header in the center of receipt", settings.centerShopName, onUpdateCenterShopName)
                            ToggleSettingRow("Bold grand total", "Emphasize final amount in dark ink", settings.boldTotal, onUpdateBoldTotal)

                            HorizontalDivider()

                            StepperSettingRow(
                                label = "Blank lines after receipt",
                                value = settings.feedLinesAfterPrint,
                                onDecrement = { onUpdateFeedLines(settings.feedLinesAfterPrint - 1) },
                                onIncrement = { onUpdateFeedLines(settings.feedLinesAfterPrint + 1) }
                            )
                            StepperSettingRow(
                                label = "Extra top blank lines",
                                value = settings.extraTopBlankLines,
                                onDecrement = { onUpdateTopBlankLines(settings.extraTopBlankLines - 1) },
                                onIncrement = { onUpdateTopBlankLines(settings.extraTopBlankLines + 1) }
                            )
                        }
                    }
                }

                // Live Preview matching exact minimal receipt spec
                item {
                    ReceiptPaperCard(
                        receiptText = samplePreview,
                        paperWidthMm = settings.paperWidthMm
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun StepperSettingRow(
    label: String,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDecrement) {
                Icon(Icons.Filled.Remove, contentDescription = "Decrease")
            }
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            IconButton(onClick = onIncrement) {
                Icon(Icons.Filled.Add, contentDescription = "Increase")
            }
        }
    }
}
