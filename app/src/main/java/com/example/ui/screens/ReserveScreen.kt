package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.Formatters
import com.example.model.VaultTransaction
import com.example.ui.components.EmptyShiftCard
import com.example.ui.components.FoodiSectionDivider
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularHeroNumberStyle
import com.example.ui.theme.TabularSmallStyle
import com.example.viewmodel.ShiftPulseDashboardData
import kotlinx.coroutines.launch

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
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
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

    val retainedFraction = remember(vault.currentBalanceCents, vault.totalStoredCents) {
        if (vault.totalStoredCents <= 0L) 0f
        else (vault.currentBalanceCents.toFloat() / vault.totalStoredCents.toFloat()).coerceIn(0f, 1f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(bottom = 14.dp)
        ) {
            // 1. Overlapping Foodi Burnt-Orange Gradient Header + Floating White Balance Card (Screenshot 3)
            item(key = "wallet_hero_header", contentType = "hero_card") {
                val primaryColor = MaterialTheme.colorScheme.primary
                val headerBrush = remember(semanticColors.headerOrangeDeep, primaryColor) {
                    Brush.verticalGradient(
                        colors = listOf(
                            semanticColors.headerOrangeDeep,
                            primaryColor
                        )
                    )
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
                            .background(headerBrush)
                    )

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                        border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp)
                                .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Current Stored Balance",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                AnimatedVisibility(visible = vault.todayStoredCents > 0L) {
                                    Surface(
                                        color = semanticColors.emeraldSoft,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "Today +${Formatters.formatTk(vault.todayStoredCents)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = semanticColors.basePay,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = Formatters.formatTk(vault.currentBalanceCents),
                                style = TabularHeroNumberStyle.copy(fontSize = 34.sp),
                                color = if (vault.currentBalanceCents > 0L) {
                                    semanticColors.basePay
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.testTag("vault_available_balance")
                            )

                            LinearProgressIndicator(
                                progress = { retainedFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = semanticColors.subtleBorder
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Stored ${Formatters.formatTk(vault.totalStoredCents)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Disbursed ${Formatters.formatTk(vault.totalDisbursedCents)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            QuickWalletActionArea(
                                todayEarnedCents = data.todayEarnedCents,
                                canDisburse = vault.currentBalanceCents > 0L,
                                onQuickStoreVault = onQuickStoreVault,
                                onOpenStoreVaultDialog = onOpenStoreVaultDialog,
                                onOpenDisburseVaultDialog = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onOpenDisburseVaultDialog()
                                }
                            )
                        }
                    }
                }
            }

            // 2. Two Muted Gray Summary Cards Side-by-Side (Exact Screenshot 3 Row Below Hero Card)
            item(key = "wallet_kpi_cards", contentType = "kpi_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FoodiWalletStatCard(
                        icon = Icons.Rounded.TrendingUp,
                        subtitle = "Total Stored (${vault.depositCount})",
                        value = Formatters.formatTk(vault.totalStoredCents),
                        onClick = {
                            activeFilter = ReserveFilter.STORED
                            scope.launch { listState.animateScrollToItem(3) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FoodiWalletStatCard(
                        icon = Icons.Rounded.History,
                        subtitle = if (vault.transactions.isNotEmpty()) {
                            "Disbursed (${vault.disbursementCount})"
                        } else {
                            "No activity yet"
                        },
                        value = "Transactions",
                        onClick = {
                            activeFilter = ReserveFilter.ALL
                            scope.launch { listState.animateScrollToItem(3) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "band_1", contentType = "band") {
                Spacer(modifier = Modifier.height(4.dp))
                FoodiSectionDivider()
            }

            // 3. Reserve Ledger Header & Filters
            item(key = "reserve_ledger_header", contentType = "section_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Reserve Transactions (${filteredTransactions.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        OutlinedButton(
                            onClick = onOpenStoreVaultDialog,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, semanticColors.subtleBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(38.dp)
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
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        EmptyShiftCard(
                            title = if (vault.transactions.isEmpty()) {
                                "Start saving your daily earnings"
                            } else {
                                "No ${activeFilter.label.lowercase()} entries yet"
                            },
                            subtitle = if (vault.transactions.isEmpty()) {
                                "Store an amount after every shift or end of day and disburse all together whenever you need."
                            } else {
                                "Switch filter above or add a new entry."
                            },
                            actionLabel = "Store Daily Amount",
                            onAction = onOpenStoreVaultDialog
                        )
                    }
                }
            } else {
                items(
                    items = filteredTransactions,
                    key = { it.id },
                    contentType = { "vault_tx" }
                ) { tx ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        ReserveTransactionCard(
                            tx = tx,
                            onEdit = { onEditVaultTransaction(tx) },
                            onDelete = { pendingDeleteTarget = tx },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }

            item(key = "bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(76.dp))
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
                    "Remove this $action entry of ${Formatters.formatTk(target.amountCents)} from ${Formatters.formatDateTime(target.occurredAtMillis)}? Your available balance will recalculate automatically."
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
private fun QuickWalletActionArea(
    todayEarnedCents: Long,
    canDisburse: Boolean,
    onQuickStoreVault: (Long) -> Unit,
    onOpenStoreVaultDialog: () -> Unit,
    onOpenDisburseVaultDialog: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current
    var amountInput by rememberSaveable { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }

    fun submitQuickStore() {
        val cents = Formatters.parseDollarsToCents(amountInput)
        if (cents == null || cents <= 0L) {
            inputError = "Enter an amount > TK 0"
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

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = amountInput,
            onValueChange = {
                amountInput = it
                inputError = null
            },
            label = { Text("Store today's amount (TK)") },
            placeholder = { Text("e.g., 950") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { submitQuickStore() }),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("vault_quick_amount_input")
        )

        inputError?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (todayEarnedCents > 0L) {
                SuggestionChip(
                    onClick = {
                        amountInput = Formatters.formatInputAmount(todayEarnedCents)
                        inputError = null
                    },
                    label = { Text("Today: ${Formatters.formatTk(todayEarnedCents)}") },
                    modifier = Modifier.testTag("vault_fill_today_chip")
                )
            }
            listOf(500L to "TK 500", 1000L to "TK 1,000", 1500L to "TK 1,500").forEach { (amt, label) ->
                SuggestionChip(
                    onClick = {
                        amountInput = amt.toString()
                        inputError = null
                    },
                    label = { Text(label) }
                )
            }
        }

        Button(
            onClick = { submitQuickStore() },
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("vault_quick_store_button")
        ) {
            Text("Store to Reserve", fontWeight = FontWeight.Bold)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenStoreVaultDialog,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("vault_custom_store_button")
            ) {
                Text("Date & Note", maxLines = 1)
            }
            Button(
                onClick = onOpenDisburseVaultDialog,
                enabled = canDisburse,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LocalShiftPulseColors.current.peachSoft,
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("vault_disburse_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalanceWallet,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Disburse", maxLines = 1, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun FoodiWalletStatCard(
    icon: ImageVector,
    subtitle: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    Surface(
        color = semanticColors.cardElevated,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = CircleShape,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = CircleShape,
                    modifier = Modifier.size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                    }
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
    val accent = if (isDeposit) semanticColors.basePay else MaterialTheme.colorScheme.primary
    val iconBg = if (isDeposit) semanticColors.emeraldSoft else semanticColors.peachSoft

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semanticColors.subtleBorder),
        shape = RoundedCornerShape(14.dp),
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
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(iconBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isDeposit) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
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
                    .size(44.dp)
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
                    .size(44.dp)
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
