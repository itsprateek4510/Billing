package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AppSettings
import com.example.printer.PrinterState
import com.example.ui.AppScreen
import com.example.ui.DashboardMetrics
import com.example.ui.components.PrinterStatusChip
import com.example.ui.components.StatMiniCard
import com.example.util.MoneyMath

@Composable
fun DashboardScreen(
    settings: AppSettings,
    metrics: DashboardMetrics,
    printerState: PrinterState,
    openCartCount: Int,
    onNavigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top bar row: offline badge + Bluetooth printer status chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = CircleShape
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudOff,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Offline POS",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                PrinterStatusChip(
                    status = printerState.connectionStatus,
                    printerName = printerState.connectedDevice?.name ?: settings.savedPrinterName,
                    onClick = { onNavigate(AppScreen.PRINTER_SETTINGS) }
                )
            }

            // Hero Banner Card with generated food cart photography
            Surface(
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 6.dp,
                color = Color(0xFF21140E),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_cart_hero),
                        contentDescription = stringResource(R.string.cd_app_hero),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Deep espresso left-to-right scrim for crisp text legibility
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to Color(0xE81C110B),
                                    0.55f to Color(0xB81C110B),
                                    1.0f to Color(0x221C110B)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(22.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = settings.shopName,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFFFD8A8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Today's Sales",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFE7D3C2)
                            )
                        }
                        Column {
                            Text(
                                text = MoneyMath.formatAmount(metrics.todaySales, settings.currencySymbol),
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 42.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${metrics.todayBillsCount} ${if (metrics.todayBillsCount == 1) "bill" else "bills"} completed today",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFF3E2D2)
                            )
                        }
                    }
                }
            }

            // Most prominent element: NEW BILL CTA button
            Button(
                onClick = { onNavigate(AppScreen.QUICK_BILL) },
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .testTag("dashboard_new_bill_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (openCartCount > 0) Icons.Filled.AddShoppingCart else Icons.Filled.PointOfSale,
                                contentDescription = null,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = if (openCartCount > 0) "Resume Bill ($openCartCount)" else "New Bill",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (openCartCount > 0) "Tap to finish open order" else "Quick tap checkout & print",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            // Secondary Today's KPI Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatMiniCard(
                    label = "Today's Bills",
                    value = metrics.todayBillsCount.toString(),
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    onClick = { onNavigate(AppScreen.BILL_HISTORY) },
                    modifier = Modifier.weight(1f)
                )
                StatMiniCard(
                    label = "Avg Bill",
                    value = MoneyMath.formatAmount(metrics.todayAverage, settings.currencySymbol),
                    icon = Icons.Filled.Payments,
                    onClick = { onNavigate(AppScreen.DAILY_SALES) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Section Title
            Text(
                text = "Cart Controls",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )

            // 2x2 Action Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DashboardTile(
                    title = "Manage Menu",
                    subtitle = "Items, prices & sizes",
                    icon = Icons.Filled.RestaurantMenu,
                    tintBg = MaterialTheme.colorScheme.secondaryContainer,
                    tintFg = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = { onNavigate(AppScreen.MANAGE_MENU) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_manage_menu_tile")
                )
                DashboardTile(
                    title = "Bill History",
                    subtitle = "View & reprint bills",
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    tintBg = MaterialTheme.colorScheme.primaryContainer,
                    tintFg = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = { onNavigate(AppScreen.BILL_HISTORY) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_bill_history_tile")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DashboardTile(
                    title = "Printer Setup",
                    subtitle = if (printerState.connectedDevice != null) {
                        "Connected (${settings.paperWidthMm}mm)"
                    } else {
                        "Bluetooth 58 / 80mm"
                    },
                    icon = if (printerState.connectedDevice != null) Icons.Filled.BluetoothConnected else Icons.Filled.Print,
                    tintBg = MaterialTheme.colorScheme.tertiaryContainer,
                    tintFg = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = { onNavigate(AppScreen.PRINTER_SETTINGS) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_printer_settings_tile")
                )
                DashboardTile(
                    title = "Daily Sales",
                    subtitle = "Day-by-day summary",
                    icon = Icons.Filled.Analytics,
                    tintBg = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tintFg = MaterialTheme.colorScheme.onSurface,
                    onClick = { onNavigate(AppScreen.DAILY_SALES) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_daily_sales_tile")
                )
            }

            // Shop Settings & Backup Strip
            Surface(
                onClick = { onNavigate(AppScreen.SETTINGS_BACKUP) },
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_settings_backup_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Settings & Backup",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Shop name, currency, export & restore data",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DashboardTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tintBg: Color,
    tintFg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = modifier.height(126.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tintBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tintFg,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
