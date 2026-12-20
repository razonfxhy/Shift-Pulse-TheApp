package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SendToMobile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Formatters
import com.example.model.ShiftCashLog
import com.example.model.ShiftExpense
import com.example.model.ShiftExpensePresets
import com.example.model.ShiftReconciliationSummary
import com.example.model.ShiftRecord
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularHeroNumberStyle
import com.example.ui.theme.TabularMetricStyle
import com.example.ui.theme.TabularSmallStyle
import kotlinx.coroutines.delay

@Composable
fun CashVarianceBadge(
    varianceCents: Long,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val isShort = varianceCents < 0L
    val isBalanced = varianceCents == 0L
    val accentColor = if (isShort) semanticColors.cashShort else semanticColors.cashBalanced
    val bgColor = if (isShort) semanticColors.cashShortSoft else semanticColors.cashBalancedSoft
    val label = when {
        isBalanced -> "Balanced (৳0)"
        varianceCents > 0L -> "Surplus (${Formatters.formatSignedTakaInt(varianceCents)})"
        else -> "Short (${Formatters.formatSignedTakaInt(varianceCents)})"
    }

    Surface(
        color = bgColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (isShort) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ActiveShiftCashReconciliationCard(
    reconciliation: ShiftReconciliationSummary,
    expenses: List<ShiftExpense>,
    cashLogs: List<ShiftCashLog>,
    actualCashDraftCents: Long?,
    onOpenExpenseSheet: () -> Unit,
    onOpenDepositSheet: () -> Unit,
    onActualCashDraftChange: (Long?) -> Unit,
    onSavePocketCheck: (actualCashCents: Long) -> Unit,
    onDeleteExpense: (ShiftExpense) -> Unit,
    onDeleteCashLog: (ShiftCashLog) -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val haptic = LocalHapticFeedback.current
    var showActivityLog by remember { mutableStateOf(false) }

    // Keep text input synchronized with saved/draft state without losing cursor responsiveness
    var pocketText by remember(actualCashDraftCents != null) {
        mutableStateOf(
            actualCashDraftCents?.let { Formatters.formatInputInt(it) } ?: ""
        )
    }

    val liveActualCents = remember(pocketText) {
        if (pocketText.isBlank()) null else {
            val digitsOnly = pocketText.filter { it.isDigit() }
            digitsOnly.toLongOrNull()?.takeIf { it in 0L..1_000_000L }?.times(100L)
        }
    }

    val liveVarianceCents = liveActualCents?.let { it - reconciliation.expectedCashInHandCents }

    val glassBrush = remember(semanticColors.isDark) {
        if (semanticColors.isDark) {
            Brush.verticalGradient(
                colors = listOf(Color(0xE8161A24), Color(0xEC0E1118))
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(Color(0xFFFAFBFE), Color(0xFFF3F5FA))
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, semanticColors.frostedBorder),
        shadowElevation = if (semanticColors.isDark) 0.dp else 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .background(brush = glassBrush, shape = RoundedCornerShape(20.dp))
            .testTag("cash_reconciliation_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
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
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Cash Reconciliation",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Opening ${Formatters.formatTakaInt(reconciliation.openingCashCents)} • Live leak tracker",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (liveVarianceCents != null) {
                    CashVarianceBadge(varianceCents = liveVarianceCents)
                }
            }

            // Two Compact Quick Action Buttons (- Expense & bKash/Nagad Deposit)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenExpenseSheet()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semanticColors.cashShortSoft,
                        contentColor = semanticColors.cashShort
                    ),
                    border = BorderStroke(1.dp, semanticColors.cashShort.copy(alpha = 0.4f)),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(48.dp)
                        .testTag("quick_expense_button")
                ) {
                    Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("− Expense", fontWeight = FontWeight.Bold, maxLines = 1, fontSize = 13.sp)
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenDepositSheet()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semanticColors.cashBalancedSoft,
                        contentColor = semanticColors.cashBalanced
                    ),
                    border = BorderStroke(1.dp, semanticColors.cashBalanced.copy(alpha = 0.4f)),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(48.dp)
                        .testTag("quick_deposit_button")
                ) {
                    Icon(Icons.Rounded.SendToMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("bKash/Nagad Deposit", fontWeight = FontWeight.Bold, maxLines = 1, fontSize = 12.sp)
                }
            }

            // Two Distinct Buckets: App Earnings vs Cash / COD Wallet
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = semanticColors.cardElevated.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "App Earnings",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = Formatters.formatTakaInt(reconciliation.appEarningsCents),
                            style = TabularMetricStyle.copy(fontSize = 18.sp),
                            fontWeight = FontWeight.Bold,
                            color = semanticColors.basePay
                        )
                        Text(
                            text = "Fare ${Formatters.formatTakaInt(reconciliation.deliveryFareCents)} • Tip ${Formatters.formatTakaInt(reconciliation.tipsCents)}" +
                                if (reconciliation.questBonusCents > 0L) " • Q ${Formatters.formatTakaInt(reconciliation.questBonusCents)}" else "",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    color = semanticColors.cardElevated.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "COD Liability",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = Formatters.formatTakaInt(reconciliation.codLiabilityCents.coerceAtLeast(0L)),
                            style = TabularMetricStyle.copy(fontSize = 18.sp),
                            fontWeight = FontWeight.Bold,
                            color = if (reconciliation.codLiabilityCents > 0L) semanticColors.tipGold else semanticColors.cashBalanced
                        )
                        Text(
                            text = "In ${Formatters.formatTakaInt(reconciliation.codCollectedCents)} • Paid ${Formatters.formatTakaInt(reconciliation.codDepositedCents)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Expected Cash in Hand Banner
            Surface(
                color = if (semanticColors.isDark) Color(0xFF0A0C12) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, semanticColors.frostedBorder),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Expected Cash in Hand",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "(Open + COD + Instant) − (Exp + Dep)",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }
                        Text(
                            text = Formatters.formatTakaInt(reconciliation.expectedCashInHandCents),
                            style = TabularHeroNumberStyle.copy(fontSize = 26.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("expected_cash_value")
                        )
                    }

                    HorizontalDivider(color = semanticColors.subtleBorder.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Total Spent Today",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Formatters.formatTakaInt(reconciliation.totalSpentTodayCents),
                                style = TabularMetricStyle,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.cashShort
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Net Take-Home Profit",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Formatters.formatTakaInt(reconciliation.netTakeHomeProfitCents),
                                style = TabularMetricStyle,
                                fontWeight = FontWeight.Bold,
                                color = if (reconciliation.netTakeHomeProfitCents >= 0L) {
                                    semanticColors.cashBalanced
                                } else {
                                    semanticColors.cashShort
                                }
                            )
                        }
                    }
                }
            }

            // "Check My Pocket" live calculator
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Check My Pocket",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = pocketText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.take(7)
                            pocketText = clean
                            val parsed = clean.toLongOrNull()?.times(100L)
                            onActualCashDraftChange(parsed)
                        },
                        placeholder = { Text("Actual Cash in Hand (৳)") },
                        prefix = {
                            Text(
                                text = "৳ ",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("check_my_pocket_input")
                    )
                    Button(
                        onClick = {
                            val amt = liveActualCents ?: return@Button
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSavePocketCheck(amt)
                        },
                        enabled = liveActualCents != null,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("save_pocket_check_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = "Save pocket check", modifier = Modifier.size(18.dp))
                    }
                }

                if (liveVarianceCents != null) {
                    val isShort = liveVarianceCents < 0L
                    val statusColor = if (isShort) semanticColors.cashShort else semanticColors.cashBalanced
                    val statusBg = if (isShort) semanticColors.cashShortSoft else semanticColors.cashBalancedSoft
                    val message = when {
                        liveVarianceCents == 0L -> "Exact Match! Your pocket cash is Balanced (৳0)."
                        liveVarianceCents > 0L -> "Surplus of ${Formatters.formatSignedTakaInt(liveVarianceCents)} in hand."
                        else -> "Missing / Short ${Formatters.formatSignedTakaInt(liveVarianceCents)}. Check unlogged tea, fuel, or COD!"
                    }
                    Surface(
                        color = statusBg,
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pocket_variance_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isShort) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Expandable shift expense & cash activity mini-ledger
            val totalLogsCount = expenses.size + cashLogs.size
            if (totalLogsCount > 0) {
                Surface(
                    color = semanticColors.cardElevated.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showActivityLog = !showActivityLog }
                        .testTag("toggle_shift_cash_activity")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Shift Cash Activity ($totalLogsCount) • Exp ${Formatters.formatTakaInt(reconciliation.totalExpensesCents)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = if (showActivityLog) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showActivityLog) "Collapse cash activity" else "Expand cash activity",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = showActivityLog) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        expenses.forEach { exp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "− ${exp.category}" + if (exp.note.isNotBlank()) " • ${exp.note}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = Formatters.formatTime(exp.occurredAtMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "-${Formatters.formatTakaInt(exp.amountCents)}",
                                        style = TabularSmallStyle,
                                        color = semanticColors.cashShort,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(onClick = { onDeleteExpense(exp) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete expense",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        cashLogs.forEach { log ->
                            val isDeposit = log.isCodDeposit()
                            val labelPrefix = when {
                                isDeposit -> "Deposit (${log.channel})"
                                log.isCodCollected() -> "COD Collected"
                                else -> "Instant Cash"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = labelPrefix + if (log.note.isNotBlank()) " • ${log.note}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = Formatters.formatTime(log.occurredAtMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = (if (isDeposit) "-" else "+") + Formatters.formatTakaInt(log.amountCents),
                                        style = TabularSmallStyle,
                                        color = if (isDeposit) semanticColors.cashBalanced else semanticColors.tipGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(onClick = { onDeleteCashLog(log) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete cash log",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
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
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickExpenseBottomSheet(
    onDismiss: () -> Unit,
    onSaveExpense: (category: String, amountCents: Long, note: String) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }

    var selectedCategory by remember { mutableStateOf("Tea") }
    var amountText by remember { mutableStateOf("20") }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        delay(180)
        runCatching { focusRequester.requestFocus() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (semanticColors.isDark) Color(0xFF141821) else MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(semanticColors.cashShortSoft, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fastfood,
                        contentDescription = null,
                        tint = semanticColors.cashShort,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "Quick Expense Leak",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap a preset or type any ৳ amount spent",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // One-tap preset chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShiftExpensePresets.ALL.forEach { preset ->
                    val isSelected = selectedCategory == preset.category
                    val label = if (preset.defaultAmountCents != null) {
                        "${preset.category} ${Formatters.formatTakaInt(preset.defaultAmountCents)}"
                    } else {
                        preset.category
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedCategory = preset.category
                            errorText = null
                            if (preset.defaultAmountCents != null) {
                                amountText = Formatters.formatInputInt(preset.defaultAmountCents)
                            } else {
                                amountText = ""
                                runCatching { focusRequester.requestFocus() }
                            }
                        },
                        leadingIcon = if (preset.category == "Tea") {
                            { Icon(Icons.Rounded.LocalCafe, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = { Text(label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = semanticColors.cashShortSoft,
                            selectedLabelColor = semanticColors.cashShort
                        ),
                        modifier = Modifier.testTag("expense_preset_${preset.category.lowercase().replace('/', '_')}")
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    amountText = raw.filter { it.isDigit() }.take(7)
                    errorText = null
                },
                label = { Text("Amount Spent (৳)") },
                prefix = { Text("৳ ", fontWeight = FontWeight.Bold) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("expense_amount_input")
            )

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 160) note = it },
                label = { Text("Note (optional)") },
                placeholder = { Text("e.g. Fuel top-up, water bottle, flexiload") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_note_input")
            )

            if (errorText != null) {
                Text(
                    text = errorText!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.4f)
                        .height(50.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val taka = amountText.toLongOrNull()
                        if (taka == null || taka <= 0L) {
                            errorText = "Enter an amount greater than ৳0"
                            return@Button
                        }
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSaveExpense(selectedCategory, taka * 100L, note.trim())
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semanticColors.cashShort,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.6f)
                        .height(50.dp)
                        .testTag("confirm_save_expense_button")
                ) {
                    Text(
                        text = "Save −${amountText.toLongOrNull()?.let { Formatters.formatTakaInt(it * 100L) } ?: "৳0"}",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CashDepositBottomSheet(
    codLiabilityCents: Long,
    onDismiss: () -> Unit,
    onSaveCashLog: (type: String, channel: String, amountCents: Long, note: String) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }

    var logType by remember { mutableStateOf(ShiftCashLog.TYPE_COD_DEPOSIT) }
    var channel by remember { mutableStateOf(ShiftCashLog.CHANNEL_BKASH) }
    var amountText by remember {
        mutableStateOf(
            if (codLiabilityCents > 0L) Formatters.formatInputInt(codLiabilityCents) else ""
        )
    }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        delay(180)
        runCatching { focusRequester.requestFocus() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (semanticColors.isDark) Color(0xFF141821) else MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(semanticColors.cashBalancedSoft, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Payments,
                        contentDescription = null,
                        tint = semanticColors.cashBalanced,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "COD & Cash Wallet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Current COD Liability: ${Formatters.formatTakaInt(codLiabilityCents.coerceAtLeast(0L))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Mode selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = logType == ShiftCashLog.TYPE_COD_DEPOSIT,
                    onClick = {
                        logType = ShiftCashLog.TYPE_COD_DEPOSIT
                        channel = ShiftCashLog.CHANNEL_BKASH
                        errorText = null
                    },
                    label = { Text("Deposit to Foodi") },
                    modifier = Modifier.testTag("cash_mode_deposit")
                )
                FilterChip(
                    selected = logType == ShiftCashLog.TYPE_COD_COLLECTED,
                    onClick = {
                        logType = ShiftCashLog.TYPE_COD_COLLECTED
                        channel = ShiftCashLog.CHANNEL_CUSTOMER
                        errorText = null
                    },
                    label = { Text("+ COD Collected") },
                    modifier = Modifier.testTag("cash_mode_cod_collected")
                )
                FilterChip(
                    selected = logType == ShiftCashLog.TYPE_INSTANT_CASH,
                    onClick = {
                        logType = ShiftCashLog.TYPE_INSTANT_CASH
                        channel = ShiftCashLog.CHANNEL_CUSTOMER
                        errorText = null
                    },
                    label = { Text("+ Instant Cash") },
                    modifier = Modifier.testTag("cash_mode_instant_cash")
                )
            }

            if (logType == ShiftCashLog.TYPE_COD_DEPOSIT) {
                Text(
                    text = "Deposit Channel",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ShiftCashLog.CHANNEL_BKASH,
                        ShiftCashLog.CHANNEL_NAGAD,
                        ShiftCashLog.CHANNEL_CASH_HUB
                    ).forEach { option ->
                        FilterChip(
                            selected = channel == option,
                            onClick = { channel = option },
                            label = { Text(option) }
                        )
                    }
                    if (codLiabilityCents > 0L) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                amountText = Formatters.formatInputInt(codLiabilityCents)
                                errorText = null
                            },
                            label = { Text("Full Due ${Formatters.formatTakaInt(codLiabilityCents)}") }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    amountText = raw.filter { it.isDigit() }.take(7)
                    errorText = null
                },
                label = {
                    Text(
                        when (logType) {
                            ShiftCashLog.TYPE_COD_DEPOSIT -> "Amount Paid to Foodi (৳)"
                            ShiftCashLog.TYPE_COD_COLLECTED -> "COD Cash Collected (৳)"
                            else -> "Instant Cash Earned (৳)"
                        }
                    )
                },
                prefix = { Text("৳ ", fontWeight = FontWeight.Bold) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("cash_log_amount_input")
            )

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 160) note = it },
                label = { Text("Note / TrxID (optional)") },
                placeholder = { Text("e.g. bKash TrxID or order #") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cash_log_note_input")
            )

            if (errorText != null) {
                Text(
                    text = errorText!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.4f)
                        .height(50.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val taka = amountText.toLongOrNull()
                        if (taka == null || taka <= 0L) {
                            errorText = "Enter an amount greater than ৳0"
                            return@Button
                        }
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSaveCashLog(logType, channel, taka * 100L, note.trim())
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semanticColors.cashBalanced,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.6f)
                        .height(50.dp)
                        .testTag("confirm_save_cash_log_button")
                ) {
                    Text(
                        text = when (logType) {
                            ShiftCashLog.TYPE_COD_DEPOSIT -> "Log Deposit"
                            ShiftCashLog.TYPE_COD_COLLECTED -> "Add COD"
                            else -> "Add Cash"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
