package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.util.DiscountTypes
import com.example.util.MoneyMath
import java.math.BigDecimal

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscountDialog(
    title: String,
    subtitle: String,
    baseAmount: BigDecimal,
    currencySymbol: String,
    initialType: String,
    initialValue: BigDecimal,
    onDismiss: () -> Unit,
    onApply: (type: String, valueText: String) -> Unit,
    onRemove: () -> Unit
) {
    val hasInitial = MoneyMath.hasDiscount(initialType, initialValue)
    var selectedType by remember {
        mutableStateOf(if (hasInitial) initialType else DiscountTypes.PERCENT)
    }
    var valueText by remember {
        mutableStateOf(
            if (hasInitial) MoneyMath.formatQuantity(initialValue) else ""
        )
    }

    val parsedValue = remember(valueText) { MoneyMath.parsePositiveDecimal(valueText) }
    val errorText = remember(selectedType, parsedValue, baseAmount, currencySymbol) {
        when {
            valueText.isBlank() -> null
            parsedValue == null -> "Enter a valid number greater than 0."
            selectedType == DiscountTypes.PERCENT && parsedValue > BigDecimal("100") ->
                "Percentage cannot exceed 100%."
            selectedType == DiscountTypes.AMOUNT && parsedValue > baseAmount ->
                "Cannot exceed ${MoneyMath.formatAmount(baseAmount, currencySymbol)}."
            else -> null
        }
    }

    val previewDiscountAmt = remember(selectedType, parsedValue, baseAmount, errorText) {
        if (parsedValue == null || errorText != null) MoneyMath.ZERO
        else MoneyMath.calculateDiscountAmount(baseAmount, selectedType, parsedValue)
    }
    val previewFinalAmt = remember(baseAmount, previewDiscountAmt) {
        baseAmount.subtract(previewDiscountAmt).max(MoneyMath.ZERO)
    }

    val amountLabel = currencySymbol.ifBlank { "Amt" }
    val presets = remember(selectedType) {
        if (selectedType == DiscountTypes.PERCENT) {
            listOf("5", "10", "15", "20", "25", "50")
        } else {
            listOf("5", "10", "20", "50", "100")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.LocalOffer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.headlineSmall)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Bold % vs ₹ toggle buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val isPct = selectedType == DiscountTypes.PERCENT
                    Surface(
                        onClick = {
                            if (!isPct) {
                                selectedType = DiscountTypes.PERCENT
                                valueText = ""
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isPct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = if (isPct) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(
                            1.dp,
                            if (isPct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("discount_type_percent_button")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Percent, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Percent (%)", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    val isAmt = selectedType == DiscountTypes.AMOUNT
                    Surface(
                        onClick = {
                            if (!isAmt) {
                                selectedType = DiscountTypes.AMOUNT
                                valueText = ""
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isAmt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = if (isAmt) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(
                            1.dp,
                            if (isAmt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("discount_type_amount_button")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = amountLabel,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Money", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // Quick 1-tap preset chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presets.forEach { preset ->
                        val presetNum = preset.toBigDecimalOrNull() ?: BigDecimal.ZERO
                        val exceedsBase = selectedType == DiscountTypes.AMOUNT && presetNum > baseAmount
                        val chipLabel = if (selectedType == DiscountTypes.PERCENT) "$preset%" else "${currencySymbol}$preset"
                        FilterChip(
                            selected = valueText == preset,
                            enabled = !exceedsBase,
                            onClick = { valueText = preset },
                            label = { Text(chipLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier.testTag("discount_preset_$preset")
                        )
                    }
                }

                // Custom input field
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it },
                    label = {
                        Text(
                            if (selectedType == DiscountTypes.PERCENT) "Discount percentage (%)"
                            else "Discount amount ($amountLabel)"
                        )
                    },
                    placeholder = { Text(if (selectedType == DiscountTypes.PERCENT) "e.g. 10" else "e.g. 20") },
                    isError = errorText != null,
                    supportingText = errorText?.let { err -> { Text(err) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("discount_value_input")
                )

                // Live Preview Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Original", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(MoneyMath.formatAmount(baseAmount, currencySymbol), style = MaterialTheme.typography.bodySmall)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Discount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                            Text(
                                text = "-${MoneyMath.formatAmount(previewDiscountAmt, currencySymbol)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Final Price", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = MoneyMath.formatAmount(previewFinalAmt, currencySymbol),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(selectedType, valueText) },
                enabled = parsedValue != null && errorText == null,
                modifier = Modifier.testTag("discount_apply_button")
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (hasInitial) {
                    TextButton(
                        onClick = onRemove,
                        modifier = Modifier.testTag("discount_remove_button")
                    ) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
