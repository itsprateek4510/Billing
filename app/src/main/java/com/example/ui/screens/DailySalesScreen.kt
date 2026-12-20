package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.repository.DailySalesSummary
import com.example.ui.DashboardMetrics
import com.example.ui.components.CartBillTopBar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatMiniCard
import com.example.util.MoneyMath
import java.math.BigDecimal

@Composable
fun DailySalesScreen(
    settings: AppSettings,
    todayMetrics: DashboardMetrics,
    dailySummaries: List<DailySalesSummary>,
    onBack: () -> Unit,
    onOpenDateBills: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            CartBillTopBar(
                title = "Daily Sales",
                onBack = onBack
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
                // Today's Prominent Hero Card
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(22.dp)) {
                            Text(
                                text = "Today's Total Sales",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = MoneyMath.formatAmount(todayMetrics.todaySales, settings.currencySymbol),
                                style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.ExtraBold)
                            )
                        }
                    }
                }

                // Today's Completed Bills & Average Bill Value
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatMiniCard(
                            label = "Completed Bills",
                            value = todayMetrics.todayBillsCount.toString(),
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = "Average Bill",
                            value = MoneyMath.formatAmount(todayMetrics.todayAverage, settings.currencySymbol),
                            icon = Icons.Filled.Payments,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Simple recent days bar chart (Compose Canvas)
                if (dailySummaries.isNotEmpty()) {
                    item {
                        val recent = dailySummaries.take(7).reversed()
                        val primaryColor = MaterialTheme.colorScheme.primary
                        val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        val maxVal = recent.maxOfOrNull { it.totalSales }?.takeIf { it > BigDecimal.ZERO } ?: BigDecimal.ONE

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Recent Days", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(14.dp))
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(130.dp)
                                ) {
                                    val count = recent.size.coerceAtLeast(1)
                                    val slotWidth = size.width / count
                                    val barWidth = (slotWidth * 0.52f).coerceAtMost(48f)
                                    recent.forEachIndexed { idx, summary ->
                                        val ratio = summary.totalSales.toFloat() / maxVal.toFloat()
                                        val barHeight = (size.height * ratio).coerceAtLeast(6f)
                                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                                        drawRoundRect(
                                            color = trackColor,
                                            topLeft = Offset(left, 0f),
                                            size = Size(barWidth, size.height),
                                            cornerRadius = CornerRadius(12f, 12f)
                                        )
                                        drawRoundRect(
                                            color = primaryColor,
                                            topLeft = Offset(left, size.height - barHeight),
                                            size = Size(barWidth, barHeight),
                                            cornerRadius = CornerRadius(12f, 12f)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    recent.forEach { summary ->
                                        Text(
                                            text = summary.dateKey.takeLast(2),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Date-Based Sales History",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (dailySummaries.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Filled.Analytics,
                            title = "No sales recorded yet",
                            subtitle = "Complete your first bill to see today's summary and date-by-date history."
                        )
                    }
                } else {
                    items(dailySummaries, key = { it.dateKey }) { day ->
                        Surface(
                            onClick = { onOpenDateBills(day.dateKey) },
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = MoneyMath.formatDisplayDateKey(day.dateKey),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${day.billCount} ${if (day.billCount == 1) "bill" else "bills"} • Avg ${MoneyMath.formatAmount(day.averageBillValue, settings.currencySymbol)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = MoneyMath.formatAmount(day.totalSales, settings.currencySymbol),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "View bills for this date",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
