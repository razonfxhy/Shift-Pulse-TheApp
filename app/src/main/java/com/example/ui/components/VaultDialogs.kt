package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Formatters
import com.example.model.LentRecord
import com.example.model.MetricsCalculator
import com.example.model.SettlementWindowCandidate
import com.example.model.VaultSummary
import com.example.model.VaultTransaction
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularMetricStyle
import com.example.ui.theme.TabularSmallStyle
import kotlin.math.roundToLong

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StoreOrEditVaultDialog(
    editingTransaction: VaultTransaction?,
    allTransactions: List<VaultTransaction>,
    lentRecords: List<LentRecord>,
    settlementCandidates: List<SettlementWindowCandidate>,
    todayEarnedCents: Long,
    onDismiss: () -> Unit,
    onConfirm: (
        type: String,
        amountCents: Long,
        occurredAtMillis: Long,
        note: String,
        grossAmountCents: Long,
        expenseAmountCents: Long,
        expenseSummary: String,
        settledForDayKey: String
    ) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    var type by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.type ?: VaultTransaction.TYPE_DEPOSIT)
    }

    val initialGrossText = remember(editingTransaction) {
        if (editingTransaction == null) {
            ""
        } else if (editingTransaction.isDepositEntry()) {
            val gross = if (editingTransaction.grossAmountCents > 0L) {
                editingTransaction.grossAmountCents
            } else {
                editingTransaction.amountCents + editingTransaction.expenseAmountCents.coerceAtLeast(0L)
            }
            Formatters.formatInputAmount(gross)
        } else {
            Formatters.formatInputAmount(editingTransaction.amountCents)
        }
    }

    var amountText by remember(editingTransaction) { mutableStateOf(initialGrossText) }
    var expenseText by remember(editingTransaction) {
        mutableStateOf(
            if (editingTransaction != null && editingTransaction.expenseAmountCents > 0L) {
                Formatters.formatInputAmount(editingTransaction.expenseAmountCents)
            } else {
                ""
            }
        )
    }
    var expenseSummary by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.expenseSummary ?: "")
    }
    var selectedDayKey by remember(editingTransaction, settlementCandidates) {
        mutableStateOf(
            editingTransaction?.settledForDayKey
                ?: if (MetricsCalculator.isMorningSettlementHours(System.currentTimeMillis())) {
                    settlementCandidates.firstOrNull()?.dayKey ?: ""
                } else {
                    settlementCandidates.lastOrNull()?.dayKey ?: ""
                }
        )
    }
    var occurredAtMillis by remember(editingTransaction) {
        mutableLongStateOf(editingTransaction?.occurredAtMillis ?: System.currentTimeMillis())
    }
    var note by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.note ?: "")
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val snapshotAtTime = remember(allTransactions, lentRecords, occurredAtMillis, editingTransaction) {
        MetricsCalculator.computeReserveAvailableAt(
            transactions = allTransactions,
            lentRecords = lentRecords,
            targetTimeMillis = occurredAtMillis,
            excludingTransactionId = editingTransaction?.id
        )
    }
    val maxDisbursableCents = snapshotAtTime.availableCashCents.coerceAtLeast(0L)

    val parsedPrimaryCents = Formatters.parseDollarsToCents(amountText)
    val parsedExpenseCents = Formatters.parseDollarsToCents(expenseText)
    val netDepositPreviewCents = if (type == VaultTransaction.TYPE_DEPOSIT && parsedPrimaryCents != null && parsedExpenseCents != null) {
        parsedPrimaryCents - parsedExpenseCents
    } else {
        null
    }

    val quickNotes = remember(type) {
        if (type == VaultTransaction.TYPE_DEPOSIT) {
            listOf("Morning cash settlement", "End of day savings", "Cash reserve", "bKash savings")
        } else {
            listOf("Lump-sum withdrawal", "bKash cashout", "Bank transfer", "Family / Expenses")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when {
                    editingTransaction != null -> "Edit Reserve Entry"
                    type == VaultTransaction.TYPE_DEPOSIT -> "Settle & Store Cash"
                    else -> "Disburse from Reserve"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = type == VaultTransaction.TYPE_DEPOSIT,
                        onClick = {
                            type = VaultTransaction.TYPE_DEPOSIT
                            errorText = null
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Store Cash") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vault_dialog_type_deposit")
                    )
                    FilterChip(
                        selected = type == VaultTransaction.TYPE_DISBURSEMENT,
                        onClick = {
                            type = VaultTransaction.TYPE_DISBURSEMENT
                            errorText = null
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Disburse") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vault_dialog_type_disburse")
                    )
                }

                DateTimePickerRow(
                    label = if (type == VaultTransaction.TYPE_DISBURSEMENT) "Disbursed Date & Time" else "Entry Date & Time",
                    millis = occurredAtMillis,
                    onMillisChange = {
                        occurredAtMillis = it
                        errorText = null
                    },
                    testTagPrefix = "vault_entry"
                )

                if (type == VaultTransaction.TYPE_DISBURSEMENT) {
                    PreDisbursementBreakdownCard(
                        occurredAtMillis = occurredAtMillis,
                        storedUpToTimeCents = snapshotAtTime.storedUpToTimeCents,
                        disbursedUpToTimeCents = snapshotAtTime.disbursedUpToTimeCents,
                        pendingLentAtTimeCents = snapshotAtTime.pendingLentAtTimeCents,
                        availableCashCents = snapshotAtTime.availableCashCents,
                        typedDisburseCents = parsedPrimaryCents?.takeIf { it > 0L }
                    )
                } else if (settlementCandidates.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Work Day Settling For",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            settlementCandidates.distinctBy { it.dayKey }.forEach { candidate ->
                                val selected = selectedDayKey == candidate.dayKey
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedDayKey = if (selected) "" else candidate.dayKey
                                    },
                                    label = {
                                        val suffix = if (candidate.appEarningsCents > 0L) {
                                            " (${Formatters.formatTk(candidate.appEarningsCents)})"
                                        } else {
                                            ""
                                        }
                                        Text("${candidate.dayKey}$suffix")
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorText = null
                    },
                    label = {
                        Text(
                            if (type == VaultTransaction.TYPE_DEPOSIT) "Total Cash / Day Earning (TK)"
                            else "Disburse Amount (TK)"
                        )
                    },
                    placeholder = { Text("e.g., 1450") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_dialog_amount_input")
                )

                if (type == VaultTransaction.TYPE_DEPOSIT) {
                    val matchedCandidate = settlementCandidates.firstOrNull { it.dayKey == selectedDayKey }
                    val suggestedFillCents = matchedCandidate?.appEarningsCents?.takeIf { it > 0L } ?: todayEarnedCents
                    if (suggestedFillCents > 0L) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SuggestionChip(
                                onClick = {
                                    amountText = Formatters.formatInputAmount(suggestedFillCents)
                                    errorText = null
                                },
                                label = {
                                    Text("Use App Earned (${Formatters.formatTk(suggestedFillCents)})")
                                },
                                modifier = Modifier.testTag("vault_dialog_fill_today")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = expenseText,
                        onValueChange = {
                            expenseText = it
                            errorText = null
                        },
                        label = { Text("Deduct Expenses (TK, optional)") },
                        placeholder = { Text("e.g., 250 (Fuel, Food, etc.)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_dialog_expense_input")
                    )

                    if (expenseText.isNotBlank()) {
                        OutlinedTextField(
                            value = expenseSummary,
                            onValueChange = { if (it.length <= 200) expenseSummary = it },
                            label = { Text("Expense Details (optional)") },
                            placeholder = { Text("e.g., Fuel TK 150, Food TK 100") },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vault_dialog_expense_summary_input")
                        )
                    }

                    if (netDepositPreviewCents != null && parsedPrimaryCents != null && parsedPrimaryCents > 0L) {
                        Surface(
                            color = if (netDepositPreviewCents > 0L) semanticColors.emeraldSoft else semanticColors.alertRedSoft,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if ((parsedExpenseCents ?: 0L) > 0L) {
                                        "Cash ${Formatters.formatTk(parsedPrimaryCents)} − Exp ${Formatters.formatTk(parsedExpenseCents ?: 0L)}"
                                    } else {
                                        "Net to Store"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = Formatters.formatTk(netDepositPreviewCents),
                                    style = TabularSmallStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = if (netDepositPreviewCents > 0L) semanticColors.basePay else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                } else if (maxDisbursableCents > 0L) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.25 to "25%", 0.50 to "50%", 1.0 to "All").forEach { (ratio, label) ->
                            val candidate = (maxDisbursableCents * ratio).roundToLong().coerceAtLeast(1L)
                            SuggestionChip(
                                onClick = {
                                    amountText = Formatters.formatInputAmount(candidate)
                                    errorText = null
                                },
                                label = { Text("$label (${Formatters.formatTk(candidate)})") }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 200) note = it },
                    label = { Text("Note (optional)") },
                    placeholder = {
                        Text(
                            if (type == VaultTransaction.TYPE_DEPOSIT) "Morning settlement / Cash reserve"
                            else "Where you disbursed it"
                        )
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_dialog_note_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickNotes.forEach { presetNote ->
                        SuggestionChip(
                            onClick = { note = presetNote },
                            label = { Text(presetNote) }
                        )
                    }
                }

                errorText?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val primaryCents = Formatters.parseDollarsToCents(amountText)
                    if (primaryCents == null || primaryCents <= 0L) {
                        errorText = "Enter an amount greater than TK 0."
                        return@Button
                    }
                    if (primaryCents > 100_000_000L) {
                        errorText = "Amount exceeds maximum allowed limit."
                        return@Button
                    }

                    if (type == VaultTransaction.TYPE_DEPOSIT) {
                        val expCents = Formatters.parseDollarsToCents(expenseText)
                        if (expCents == null || expCents < 0L) {
                            errorText = "Enter a valid expense amount."
                            return@Button
                        }
                        val netCents = primaryCents - expCents
                        if (netCents <= 0L) {
                            errorText = "Net stored amount after expenses must be greater than TK 0."
                            return@Button
                        }
                        onConfirm(
                            type,
                            netCents,
                            occurredAtMillis,
                            note.trim(),
                            if (expCents > 0L) primaryCents else 0L,
                            expCents,
                            if (expCents > 0L) expenseSummary.trim() else "",
                            selectedDayKey.trim()
                        )
                    } else {
                        if (primaryCents > maxDisbursableCents) {
                            errorText = "Only ${Formatters.formatTk(maxDisbursableCents)} was available before ${Formatters.formatDateTime(occurredAtMillis)}."
                            return@Button
                        }
                        onConfirm(type, primaryCents, occurredAtMillis, note.trim(), 0L, 0L, "", "")
                    }
                },
                modifier = Modifier.testTag("vault_dialog_confirm_btn")
            ) {
                Text(if (editingTransaction != null) "Save" else if (type == VaultTransaction.TYPE_DEPOSIT) "Store" else "Disburse")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DisburseVaultDialog(
    allTransactions: List<VaultTransaction>,
    lentRecords: List<LentRecord>,
    onDismiss: () -> Unit,
    onConfirm: (amountCents: Long, occurredAtMillis: Long, note: String) -> Unit
) {
    var occurredAtMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val snapshotAtTime = remember(allTransactions, lentRecords, occurredAtMillis) {
        MetricsCalculator.computeReserveAvailableAt(
            transactions = allTransactions,
            lentRecords = lentRecords,
            targetTimeMillis = occurredAtMillis
        )
    }
    val maxDisbursableAtTime = snapshotAtTime.availableCashCents.coerceAtLeast(0L)

    var amountText by remember {
        mutableStateOf(
            if (maxDisbursableAtTime > 0L) Formatters.formatInputAmount(maxDisbursableAtTime) else ""
        )
    }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val quickNotes = remember {
        listOf("Lump-sum withdrawal", "bKash cashout", "Bank transfer", "Family / Expenses")
    }

    val typedCents = Formatters.parseDollarsToCents(amountText)?.takeIf { it > 0L }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Disburse from Reserve") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DateTimePickerRow(
                    label = "Disbursement Date & Time",
                    millis = occurredAtMillis,
                    onMillisChange = { newMs ->
                        occurredAtMillis = newMs
                        errorText = null
                    },
                    testTagPrefix = "disburse_vault"
                )

                PreDisbursementBreakdownCard(
                    occurredAtMillis = occurredAtMillis,
                    storedUpToTimeCents = snapshotAtTime.storedUpToTimeCents,
                    disbursedUpToTimeCents = snapshotAtTime.disbursedUpToTimeCents,
                    pendingLentAtTimeCents = snapshotAtTime.pendingLentAtTimeCents,
                    availableCashCents = snapshotAtTime.availableCashCents,
                    typedDisburseCents = typedCents
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorText = null
                    },
                    label = { Text("Disburse Amount (TK)") },
                    placeholder = { Text("e.g., 3000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("disburse_amount_input")
                )

                if (maxDisbursableAtTime > 0L) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.25 to "25%", 0.50 to "50%", 1.0 to "All").forEach { (ratio, label) ->
                            val candidate = (maxDisbursableAtTime * ratio).roundToLong().coerceAtLeast(1L)
                            SuggestionChip(
                                onClick = {
                                    amountText = Formatters.formatInputAmount(candidate)
                                    errorText = null
                                },
                                label = { Text("$label • ${Formatters.formatTk(candidate)}") },
                                modifier = Modifier.testTag("disburse_pct_${label.lowercase()}")
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 200) note = it },
                    label = { Text("Note (optional)") },
                    placeholder = { Text("e.g., Bank transfer / Cashout") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("disburse_note_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickNotes.forEach { preset ->
                        SuggestionChip(
                            onClick = { note = preset },
                            label = { Text(preset) }
                        )
                    }
                }

                errorText?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cents = Formatters.parseDollarsToCents(amountText)
                    if (cents == null || cents <= 0L) {
                        errorText = "Enter a valid amount greater than TK 0."
                        return@Button
                    }
                    if (cents > maxDisbursableAtTime) {
                        errorText = "Insufficient cash reserve before ${Formatters.formatDateTime(occurredAtMillis)} (${Formatters.formatTk(maxDisbursableAtTime)} available)."
                        return@Button
                    }
                    onConfirm(cents, occurredAtMillis, note.trim())
                },
                enabled = maxDisbursableAtTime > 0L,
                modifier = Modifier.testTag("disburse_confirm_btn")
            ) {
                Text("Disburse")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PreDisbursementBreakdownCard(
    occurredAtMillis: Long,
    storedUpToTimeCents: Long,
    disbursedUpToTimeCents: Long,
    pendingLentAtTimeCents: Long,
    availableCashCents: Long,
    typedDisburseCents: Long?
) {
    val semanticColors = LocalShiftPulseColors.current
    Surface(
        color = semanticColors.cardElevated,
        border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "CASH RESERVES BEFORE ${Formatters.formatDateTime(occurredAtMillis).uppercase()}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            BreakdownMiniRow(
                label = "Stored up to this time",
                value = Formatters.formatTk(storedUpToTimeCents),
                valueColor = MaterialTheme.colorScheme.onSurface
            )
            if (disbursedUpToTimeCents > 0L) {
                BreakdownMiniRow(
                    label = "Earlier disbursements",
                    value = "-${Formatters.formatTk(disbursedUpToTimeCents)}",
                    valueColor = MaterialTheme.colorScheme.primary
                )
            }
            if (pendingLentAtTimeCents > 0L) {
                BreakdownMiniRow(
                    label = "Pending lent at time",
                    value = "-${Formatters.formatTk(pendingLentAtTimeCents)}",
                    valueColor = MaterialTheme.colorScheme.error
                )
            }
            HorizontalDivider(color = semanticColors.subtleBorder.copy(alpha = 0.6f))
            BreakdownMiniRow(
                label = "Available before disburse",
                value = Formatters.formatTk(availableCashCents),
                valueColor = if (availableCashCents > 0L) semanticColors.basePay else MaterialTheme.colorScheme.error,
                bold = true
            )
            if (typedDisburseCents != null) {
                val after = availableCashCents - typedDisburseCents
                BreakdownMiniRow(
                    label = "Remaining from before",
                    value = Formatters.formatTk(after),
                    valueColor = if (after >= 0L) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                    bold = true
                )
            }
        }
    }
}

