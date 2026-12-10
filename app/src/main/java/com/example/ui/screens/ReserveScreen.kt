package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Formatters
import com.example.model.VaultTransaction
import com.example.ui.components.EmptyShiftCard
import com.example.ui.components.KpiTile
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularHeroNumberStyle
import com.example.ui.theme.TabularSmallStyle
import com.example.viewmodel.ShiftPulseDashboardData

private enum class ReserveFilter(val label: String) {
    ALL("All"),
    STORED("Stored"),
    DISBURSED("Disbursed")
}

@Composable
fun ReserveScreen(
    data: ShiftPulseDashboardData,
    onQuickStoreVault: (amountCents: Long) -> Unit,
    onOpenStoreVaultDialog: () -> Unit,
    onOpenDisburseVaultDialog: () -> Unit,
    onEditVaultTransaction: (VaultTransaction) -> Unit,
    onDeleteVaultTransaction: (VaultTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val vault = data.vaultSummary
    var activeFilter by rememberSaveable { mutableStateOf(ReserveFilter.ALL) }
    var pendingDeleteTarget by remember { mutableStateOf<VaultTransaction?>(null) }

    val filteredTransactions = remember(vault.transactions, activeFilter) {
        when (activeFilter) {
            ReserveFilter.ALL -> vault.transactions
            ReserveFilter.STORED -> vault.transactions.filter { it.isDepositEntry() }
            ReserveFilter.DISBURSED -> vault.transactions.filter { it.isDisbursementEntry() }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "reserve_hero_card", contentType = "hero_card") {
                val surfaceColor = MaterialTheme.colorScheme.surface
                val heroBrush = remember(semanticColors.basePay, surfaceColor) {
                    Brush.linearGradient(
                        colors = listOf(
                            semanticColors.basePay.copy(alpha = 0.16f),
                            surfaceColor
                        )
                    )
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = surfaceColor),
                    border = BorderStroke(1.dp, semanticColors.basePay.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(heroBrush)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = semanticColors.basePay.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Savings,
                                        contentDescription = null,
                                        tint = semanticColors.basePay,
                                        modifier = Modifier
                                            .padding(8.dp)
                                            .size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "AVAILABLE STORED",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Commission & EOD Reserve",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            AnimatedVisibility(visible = vault.todayStoredCents > 0L) {
                                Surface(
                                    color = semanticColors.basePay.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "Today +${Formatters.formatCents(vault.todayStoredCents)}",
                                        style = TabularSmallStyle,
                                        color = semanticColors.basePay,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = Formatters.formatCents(vault.currentBalanceCents),
                            style = TabularHeroNumberStyle,
                            color = semanticColors.basePay,
                            modifier = Modifier.testTag("vault_available_balance")
                        )

                        Text(
                            text = "${vault.depositCount} deposits • ${vault.disbursementCount} disbursements",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "reserve_kpi_row", contentType = "kpi_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = "Total Stored",
                        value = Formatters.formatCents(vault.totalStoredCents),
                        accentColor = semanticColors.basePay,
                        subtitle = "${vault.depositCount} EOD saves",
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Total Disbursed",
                        value = Formatters.formatCents(vault.totalDisbursedCents),
                        accentColor = semanticColors.tipGold,
                        subtitle = "${vault.disbursementCount} cashouts",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "reserve_quick_store", contentType = "quick_store") {
                ReserveQuickStoreCard(
                    todayEarnedCents = data.todayEarnedCents,
                    canDisburse = vault.currentBalanceCents > 0L,
                    onQuickStoreVault = onQuickStoreVault,
                    onOpenStoreVaultDialog = onOpenStoreVaultDialog,
                    onOpenDisburseVaultDialog = onOpenDisburseVaultDialog
                )
            }

            item(key = "reserve_ledger_header", contentType = "section_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Reserve Ledger (${filteredTransactions.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        OutlinedButton(
                            onClick = onOpenStoreVaultDialog,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("reserve_add_entry_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Entry", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReserveFilter.entries.forEach { filter ->
                            val count = when (filter) {
                                ReserveFilter.ALL -> vault.transactions.size
                                ReserveFilter.STORED -> vault.depositCount
                                ReserveFilter.DISBURSED -> vault.disbursementCount
                            }
                            FilterChip(
                                selected = activeFilter == filter,
                                onClick = { activeFilter = filter },
                                label = { Text("${filter.label} ($count)") },
                                modifier = Modifier.testTag("reserve_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (filteredTransactions.isEmpty()) {
                item(key = "reserve_empty", contentType = "empty_card") {
                    EmptyShiftCard(
                        title = if (vault.transactions.isEmpty()) {
                            "Start building your lump-sum reserve"
                        } else {
                            "No ${activeFilter.label.lowercase()} entries yet"
                        },
                        subtitle = if (vault.transactions.isEmpty()) {
                            "Store an amount after every shift or day and withdraw everything together whenever you need."
                        } else {
                            "Switch filter above or add a new entry."
                        },
                        actionLabel = "Store Reserve Amount",
                        onAction = onOpenStoreVaultDialog
                    )
                }
            } else {
                items(
                    items = filteredTransactions,
                    key = { it.id },
                    contentType = { "vault_tx" }
                ) { tx ->
                    ReserveTransactionCard(
                        tx = tx,
                        onEdit = { onEditVaultTransaction(tx) },
                        onDelete = { pendingDeleteTarget = tx },
                        modifier = Modifier.animateItem()
                    )
                }
            }

            item(key = "bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }

    pendingDeleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTarget = null },
            title = { Text("Delete Reserve Entry?") },
            text = {
                val action = if (target.isDepositEntry()) "stored" else "disbursed"
                Text(
                    "Remove this $action entry of ${Formatters.formatCents(target.amountCents)} from ${Formatters.formatDateTime(target.occurredAtMillis)}? Your available reserve will recalculate automatically."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteTarget = null
                        onDeleteVaultTransaction(target)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReserveQuickStoreCard(
    todayEarnedCents: Long,
    canDisburse: Boolean,
    onQuickStoreVault: (Long) -> Unit,
    onOpenStoreVaultDialog: () -> Unit,
    onOpenDisburseVaultDialog: () -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current
    var amountInput by rememberSaveable { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }

    fun submitQuickStore() {
        val cents = Formatters.parseDollarsToCents(amountInput)
        if (cents == null || cents <= 0L) {
            inputError = "Enter an amount > ৳0"
            return
        }
        if (cents > 100_000_000L) {
            inputError = "Amount exceeds limit"
            return
        }
        inputError = null
        amountInput = ""
        focusManager.clearFocus()
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onQuickStoreVault(cents)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.75f)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Quick Daily Store",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        inputError = null
                    },
                    label = { Text("Store today's amount (৳)") },
                    placeholder = { Text("e.g., 950") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitQuickStore() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_quick_amount_input")
                )
                Button(
                    onClick = { submitQuickStore() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("vault_quick_store_button")
                ) {
                    Text("Store")
                }
            }

            inputError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (todayEarnedCents > 0L) {
                    SuggestionChip(
                        onClick = {
                            amountInput = Formatters.formatInputAmount(todayEarnedCents)
                            inputError = null
                        },
                        label = { Text("Today's Earned: ${Formatters.formatCents(todayEarnedCents)}") },
                        modifier = Modifier.testTag("vault_fill_today_chip")
                    )
                }
                listOf(500L to "৳500", 1000L to "৳1,000", 1500L to "৳1,500").forEach { (amt, label) ->
                    SuggestionChip(
                        onClick = {
                            amountInput = amt.toString()
                            inputError = null
                        },
                        label = { Text(label) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenStoreVaultDialog,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("vault_custom_store_button")
                ) {
                    Text("Date & Note", maxLines = 1)
                }
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onOpenDisburseVaultDialog()
                    },
                    enabled = canDisburse,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("vault_disburse_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Disburse", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ReserveTransactionCard(
    tx: VaultTransaction,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val isDeposit = tx.isDepositEntry()
    val accent = if (isDeposit) semanticColors.basePay else semanticColors.tipGold

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("vault_tx_${tx.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = if (isDeposit) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(18.dp)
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
                    text = tx.note.ifBlank { if (isDeposit) "End of day savings" else "Reserve disbursement" },
                    style = MaterialTheme.typography.bodyMedium,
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
                onClick = onEdit,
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
                onClick = onDelete,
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
