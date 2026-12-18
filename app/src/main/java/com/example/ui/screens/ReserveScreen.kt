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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.Formatters
import com.example.model.IncomeVsStoredComparison
import com.example.model.LentRecord
import com.example.model.SettlementWindowCandidate
import com.example.model.VaultLedgerEntryMeta
import com.example.model.VaultTransaction
import com.example.ui.components.EmptyShiftCard
import com.example.ui.components.FoodiSectionDivider
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularHeroNumberStyle
import com.example.ui.theme.TabularSmallStyle
import com.example.viewmodel.ShiftPulseDashboardData
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class WalletSectionTab(val label: String) {
    LEDGER("Reserve Ledger"),
    LENT("Money Lent")
}

private enum class ComparisonScope(val label: String) {
    TODAY("Today"),
    FILTER("Filter"),
    ALL_TIME("All Time")
}

private enum class ReserveFilter(val label: String) {
    ALL("All"),
    STORED("Stored"),
    DISBURSED("Disbursed")
}

private enum class LentFilter(val label: String) {
    OUTSTANDING("Pending"),
    OVERDUE("Overdue"),
    RETURNED("Returned"),
    ALL("All")
}

private enum class QuickStoreMode(val label: String) {
    SETTLE_DAY("Settle Day (Cash − Exp)"),
    QUICK_STORE("Quick Store")
}

