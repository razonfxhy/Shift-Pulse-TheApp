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
    availableBalanceCents: Long,
    todayEarnedCents: Long,
    onDismiss: () -> Unit,
    onConfirm: (type: String, amountCents: Long, occurredAtMillis: Long, note: String) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    var type by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.type ?: VaultTransaction.TYPE_DEPOSIT)
    }
    var amountText by remember(editingTransaction) {
        mutableStateOf(
            if (editingTransaction != null) Formatters.formatInputAmount(editingTransaction.amountCents)
            else ""
        )
    }
    var occurredAtMillis by remember(editingTransaction) {
        mutableLongStateOf(editingTransaction?.occurredAtMillis ?: System.currentTimeMillis())
    }
    var note by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.note ?: "")
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val maxDisbursableCents = remember(availableBalanceCents, editingTransaction) {
        val editingDisbursementCredit = if (editingTransaction?.isDisbursementEntry() == true) {
            editingTransaction.amountCents
        } else {
            0L
        }
        (availableBalanceCents + editingDisbursementCredit).coerceAtLeast(0L)
    }

    val quickNotes = remember(type) {
        if (type == VaultTransaction.TYPE_DEPOSIT) {
            listOf("End of day savings", "Cash reserve", "bKash savings", "Foodi payout")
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
                    type == VaultTransaction.TYPE_DEPOSIT -> "Store Daily Reserve"
                    else -> "Disburse from Reserve"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        label = { Text("Store Amount") },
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

                if (type == VaultTransaction.TYPE_DISBURSEMENT) {
                    Surface(
                        color = semanticColors.cardElevated,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Available to disburse",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Formatters.formatCents(maxDisbursableCents),
                                style = TabularSmallStyle,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.basePay
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorText = null
                    },
                    label = { Text("Amount (৳)") },
                    placeholder = { Text("e.g., 850") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_dialog_amount_input")
                )

                if (type == VaultTransaction.TYPE_DEPOSIT && todayEarnedCents > 0L) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SuggestionChip(
                            onClick = {
                                amountText = Formatters.formatInputAmount(todayEarnedCents)
                                errorText = null
                            },
                            label = { Text("Today's earned (${Formatters.formatCents(todayEarnedCents)})") },
                            modifier = Modifier.testTag("vault_dialog_fill_today")
                        )
                    }
                } else if (type == VaultTransaction.TYPE_DISBURSEMENT && maxDisbursableCents > 0L) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.25 to "25%", 0.50 to "50%", 1.0 to "All").forEach { (ratio, label) ->
                            val candidate = (maxDisbursableCents * ratio).roundToLong().coerceAtLeast(1L)
                            SuggestionChip(
                                onClick = {
                                    amountText = Formatters.formatInputAmount(candidate)
                                    errorText = null
                                },
                                label = { Text("$label (${Formatters.formatCents(candidate)})") }
                            )
                        }
                    }
                }

                DateTimePickerRow(
                    label = "Date & Time",
                    millis = occurredAtMillis,
                    onMillisChange = { occurredAtMillis = it },
                    testTagPrefix = "vault_entry"
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 200) note = it },
                    label = { Text("Note (optional)") },
                    placeholder = {
                        Text(
                            if (type == VaultTransaction.TYPE_DEPOSIT) "End of day reserve"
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
                    val cents = Formatters.parseDollarsToCents(amountText)
                    if (cents == null || cents <= 0L) {
                        errorText = "Enter an amount greater than ৳0."
                        return@Button
                    }
                    if (cents > 100_000_000L) {
                        errorText = "Amount exceeds maximum allowed limit."
                        return@Button
                    }
                    if (type == VaultTransaction.TYPE_DISBURSEMENT && cents > maxDisbursableCents) {
                        errorText = "Cannot disburse more than ${Formatters.formatCents(maxDisbursableCents)} available."
                        return@Button
                    }
                    onConfirm(type, cents, occurredAtMillis, note.trim())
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
    availableBalanceCents: Long,
    onDismiss: () -> Unit,
    onConfirm: (amountCents: Long, occurredAtMillis: Long, note: String) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    var amountText by remember(availableBalanceCents) {
        mutableStateOf(
            if (availableBalanceCents > 0L) Formatters.formatInputAmount(availableBalanceCents) else ""
        )
    }
    var occurredAtMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val quickNotes = remember {
        listOf("Lump-sum withdrawal", "bKash cashout", "Bank transfer", "Family / Expenses")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Disburse Stored Reserve") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = semanticColors.basePay.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "AVAILABLE STORED BALANCE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = Formatters.formatCents(availableBalanceCents),
                            style = TabularMetricStyle,
                            fontWeight = FontWeight.Bold,
                            color = semanticColors.basePay
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorText = null
                    },
                    label = { Text("Disburse Amount (৳)") },
                    placeholder = { Text("e.g., 3000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("disburse_amount_input")
                )

                if (availableBalanceCents > 0L) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.25 to "25%", 0.50 to "50%", 1.0 to "All").forEach { (ratio, label) ->
                            val candidate = (availableBalanceCents * ratio).roundToLong().coerceAtLeast(1L)
                            SuggestionChip(
                                onClick = {
                                    amountText = Formatters.formatInputAmount(candidate)
                                    errorText = null
                                },
                                label = { Text("$label • ${Formatters.formatCents(candidate)}") },
                                modifier = Modifier.testTag("disburse_pct_${label.lowercase()}")
                            )
                        }
                    }
                }

                DateTimePickerRow(
                    label = "Disbursement Date & Time",
                    millis = occurredAtMillis,
                    onMillisChange = { occurredAtMillis = it },
                    testTagPrefix = "disburse_vault"
                )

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
                        errorText = "Enter a valid amount greater than ৳0."
                        return@Button
                    }
                    if (cents > availableBalanceCents) {
                        errorText = "Insufficient reserve balance (${Formatters.formatCents(availableBalanceCents)} available)."
                        return@Button
                    }
                    onConfirm(cents, occurredAtMillis, note.trim())
                },
                enabled = availableBalanceCents > 0L,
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
                                text = Formatters.formatCents(vaultSummary.currentBalanceCents),
                                style = TabularSmallStyle,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.basePay
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Total Stored", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = Formatters.formatCents(vaultSummary.totalStoredCents),
                                style = TabularSmallStyle,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Disbursed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = Formatters.formatCents(vaultSummary.totalDisbursedCents),
                                style = TabularSmallStyle,
                                color = semanticColors.tipGold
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
                            text = "No stored or disbursed entries yet. Log your end-of-day reserve to start building your lump-sum savings.",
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
                            val accent = if (isDeposit) semanticColors.basePay else semanticColors.tipGold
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
                                            text = "${if (isDeposit) "+" else "-"}${Formatters.formatCents(tx.amountCents)}",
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
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("vault_edit_${tx.id}")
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
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("vault_delete_${tx.id}")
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
                    "Remove this $action entry of ${Formatters.formatCents(target.amountCents)} from ${Formatters.formatDateTime(target.occurredAtMillis)}? Your stored balance will recalculate immediately."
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