@Composable
private fun BreakdownMiniRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = TabularSmallStyle,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

@Composable
fun VaultLedgerDialog(
    vaultSummary: VaultSummary,
    onDismiss: () -> Unit,
    onAddClick: () -> Unit,
    onEditTransaction: (VaultTransaction) -> Unit,
    onDeleteTransaction: (VaultTransaction) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    var pendingDeleteTarget by remember { mutableStateOf<VaultTransaction?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Reserve Ledger")
                TextButton(
                    onClick = onAddClick,
                    modifier = Modifier.testTag("vault_ledger_add_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Entry")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = semanticColors.cardElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Available", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = Formatters.formatTk(vaultSummary.currentBalanceCents),
                                style = TabularSmallStyle,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.basePay
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Pending Lent", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = if (vaultSummary.pendingLentCents > 0L) "-${Formatters.formatTk(vaultSummary.pendingLentCents)}" else "TK 0",
                                style = TabularSmallStyle,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Disbursed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = Formatters.formatTk(vaultSummary.totalDisbursedCents),
                                style = TabularSmallStyle,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (vaultSummary.transactions.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No stored or disbursed entries yet. Settle your daily cash after subtracting expenses to build your reserve.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            items = vaultSummary.transactions,
                            key = { it.id }
                        ) { tx ->
                            val isDeposit = tx.isDepositEntry()
                            val accent = if (isDeposit) semanticColors.basePay else MaterialTheme.colorScheme.primary
                            Surface(
                                color = semanticColors.cardElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        color = accent.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isDeposit) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier
                                                .padding(8.dp)
                                                .size(16.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${if (isDeposit) "+" else "-"}${Formatters.formatTk(tx.amountCents)}",
                                            style = TabularSmallStyle,
                                            fontWeight = FontWeight.Bold,
                                            color = accent
                                        )
                                        Text(
                                            text = tx.note.ifBlank { if (isDeposit) "Daily reserve" else "Disbursement" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = Formatters.formatDateTime(tx.occurredAtMillis),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { onEditTransaction(tx) },
                                        modifier = Modifier.testTag("vault_edit_${tx.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = stringResource(R.string.cd_edit_item),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteTarget = tx },
                                        modifier = Modifier.testTag("vault_delete_${tx.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.cd_delete_item),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )

    pendingDeleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTarget = null },
            title = { Text("Delete Reserve Entry?") },
            text = {
                val action = if (target.isDepositEntry()) "stored" else "disbursed"
                Text(
                    "Remove this $action entry of ${Formatters.formatTk(target.amountCents)} from ${Formatters.formatDateTime(target.occurredAtMillis)}? Your stored balance will recalculate immediately."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteTarget = null
                        onDeleteTransaction(target)
                    },
                    modifier = Modifier.testTag("vault_confirm_delete_btn")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingDeleteTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