@Composable
fun ReserveScreen(
    data: ShiftPulseDashboardData,
    onQuickStoreVault: (
        amountCents: Long,
        grossAmountCents: Long,
        expenseAmountCents: Long,
        expenseSummary: String,
        settledForDayKey: String,
        note: String
    ) -> Unit,
    onOpenStoreVaultDialog: () -> Unit,
    onOpenDisburseVaultDialog: () -> Unit,
    onEditVaultTransaction: (VaultTransaction) -> Unit,
    onDeleteVaultTransaction: (VaultTransaction) -> Unit,
    onOpenAddLentDialog: () -> Unit,
    onEditLentRecord: (LentRecord) -> Unit,
    onRepayLentRecord: (LentRecord) -> Unit,
    onDeleteLentRecord: (LentRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val vault = data.vaultSummary
    val lent = data.lentSummary
    val comparison = data.incomeVsStored
    val nowMillis = remember(lent.records.size, vault.transactions.size) { System.currentTimeMillis() }

    var activeSection by rememberSaveable { mutableStateOf(WalletSectionTab.LEDGER) }
    var comparisonScope by rememberSaveable { mutableStateOf(ComparisonScope.ALL_TIME) }
    var activeFilter by rememberSaveable { mutableStateOf(ReserveFilter.ALL) }
    var activeLentFilter by rememberSaveable { mutableStateOf(LentFilter.OUTSTANDING) }
    var pendingDeleteTarget by remember { mutableStateOf<VaultTransaction?>(null) }
    var pendingDeleteLentTarget by remember { mutableStateOf<LentRecord?>(null) }

    val filteredTransactions = remember(vault.transactions, activeFilter) {
        when (activeFilter) {
            ReserveFilter.ALL -> vault.transactions
            ReserveFilter.STORED -> vault.transactions.filter { it.isDepositEntry() }
            ReserveFilter.DISBURSED -> vault.transactions.filter { it.isDisbursementEntry() }
        }
    }

    val filteredLentRecords = remember(lent.records, activeLentFilter, nowMillis) {
        when (activeLentFilter) {
            LentFilter.OUTSTANDING -> lent.records.filter { !it.isReturnedEntry() }
            LentFilter.OVERDUE -> lent.records.filter { it.isOverdue(nowMillis) }
            LentFilter.RETURNED -> lent.records.filter { it.isReturnedEntry() }
            LentFilter.ALL -> lent.records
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
            // 1. Overlapping Foodi Burnt-Orange Gradient Header + Floating Balance & Morning Settle Card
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
                                .padding(16.dp)
                                .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (vault.pendingLentCents > 0L) {
                                        "Current Stored Cash (Net)"
                                    } else {
                                        "Current Stored Balance"
                                    },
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
                                color = when {
                                    vault.currentBalanceCents > 0L -> semanticColors.basePay
                                    vault.currentBalanceCents < 0L -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.testTag("vault_available_balance")
                            )

                            if (vault.pendingLentCents > 0L) {
                                Surface(
                                    color = semanticColors.peachSoft,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .clickable {
                                            activeSection = WalletSectionTab.LENT
                                            scope.launch { listState.animateScrollToItem(4) }
                                        }
                                        .testTag("vault_pending_lent_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Pending Lent: −${Formatters.formatTk(vault.pendingLentCents)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "(minused from stored)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            LinearProgressIndicator(
                                progress = { retainedFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = semanticColors.subtleBorder
                            )

                            // Clear reserve deduction breakdown
                            if (vault.totalStoredCents > 0L || vault.pendingLentCents > 0L || vault.lastDisbursementMillis != null) {
                                Surface(
                                    color = semanticColors.cardElevated,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        ComparisonBreakdownRow(
                                            label = "Reserve (Stored − Disbursed)",
                                            value = Formatters.formatTk(vault.reserveBeforeLentCents),
                                            valueColor = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (vault.pendingLentCents > 0L) {
                                            ComparisonBreakdownRow(
                                                label = "Minus Pending Lent (${lent.activeLoansCount})",
                                                value = "−${Formatters.formatTk(vault.pendingLentCents)}",
                                                valueColor = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (vault.lastDisbursementMillis != null) {
                                            HorizontalDivider(color = semanticColors.subtleBorder.copy(alpha = 0.6f))
                                            Text(
                                                text = "Last Disbursed (${Formatters.formatDateTime(vault.lastDisbursementMillis)}): Before ${Formatters.formatTk(vault.reserveBeforeLastDisbursementCents)} − ${Formatters.formatTk(vault.lastDisbursementAmountCents)} = ${Formatters.formatTk(vault.reserveRemainingFromBeforeDisbursementCents)} left" +
                                                    if (vault.storedAfterLastDisbursementCents > 0L) " (+${Formatters.formatTk(vault.storedAfterLastDisbursementCents)} added after)" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Stored ${Formatters.formatTk(vault.totalStoredCents)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (vault.totalExpensesDeductedCents > 0L) {
                                    Text(
                                        text = "Exp −${Formatters.formatTk(vault.totalExpensesDeductedCents)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "Out ${Formatters.formatTk(vault.totalDisbursedCents)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            QuickWalletActionArea(
                                todayEarnedCents = data.todayEarnedCents,
                                settlementCandidates = data.settlementCandidates,
                                isMorningSettlementWindow = data.isMorningSettlementWindow,
                                canDisburse = vault.currentBalanceCents > 0L || vault.reserveBeforeLentCents > 0L,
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

            // 2. Two Muted Gray Summary Cards Side-by-Side (Total Stored & Pending Lent)
            item(key = "wallet_kpi_cards", contentType = "kpi_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FoodiWalletStatCard(
                        icon = Icons.Rounded.TrendingUp,
                        subtitle = if (vault.totalExpensesDeductedCents > 0L) {
                            "Stored (${vault.depositCount}) · Exp −${Formatters.formatTk(vault.totalExpensesDeductedCents)}"
                        } else {
                            "Total Stored (${vault.depositCount})"
                        },
                        value = Formatters.formatTk(vault.totalStoredCents),
                        onClick = {
                            activeSection = WalletSectionTab.LEDGER
                            activeFilter = ReserveFilter.STORED
                            scope.launch { listState.animateScrollToItem(4) }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wallet_kpi_stored")
                    )
                    FoodiWalletStatCard(
                        icon = Icons.Rounded.Payments,
                        subtitle = when {
                            lent.overdueLoansCount > 0 -> "${lent.activeLoansCount} pending · ${lent.overdueLoansCount} overdue"
                            lent.activeLoansCount > 0 -> "${lent.activeLoansCount} pending · minused"
                            else -> "Tap to track lent cash"
                        },
                        value = if (lent.totalOutstandingCents > 0L) {
                            "−${Formatters.formatTk(lent.totalOutstandingCents)}"
                        } else {
                            "Lent Out"
                        },
                        onClick = {
                            activeSection = WalletSectionTab.LENT
                            scope.launch { listState.animateScrollToItem(4) }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wallet_kpi_lent")
                    )
                }
            }

            // 3. Income vs Stored Cash Comparison Card
            item(key = "income_vs_stored_card", contentType = "comparison_card") {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    IncomeVsStoredComparisonCard(
                        comparison = comparison,
                        selectedScope = comparisonScope,
                        onSelectScope = { comparisonScope = it }
                    )
                }
            }

            item(key = "band_1", contentType = "band") {
                Spacer(modifier = Modifier.height(6.dp))
                FoodiSectionDivider()
            }

            // 4. Segmented Tab Switcher: Reserve Ledger | Money Lent
            item(key = "wallet_section_switcher", contentType = "section_switcher") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = semanticColors.cardElevated,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            WalletSectionTab.entries.forEach { tab ->
                                val selected = activeSection == tab
                                val badgeSuffix = when (tab) {
                                    WalletSectionTab.LEDGER -> " (${vault.transactions.size})"
                                    WalletSectionTab.LENT -> if (lent.activeLoansCount > 0) " (${lent.activeLoansCount})" else ""
                                }
                                Surface(
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { activeSection = tab }
                                        .testTag("wallet_tab_${tab.name.lowercase()}")
                                ) {
                                    Text(
                                        text = "${tab.label}$badgeSuffix",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    if (activeSection == WalletSectionTab.LEDGER) {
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
                                    .height(40.dp)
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
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Money Lent (${filteredLentRecords.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "Minused from stored: −${Formatters.formatTk(lent.totalOutstandingCents)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (lent.overdueLoansCount > 0) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                            Button(
                                onClick = onOpenAddLentDialog,
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("lent_add_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Lend Money", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LentFilter.entries.forEach { filter ->
                                val count = when (filter) {
                                    LentFilter.OUTSTANDING -> lent.activeLoansCount
                                    LentFilter.OVERDUE -> lent.overdueLoansCount
                                    LentFilter.RETURNED -> lent.returnedLoansCount
                                    LentFilter.ALL -> lent.records.size
                                }
                                FilterChip(
                                    selected = activeLentFilter == filter,
                                    onClick = { activeLentFilter = filter },
                                    label = { Text("${filter.label} ($count)") },
                                    modifier = Modifier.testTag("lent_filter_${filter.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            // 5. Active Ledger Items
            if (activeSection == WalletSectionTab.LEDGER) {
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
                                    "Settle your daily cash at 4–8 AM after deducting fuel, food & other expenses to track your stored reserve."
                                } else {
                                    "Switch filter above or add a new entry."
                                },
                                actionLabel = "Settle & Store Cash",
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
                                ledgerMeta = vault.ledgerMetaByTxId[tx.id],
                                onEdit = { onEditVaultTransaction(tx) },
                                onDelete = { pendingDeleteTarget = tx },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            } else {
                if (filteredLentRecords.isEmpty()) {
                    item(key = "lent_empty", contentType = "empty_card") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            EmptyShiftCard(
                                title = if (lent.records.isEmpty()) {
                                    "No money lent tracked yet"
                                } else {
                                    "No ${activeLentFilter.label.lowercase()} loans"
                                },
                                subtitle = if (lent.records.isEmpty()) {
                                    "Record who you gave money to, when you gave it, and the return date. Pending loans automatically minus from Current Stored Cash."
                                } else {
                                    "Switch filter above or record a new loan."
                                },
                                actionLabel = "Lend Money",
                                onAction = onOpenAddLentDialog
                            )
                        }
                    }
                } else {
                    items(
                        items = filteredLentRecords,
                        key = { it.id },
                        contentType = { "lent_record" }
                    ) { record ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            LentRecordCard(
                                record = record,
                                nowMillis = nowMillis,
                                onGotBackClick = { onRepayLentRecord(record) },
                                onEdit = { onEditLentRecord(record) },
                                onDelete = { pendingDeleteLentTarget = record },
                                modifier = Modifier.animateItem()
                            )
                        }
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

    pendingDeleteLentTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteLentTarget = null },
            title = { Text("Delete Lent Record?") },
            text = {
                Text(
                    "Remove the record for ${target.borrowerName} (${Formatters.formatTk(target.amountCents)})?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteLentTarget = null
                        onDeleteLentRecord(target)
                    },
                    modifier = Modifier.testTag("lent_confirm_delete_btn")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingDeleteLentTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun IncomeVsStoredComparisonCard(
    comparison: IncomeVsStoredComparison,
    selectedScope: ComparisonScope,
    onSelectScope: (ComparisonScope) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current

    val incomeCents: Long
    val storedCents: Long
    val expensesCents: Long
    val scopeSubtitle: String
    val differenceCents: Long

    when (selectedScope) {
        ComparisonScope.TODAY -> {
            incomeCents = comparison.todayIncomeCents
            storedCents = comparison.todayStoredCents
            expensesCents = comparison.todayExpensesCents
            differenceCents = comparison.todayDifferenceCents
            scopeSubtitle = "Today's pay vs. stored & expenses"
        }
        ComparisonScope.FILTER -> {
            incomeCents = comparison.filteredIncomeCents
            storedCents = comparison.filteredStoredCents
            expensesCents = comparison.filteredExpensesCents
            differenceCents = comparison.filteredDifferenceCents
            scopeSubtitle = comparison.filterLabel.ifBlank { "Active time filter" }
        }
        ComparisonScope.ALL_TIME -> {
            incomeCents = comparison.lifetimeIncomeCents
            storedCents = comparison.lifetimeStoredCents
            expensesCents = comparison.lifetimeExpensesCents
            differenceCents = comparison.lifetimeIncomeVsAccountedDiffCents
            scopeSubtitle = "Lifetime earnings vs. stored, expenses & pending lent"
        }
    }

    val maxBarBase = maxOf(incomeCents, storedCents + expensesCents, comparison.currentCashHeldCents, 1L)
    val incomeFraction = (incomeCents.toFloat() / maxBarBase.toFloat()).coerceIn(0f, 1f)
    val storedFraction = (storedCents.toFloat() / maxBarBase.toFloat()).coerceIn(0f, 1f)

    val diffColor: Color
    val diffHeadline: String
    val diffExplanation: String

    when {
        differenceCents > 0L -> {
            diffColor = MaterialTheme.colorScheme.primary
            diffHeadline = "+${Formatters.formatTk(differenceCents)}"
            diffExplanation = if (expensesCents > 0L) "Unstored after expenses" else "Earning is higher than stored"
        }
        differenceCents < 0L -> {
            diffColor = semanticColors.basePay
            diffHeadline = Formatters.formatTk(abs(differenceCents))
            diffExplanation = "Stored + expenses exceed earnings"
        }
        else -> {
            diffColor = semanticColors.basePay
            diffHeadline = "TK 0"
            diffExplanation = "Earnings match accounted cash"
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semanticColors.subtleBorder),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("income_vs_stored_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = semanticColors.peachSoft,
                        shape = CircleShape,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CompareArrows,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Income vs. Stored & Cash",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = scopeSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ComparisonScope.entries.forEach { scopeOption ->
                    val isSelected = selectedScope == scopeOption
                    Surface(
                        color = if (isSelected) semanticColors.peachSoft else semanticColors.cardElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else semanticColors.subtleBorder
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectScope(scopeOption) }
                            .testTag("comparison_scope_${scopeOption.name.lowercase()}")
                    ) {
                        Text(
                            text = scopeOption.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 7.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = semanticColors.cardElevated,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Earned",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = Formatters.formatTk(incomeCents),
                            style = TabularSmallStyle,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        LinearProgressIndicator(
                            progress = { incomeFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = semanticColors.subtleBorder
                        )
                    }
                }

                Surface(
                    color = semanticColors.cardElevated,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (expensesCents > 0L) "Net Stored (Exp ${Formatters.formatTk(expensesCents)})" else "Stored",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = Formatters.formatTk(storedCents),
                            style = TabularSmallStyle,
                            fontWeight = FontWeight.Bold,
                            color = semanticColors.basePay
                        )
                        LinearProgressIndicator(
                            progress = { storedFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = semanticColors.basePay,
                            trackColor = semanticColors.subtleBorder
                        )
                    }
                }
            }

            Surface(
                color = if (differenceCents > 0L) semanticColors.peachSoft else semanticColors.emeraldSoft,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (expensesCents > 0L) "Difference (Earning − Stored − Exp)" else "Difference (Earning − Stored)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = diffExplanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = diffHeadline,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = diffColor,
                        modifier = Modifier.testTag("comparison_difference_value")
                    )
                }
            }

            HorizontalDivider(color = semanticColors.subtleBorder.copy(alpha = 0.7f))

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                ComparisonBreakdownRow(
                    label = "Reserve (Stored − Disbursed)",
                    value = Formatters.formatTk(comparison.reserveBeforeLentCents),
                    valueColor = MaterialTheme.colorScheme.onSurface
                )
                if (comparison.pendingLentCents > 0L) {
                    ComparisonBreakdownRow(
                        label = "Pending Lent (minused from stored)",
                        value = "−${Formatters.formatTk(comparison.pendingLentCents)}",
                        valueColor = MaterialTheme.colorScheme.primary
                    )
                }
                ComparisonBreakdownRow(
                    label = "Current Stored Cash (in hand)",
                    value = Formatters.formatTk(comparison.currentCashHeldCents),
                    valueColor = if (comparison.currentCashHeldCents >= 0L) semanticColors.basePay else MaterialTheme.colorScheme.error,
                    isBold = true
                )
                if (comparison.pendingLentCents > 0L) {
                    ComparisonBreakdownRow(
                        label = "Cash in hand + Pending lent",
                        value = Formatters.formatTk(comparison.effectiveCashWithLentCents),
                        valueColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ComparisonBreakdownRow(
                    label = "Earning vs. Cash in hand gap",
                    value = Formatters.formatTk(comparison.lifetimeIncomeVsCashDiffCents),
                    valueColor = if (comparison.lifetimeIncomeVsCashDiffCents > 0L) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        semanticColors.basePay
                    }
                )
            }
        }
    }
}

@Composable
private fun ComparisonBreakdownRow(
    label: String,
    value: String,
    valueColor: Color,
    isBold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (isBold) FontWeight.SemiBold else FontWeight.Normal,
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
private fun LentRecordCard(
    record: LentRecord,
    nowMillis: Long,
    onGotBackClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val isReturned = record.isReturnedEntry()
    val isOverdue = record.isOverdue(nowMillis)
    val remainingCents = record.outstandingCents
    val repaidFraction = remember(record.amountCents, record.returnedAmountCents) {
        if (record.amountCents <= 0L) 0f
        else (record.returnedAmountCents.toFloat() / record.amountCents.toFloat()).coerceIn(0f, 1f)
    }

    val badgeBg: Color
    val badgeFg: Color
    val badgeLabel: String
    val badgeIcon: ImageVector

    when {
        isReturned -> {
            badgeBg = semanticColors.emeraldSoft
            badgeFg = semanticColors.basePay
            badgeLabel = "Returned"
            badgeIcon = Icons.Rounded.CheckCircle
        }
        isOverdue -> {
            badgeBg = semanticColors.alertRedSoft
            badgeFg = MaterialTheme.colorScheme.error
            badgeLabel = "Overdue"
            badgeIcon = Icons.Rounded.WarningAmber
        }
        else -> {
            badgeBg = semanticColors.peachSoft
            badgeFg = MaterialTheme.colorScheme.primary
            badgeLabel = "Pending (−Stored)"
            badgeIcon = Icons.Rounded.Schedule
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isOverdue) MaterialTheme.colorScheme.error.copy(alpha = 0.45f) else semanticColors.subtleBorder
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("lent_record_${record.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(badgeBg, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = record.borrowerName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (record.borrowerPhone.isNotBlank()) {
                            Text(
                                text = record.borrowerPhone,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = if (isReturned) {
                            Formatters.formatTk(record.amountCents)
                        } else {
                            "−${Formatters.formatTk(remainingCents)}"
                        },
                        style = TabularSmallStyle.copy(fontSize = 16.sp),
                        fontWeight = FontWeight.Bold,
                        color = if (isReturned) semanticColors.basePay else badgeFg
                    )
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = badgeIcon,
                                contentDescription = null,
                                tint = badgeFg,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = badgeFg
                            )
                        }
                    }
                }
            }

            if (record.returnedAmountCents > 0L && !isReturned) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { repaidFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = semanticColors.basePay,
                        trackColor = semanticColors.subtleBorder
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Paid ${Formatters.formatTk(record.returnedAmountCents)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = semanticColors.basePay
                        )
                        Text(
                            text = "Total lent ${Formatters.formatTk(record.amountCents)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Surface(
                color = semanticColors.cardElevated,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Given ${Formatters.formatDateShort(record.lentAtMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val rightDateText = if (isReturned && record.returnedAtMillis != null) {
                        "Returned ${Formatters.formatDateShort(record.returnedAtMillis)}"
                    } else {
                        "Get back ${Formatters.formatDateShort(record.dueBackAtMillis)}"
                    }
                    Text(
                        text = rightDateText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (record.note.isNotBlank()) {
                Text(
                    text = record.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isReturned) {
                    Button(
                        onClick = onGotBackClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = semanticColors.emeraldSoft,
                            contentColor = semanticColors.basePay
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("lent_got_back_${record.id}")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Got Back", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Spacer(modifier = Modifier.width(4.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("lent_edit_${record.id}")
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
                        modifier = Modifier.testTag("lent_delete_${record.id}")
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickWalletActionArea(
    todayEarnedCents: Long,
    settlementCandidates: List<SettlementWindowCandidate>,
    isMorningSettlementWindow: Boolean,
    canDisburse: Boolean,
    onQuickStoreVault: (
        amountCents: Long,
        grossAmountCents: Long,
        expenseAmountCents: Long,
        expenseSummary: String,
        settledForDayKey: String,
        note: String
    ) -> Unit,
    onOpenStoreVaultDialog: () -> Unit,
    onOpenDisburseVaultDialog: () -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current

    var mode by rememberSaveable { mutableStateOf(QuickStoreMode.SETTLE_DAY) }
    var selectedCandidateId by rememberSaveable(isMorningSettlementWindow) {
        mutableStateOf(
            if (isMorningSettlementWindow) "yesterday_cycle" else "today"
        )
    }

    var cashCountedInput by rememberSaveable { mutableStateOf("") }
    var fuelExpenseInput by rememberSaveable { mutableStateOf("") }
    var foodExpenseInput by rememberSaveable { mutableStateOf("") }
    var otherExpenseInput by rememberSaveable { mutableStateOf("") }
    var quickAmountInput by rememberSaveable { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }

    val activeCandidate = remember(settlementCandidates, selectedCandidateId) {
        settlementCandidates.firstOrNull { it.id == selectedCandidateId }
            ?: settlementCandidates.firstOrNull()
    }

    val parsedCash = Formatters.parseDollarsToCents(cashCountedInput)
    val parsedFuel = Formatters.parseDollarsToCents(fuelExpenseInput) ?: 0L
    val parsedFood = Formatters.parseDollarsToCents(foodExpenseInput) ?: 0L
    val parsedOther = Formatters.parseDollarsToCents(otherExpenseInput) ?: 0L
    val totalExpensesCents = parsedFuel + parsedFood + parsedOther
    val settleNetCents = if (parsedCash != null && parsedCash > 0L) parsedCash - totalExpensesCents else null

    fun buildExpenseSummary(): String {
        val parts = buildList {
            if (parsedFuel > 0L) add("Fuel ${Formatters.formatTk(parsedFuel)}")
            if (parsedFood > 0L) add("Food ${Formatters.formatTk(parsedFood)}")
            if (parsedOther > 0L) add("Other ${Formatters.formatTk(parsedOther)}")
        }
        return parts.joinToString(", ")
    }

    fun submitSettlement() {
        val cashCents = parsedCash
        if (cashCents == null || cashCents <= 0L) {
            inputError = "Enter cash counted > TK 0"
            return
        }
        if (cashCents > 100_000_000L || totalExpensesCents > 100_000_000L) {
            inputError = "Amount exceeds limit"
            return
        }
        val netCents = cashCents - totalExpensesCents
        if (netCents <= 0L) {
            inputError = "Net after expenses must be > TK 0"
            return
        }
        val expSummary = buildExpenseSummary()
        val dayKey = activeCandidate?.dayKey ?: ""
        val dayNote = if (dayKey.isNotEmpty()) {
            "Daily settlement ($dayKey)"
        } else {
            "Daily cash settlement"
        }
        inputError = null
        cashCountedInput = ""
        fuelExpenseInput = ""
        foodExpenseInput = ""
        otherExpenseInput = ""
        focusManager.clearFocus()
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onQuickStoreVault(
            netCents,
            if (totalExpensesCents > 0L) cashCents else 0L,
            totalExpensesCents,
            expSummary,
            dayKey,
            dayNote
        )
    }

    fun submitQuickStore() {
        val cents = Formatters.parseDollarsToCents(quickAmountInput)
        if (cents == null || cents <= 0L) {
            inputError = "Enter an amount > TK 0"
            return
        }
        if (cents > 100_000_000L) {
            inputError = "Amount exceeds limit"
            return
        }
        inputError = null
        quickAmountInput = ""
        focusManager.clearFocus()
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onQuickStoreVault(cents, 0L, 0L, "", "", "End of day savings")
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Mode Switcher: Settle Day (Cash - Expenses) | Quick Store
        Surface(
            color = semanticColors.cardElevated,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                QuickStoreMode.entries.forEach { option ->
                    val selected = mode == option
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                        shape = RoundedCornerShape(9.dp),
                        shadowElevation = if (selected) 1.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                mode = option
                                inputError = null
                            }
                            .testTag("wallet_mode_${option.name.lowercase()}")
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                        )
                    }
                }
            }
        }

        if (mode == QuickStoreMode.SETTLE_DAY) {
            if (settlementCandidates.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    settlementCandidates.forEach { candidate ->
                        FilterChip(
                            selected = activeCandidate?.id == candidate.id,
                            onClick = {
                                selectedCandidateId = candidate.id
                                inputError = null
                            },
                            label = { Text(candidate.label) },
                            modifier = Modifier.testTag("settle_window_${candidate.id}")
                        )
                    }
                }

                activeCandidate?.let { candidate ->
                    Surface(
                        color = if (isMorningSettlementWindow) semanticColors.peachSoft else semanticColors.cardElevated,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WbTwilight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column {
                                    Text(
                                        text = "${candidate.rangeDescription} (${candidate.orderCount} orders)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "App Earned: ${Formatters.formatTk(candidate.appEarningsCents)}" +
                                            if (candidate.alreadyStoredNetCents > 0L) {
                                                " · Already stored ${Formatters.formatTk(candidate.alreadyStoredNetCents)}"
                                            } else "",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            if (candidate.appEarningsCents > 0L) {
                                SuggestionChip(
                                    onClick = {
                                        cashCountedInput = Formatters.formatInputAmount(candidate.appEarningsCents)
                                        inputError = null
                                    },
                                    label = { Text("Fill") },
                                    modifier = Modifier.testTag("settle_fill_app_earned")
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = cashCountedInput,
                onValueChange = {
                    cashCountedInput = it
                    inputError = null
                },
                label = { Text("Cash Counted / Day Earning (TK)") },
                placeholder = { Text("e.g., 1450") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_settle_cash_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = fuelExpenseInput,
                    onValueChange = {
                        fuelExpenseInput = it
                        inputError = null
                    },
                    label = { Text("Fuel") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_expense_fuel_input")
                )
                OutlinedTextField(
                    value = foodExpenseInput,
                    onValueChange = {
                        foodExpenseInput = it
                        inputError = null
                    },
                    label = { Text("Food") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_expense_food_input")
                )
                OutlinedTextField(
                    value = otherExpenseInput,
                    onValueChange = {
                        otherExpenseInput = it
                        inputError = null
                    },
                    label = { Text("Other") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submitSettlement() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_expense_other_input")
                )
            }

            if (settleNetCents != null && parsedCash != null && parsedCash > 0L) {
                Surface(
                    color = if (settleNetCents > 0L) semanticColors.emeraldSoft else semanticColors.alertRedSoft,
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cash ${Formatters.formatTk(parsedCash)} − Exp ${Formatters.formatTk(totalExpensesCents)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val appEarned = activeCandidate?.appEarningsCents ?: 0L
                            if (appEarned > 0L) {
                                val delta = parsedCash - appEarned
                                Text(
                                    text = "vs. App: ${if (delta >= 0L) "+" else ""}${Formatters.formatTk(delta)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "Net ${Formatters.formatTk(settleNetCents)}",
                            style = TabularSmallStyle,
                            fontWeight = FontWeight.Bold,
                            color = if (settleNetCents > 0L) semanticColors.basePay else MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("vault_settle_net_preview")
                        )
                    }
                }
            }

            inputError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = { submitSettlement() },
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("vault_quick_store_button")
            ) {
                Text(
                    text = if (settleNetCents != null && settleNetCents > 0L) {
                        "Store Net ${Formatters.formatTk(settleNetCents)}"
                    } else {
                        "Store Net Settlement"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            OutlinedTextField(
                value = quickAmountInput,
                onValueChange = {
                    quickAmountInput = it
                    inputError = null
                },
                label = { Text("Store amount (TK)") },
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
                            quickAmountInput = Formatters.formatInputAmount(todayEarnedCents)
                            inputError = null
                        },
                        label = { Text("Today: ${Formatters.formatTk(todayEarnedCents)}") },
                        modifier = Modifier.testTag("vault_fill_today_chip")
                    )
                }
                listOf(500L to "TK 500", 1000L to "TK 1,000", 1500L to "TK 1,500").forEach { (amt, label) ->
                    SuggestionChip(
                        onClick = {
                            quickAmountInput = amt.toString()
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
                    .height(48.dp)
                    .testTag("vault_custom_store_button")
            ) {
                Text("Date & Note", maxLines = 1)
            }
            Button(
                onClick = onOpenDisburseVaultDialog,
                enabled = canDisburse,
                colors = ButtonDefaults.buttonColors(
                    containerColor = semanticColors.peachSoft,
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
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
    ledgerMeta: VaultLedgerEntryMeta?,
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
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${if (isDeposit) "+" else "-"}${Formatters.formatTk(tx.amountCents)}",
                        style = TabularSmallStyle,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    if (isDeposit && tx.settledForDayKey.isNotBlank()) {
                        Surface(
                            color = semanticColors.emeraldSoft,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "For ${tx.settledForDayKey}",
                                style = MaterialTheme.typography.labelSmall,
                                color = semanticColors.basePay,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = tx.note.ifBlank { if (isDeposit) "End of day savings" else "Reserve disbursement" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (tx.hasExpenseBreakdown()) {
                    val grossCents = if (tx.grossAmountCents > 0L) tx.grossAmountCents else tx.amountCents + tx.expenseAmountCents
                    val expDetail = if (tx.expenseSummary.isNotBlank()) " (${tx.expenseSummary})" else ""
                    Text(
                        text = "Cash ${Formatters.formatTk(grossCents)} − Exp ${Formatters.formatTk(tx.expenseAmountCents)}$expDetail",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (ledgerMeta != null) {
                    val traceText = if (isDeposit) {
                        val base = "Reserve after: ${Formatters.formatTk(ledgerMeta.reserveAfterCents)}"
                        if (ledgerMeta.pendingLentAtTimeCents > 0L) {
                            "$base · Cash: ${Formatters.formatTk(ledgerMeta.cashAvailableAfterCents)}"
                        } else {
                            base
                        }
                    } else {
                        "From before: ${Formatters.formatTk(ledgerMeta.reserveBeforeCents)} − ${Formatters.formatTk(tx.amountCents)} = ${Formatters.formatTk(ledgerMeta.reserveAfterCents)} left"
                    }
                    Text(
                        text = traceText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = if (isDeposit) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = Formatters.formatDateTime(tx.occurredAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onEdit,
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
                onClick = onDelete,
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
