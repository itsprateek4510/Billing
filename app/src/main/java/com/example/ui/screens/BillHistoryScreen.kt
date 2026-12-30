package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppSettings
import com.example.data.local.BillWithItems
import com.example.printer.EscPosFormatter
import com.example.ui.components.CartBillTopBar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PrintStatusBadge
import com.example.ui.components.ReceiptPaperCard
import com.example.util.MoneyMath

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillHistoryScreen(
    settings: AppSettings,
    bills: List<BillWithItems>,
    dateFilter: String?,
    onClearDateFilter: () -> Unit,
    onBack: () -> Unit,
    onReprintBill: (BillWithItems) -> Unit,
    onDeleteBill: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var selectedBill by remember { mutableStateOf<BillWithItems?>(null) }
    var deleteConfirmBill by remember { mutableStateOf<BillWithItems?>(null) }

    val filteredBills = remember(bills, dateFilter, searchQuery) {
        bills.filter { bwi ->
            val matchDate = dateFilter == null || bwi.bill.dateKey == dateFilter
            val matchQuery = searchQuery.isBlank() ||
                bwi.bill.billNumber.toString().contains(searchQuery.trim(), ignoreCase = true) ||
                bwi.items.any {
                    it.productNameSnapshot.contains(searchQuery, ignoreCase = true) ||
                        it.variationNameSnapshot?.contains(searchQuery, ignoreCase = true) == true
                }
            matchDate && matchQuery
        }
    }

    Scaffold(
        topBar = {
            CartBillTopBar(
                title = "Bill History",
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by bill # or item name...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_clear_search))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("history_search_input")
                )

                if (dateFilter != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InputChip(
                            selected = true,
                            onClick = onClearDateFilter,
                            label = { Text("Date: ${MoneyMath.formatDisplayDateKey(dateFilter)}") },
                            trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Clear filter", modifier = Modifier.size(16.dp)) }
                        )
                    }
                }

                if (bills.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        title = "No bills yet",
                        subtitle = "Completed bills are saved permanently here with their original item names and prices, even offline.",
                        modifier = Modifier.weight(1f)
                    )
                } else if (filteredBills.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Filled.Search,
                        title = "No matching bills",
                        subtitle = "Try clearing your search or date filter.",
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(filteredBills, key = { it.bill.id }) { bwi ->
                            BillHistoryRowCard(
                                billWithItems = bwi,
                                currencySymbol = settings.currencySymbol,
                                onClick = { selectedBill = bwi }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedBill?.let { bwi ->
        val previewText = remember(bwi, settings) {
            EscPosFormatter.buildReceiptPreviewText(bwi, settings, useDisplayCurrency = true)
        }
        ModalBottomSheet(
            onDismissRequest = { selectedBill = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Bill #${bwi.bill.billNumber}",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "${MoneyMath.formatReceiptDate(bwi.bill.createdAtMillis)} • ${MoneyMath.formatReceiptTime(bwi.bill.createdAtMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    PrintStatusBadge(status = bwi.bill.printStatus)
                }

                HorizontalDivider()

                // Exact item snapshot breakdown (immutable historical prices)
                bwi.items.forEach { item ->
                    val displayName = if (item.variationNameSnapshot.isNullOrBlank()) {
                        item.productNameSnapshot
                    } else {
                        "${item.productNameSnapshot} (${item.variationNameSnapshot})"
                    }
                    val hasItemDisc = item.discountAmount > java.math.BigDecimal.ZERO &&
                        com.example.util.MoneyMath.hasDiscount(item.discountType, item.discountValue)
                    val grossLine = MoneyMath.lineTotal(item.quantity, item.unitPriceSnapshot)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${MoneyMath.formatQuantity(item.quantity)} × ${MoneyMath.formatAmount(item.unitPriceSnapshot, settings.currencySymbol)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (hasItemDisc) {
                                Text(
                                    text = "Discount (${MoneyMath.formatDiscountLabel(item.discountType, item.discountValue, settings.currencySymbol)}): -${MoneyMath.formatAmount(item.discountAmount, settings.currencySymbol)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            if (hasItemDisc) {
                                Text(
                                    text = MoneyMath.formatAmount(grossLine, settings.currencySymbol),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = MoneyMath.formatAmount(item.lineTotal, settings.currencySymbol),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                HorizontalDivider()

                val hasBillDisc = bwi.bill.discountAmount > java.math.BigDecimal.ZERO &&
                    com.example.util.MoneyMath.hasDiscount(bwi.bill.discountType, bwi.bill.discountValue)
                if (hasBillDisc) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Subtotal", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(MoneyMath.formatAmount(bwi.bill.subtotalAmount, settings.currencySymbol), style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Bill Discount (${MoneyMath.formatDiscountLabel(bwi.bill.discountType, bwi.bill.discountValue, settings.currencySymbol)})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            text = "-${MoneyMath.formatAmount(bwi.bill.discountAmount, settings.currencySymbol)}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("TOTAL", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = MoneyMath.formatAmount(bwi.bill.totalAmount, settings.currencySymbol),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                ReceiptPaperCard(
                    receiptText = previewText,
                    paperWidthMm = settings.paperWidthMm
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onReprintBill(bwi) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("history_reprint_button")
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Reprint Receipt")
                    }
                    IconButton(
                        onClick = {
                            deleteConfirmBill = bwi
                            selectedBill = null
                        },
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("history_delete_bill_button")
                    ) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Delete bill",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    deleteConfirmBill?.let { bwi ->
        AlertDialog(
            onDismissRequest = { deleteConfirmBill = null },
            title = { Text("Delete Bill #${bwi.bill.billNumber}?") },
            text = { Text("This permanently deletes the transaction from local history and daily sales totals.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteBill(bwi.bill.id)
                    deleteConfirmBill = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmBill = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun BillHistoryRowCard(
    billWithItems: BillWithItems,
    currencySymbol: String,
    onClick: () -> Unit
) {
    val bill = billWithItems.bill
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bill_row_${bill.billNumber}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Bill #${bill.billNumber}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    PrintStatusBadge(status = bill.printStatus)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${MoneyMath.formatReceiptDate(bill.createdAtMillis)} • ${MoneyMath.formatReceiptTime(bill.createdAtMillis)} • ${bill.itemCount} ${if (bill.itemCount == 1) "product" else "products"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = MoneyMath.formatAmount(bill.totalAmount, currencySymbol),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
