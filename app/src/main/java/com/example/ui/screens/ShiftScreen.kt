package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DeliveryOrder
import com.example.model.Formatters
import com.example.model.ShiftCashLog
import com.example.model.ShiftExpense
import com.example.model.ShiftRecord
import com.example.model.ShiftSummary
import com.example.ui.components.ActiveShiftCashReconciliationCard
import com.example.ui.components.EmptyShiftCard
import com.example.ui.components.FoodiSectionDivider
import com.example.ui.components.KpiTile
import com.example.ui.components.OrderRowCard
import com.example.ui.components.PlatformBadge
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularHeroNumberStyle
import com.example.ui.theme.TabularMetricStyle
import com.example.ui.theme.TabularSmallStyle
import com.example.viewmodel.ShiftPulseDashboardData
import kotlinx.coroutines.delay

@Composable
fun ShiftScreen(
    data: ShiftPulseDashboardData,
    onStartShiftClick: () -> Unit,
    onLogPastShiftClick: () -> Unit,
    onEditShiftClick: (ShiftRecord) -> Unit,
    onEndShiftClick: (ShiftSummary, Long) -> Unit,
    onRecallLastEndedShift: (ShiftSummary) -> Unit,
    onAddOrderClick: (defaultShiftId: String?) -> Unit,
    onEditOrderClick: (DeliveryOrder) -> Unit,
    onDeleteOrderClick: (DeliveryOrder) -> Unit,
    onOpenExpenseSheet: () -> Unit,
    onOpenDepositSheet: () -> Unit,
    onActualCashDraftChange: (shiftId: String, amountCents: Long?) -> Unit,
    onSavePocketCheck: (shiftId: String, actualCashCents: Long, expectedCashCents: Long, netProfitCents: Long) -> Unit,
    onDeleteExpense: (shiftId: String, expense: ShiftExpense) -> Unit,
    onDeleteCashLog: (shiftId: String, log: ShiftCashLog) -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val activeSummary = remember(data.shiftSummaries, data.activeShift?.id) {
        data.shiftSummaries.firstOrNull { it.shift.id == data.activeShift?.id }
    }

    val displayedOrders = remember(activeSummary, data.orders) {
        activeSummary?.orders ?: data.orders.take(10)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(bottom = 14.dp)
        ) {
            item(key = "shift_telemetry_card", contentType = "hero_card") {
                if (activeSummary != null) {
                    ActiveShiftHeroCard(
                        summary = activeSummary,
                        onEditShift = { onEditShiftClick(activeSummary.shift) },
                        onAddOrder = { onAddOrderClick(activeSummary.shift.id) },
                        onEndShift = { onEndShiftClick(activeSummary, System.currentTimeMillis()) }
                    )
                } else {
                    IdleShiftHeroCard(
                        hasAnyShift = data.shifts.isNotEmpty(),
                        lastEndedShiftSummary = data.lastEndedShiftSummary,
                        metricsHourlyCents = data.metrics.hourlyAverageCents,
                        metricsTotalCents = data.metrics.totalEarningsCents,
                        todayEarnedCents = data.todayEarnedCents,
                        onStartShift = onStartShiftClick,
                        onLogPastShift = onLogPastShiftClick,
                        onLogOrder = { onAddOrderClick(data.shifts.firstOrNull()?.id) },
                        onRecallLastEndedShift = onRecallLastEndedShift
                    )
                }
            }

            if (activeSummary != null && data.activeShiftReconciliation != null) {
                val rec = data.activeShiftReconciliation
                item(key = "cash_reconciliation_card", contentType = "reconciliation_card") {
                    Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                        ActiveShiftCashReconciliationCard(
                            reconciliation = rec,
                            expenses = data.activeShiftExpenses,
                            cashLogs = data.activeShiftCashLogs,
                            actualCashDraftCents = data.actualCashDraftCents,
                            onOpenExpenseSheet = onOpenExpenseSheet,
                            onOpenDepositSheet = onOpenDepositSheet,
                            onActualCashDraftChange = { amt ->
                                onActualCashDraftChange(activeSummary.shift.id, amt)
                            },
                            onSavePocketCheck = { actualCents ->
                                onSavePocketCheck(
                                    activeSummary.shift.id,
                                    actualCents,
                                    rec.expectedCashInHandCents,
                                    rec.netTakeHomeProfitCents
                                )
                            },
                            onDeleteExpense = { exp ->
                                onDeleteExpense(activeSummary.shift.id, exp)
                            },
                            onDeleteCashLog = { log ->
                                onDeleteCashLog(activeSummary.shift.id, log)
                            }
                        )
                    }
                }
            }

            item(key = "quick_metrics_row", contentType = "kpi_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = "7D Hourly Avg • ${Formatters.formatHoursDecimal(data.metrics.totalHoursWorked)}",
                        value = Formatters.formatHourlyTk(data.metrics.hourlyAverageCents),
                        accentColor = MaterialTheme.colorScheme.onSurface,
                        containerColor = semanticColors.emeraldSoft,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "7D Tips & Quests • ${data.metrics.totalOrders} drops",
                        value = Formatters.formatTk(data.metrics.totalTipsCents + data.metrics.totalQuestBonusCents),
                        accentColor = MaterialTheme.colorScheme.onSurface,
                        containerColor = semanticColors.peachSoft,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "band_1", contentType = "band") {
                FoodiSectionDivider()
            }

            item(key = "orders_header", contentType = "section_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (activeSummary != null) "Current Shift Deliveries (${displayedOrders.size})" else "Recent Deliveries (${displayedOrders.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (activeSummary != null) {
                                "Drops completed during this live shift"
                            } else {
                                "Latest orders & tips across shifts"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (data.shifts.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { onAddOrderClick(activeSummary?.shift?.id ?: data.shifts.firstOrNull()?.id) },
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, semanticColors.subtleBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("header_log_order_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.log_order), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (displayedOrders.isEmpty()) {
                item(key = "orders_empty", contentType = "empty_card") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        EmptyShiftCard(
                            title = if (activeSummary != null) "Ready for your first drop" else "No deliveries logged yet",
                            subtitle = if (activeSummary != null) {
                                "Tap Log Order to record base fare and customer tips in TK for this shift."
                            } else {
                                "Go online with a live shift or log a missed shift period to track your hourly TK average."
                            },
                            actionLabel = if (activeSummary != null) stringResource(R.string.log_order) else stringResource(R.string.start_shift),
                            onAction = {
                                if (activeSummary != null) {
                                    onAddOrderClick(activeSummary.shift.id)
                                } else {
                                    onStartShiftClick()
                                }
                            }
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = displayedOrders,
                    key = { _, order -> order.id },
                    contentType = { _, _ -> "order_row" }
                ) { index, order ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        OrderRowCard(
                            order = order,
                            isLatest = index == 0,
                            onEdit = { onEditOrderClick(order) },
                            onDelete = { onDeleteOrderClick(order) },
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
}

@Composable
private fun ActiveShiftHeroCard(
    summary: ShiftSummary,
    onEditShift: () -> Unit,
    onAddOrder: () -> Unit,
    onEndShift: () -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val nowMillisState = produceState(initialValue = System.currentTimeMillis(), summary.shift.id) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000L)
        }
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val headerBrush = remember(semanticColors.headerOrangeDeep, primaryColor) {
        Brush.verticalGradient(
            colors = listOf(semanticColors.headerOrangeDeep, primaryColor)
        )
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
                .background(headerBrush)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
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
                            color = semanticColors.emeraldSoft,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LivePulseDot(color = semanticColors.basePay)
                                Text(
                                    text = "ONLINE • LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semanticColors.basePay,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        PlatformBadge(platform = summary.shift.platform)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        LiveTimerText(
                            startedAtMillis = summary.shift.startedAtMillis,
                            nowMillisState = nowMillisState
                        )
                        IconButton(
                            onClick = onEditShift,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("edit_active_shift_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.cd_edit_item),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "Live Hourly Average",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LiveHourlyAvgText(
                            summary = summary,
                            nowMillisState = nowMillisState,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Shift Earned",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = Formatters.formatTk(summary.totalEarnedCents),
                            style = TabularMetricStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    color = semanticColors.cardElevated,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Net Fare", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatTk(summary.totalBasePayCents), style = TabularSmallStyle, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Tips", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatTk(summary.totalTipCents), style = TabularSmallStyle, color = MaterialTheme.colorScheme.primary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Started", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatTime(summary.shift.startedAtMillis), style = TabularSmallStyle, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onAddOrder,
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("active_shift_log_order_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Log Order", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onEndShift,
                        shape = RoundedCornerShape(26.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("active_shift_end_button")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("End")
                    }
                }
            }
        }
    }
}

@Composable
private fun LivePulseDot(color: Color) {
    val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha = pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    Box(
        modifier = Modifier
            .size(8.dp)
            .graphicsLayer { alpha = pulseAlpha.value }
            .background(color, CircleShape)
    )
}

@Composable
private fun LiveTimerText(
    startedAtMillis: Long,
    nowMillisState: State<Long>
) {
    val elapsedMs = (nowMillisState.value - startedAtMillis).coerceAtLeast(0L)
    Text(
        text = Formatters.formatTimerHms(elapsedMs),
        style = TabularMetricStyle,
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun LiveHourlyAvgText(
    summary: ShiftSummary,
    nowMillisState: State<Long>,
    color: Color
) {
    val hourlyCents = summary.hourlyRateCents(nowMillisState.value)
    Text(
        text = Formatters.formatHourlyTk(hourlyCents),
        style = TabularHeroNumberStyle.copy(fontSize = 30.sp),
        color = color
    )
}

@Composable
private fun IdleShiftHeroCard(
    hasAnyShift: Boolean,
    lastEndedShiftSummary: ShiftSummary?,
    metricsHourlyCents: Long,
    metricsTotalCents: Long,
    todayEarnedCents: Long,
    onStartShift: () -> Unit,
    onLogPastShift: () -> Unit,
    onLogOrder: () -> Unit,
    onRecallLastEndedShift: (ShiftSummary) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val headerBrush = remember(semanticColors.headerOrangeDeep, primaryColor) {
        Brush.verticalGradient(
            colors = listOf(semanticColors.headerOrangeDeep, primaryColor)
        )
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .background(headerBrush)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = semanticColors.cardElevated,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = "OFF DUTY",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (todayEarnedCents > 0L) {
                        Text(
                            text = "Today ${Formatters.formatTk(todayEarnedCents)}",
                            style = TabularSmallStyle,
                            color = semanticColors.basePay
                        )
                    }
                }

                Text(
                    text = if (hasAnyShift) {
                        "7-day average ${Formatters.formatHourlyTk(metricsHourlyCents)} (${Formatters.formatTk(metricsTotalCents)} net)"
                    } else {
                        "Go online to start tracking your live TK/hr average, tips, and quests."
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Button(
                    onClick = onStartShift,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("start_live_shift_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Go Online • Start Shift", fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onLogPastShift,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = semanticColors.peachSoft,
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("log_past_shift_button")
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Missed Shift", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }

                    if (hasAnyShift) {
                        OutlinedButton(
                            onClick = onLogOrder,
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, semanticColors.subtleBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("idle_log_order_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Log Order", maxLines = 1)
                        }
                    }
                }

                if (lastEndedShiftSummary != null) {
                    Surface(
                        color = semanticColors.peachSoft,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("last_ended_shift_recall_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Last ended • ${Formatters.formatDateShort(lastEndedShiftSummary.shift.startedAtMillis)} (${Formatters.formatShiftWindow(lastEndedShiftSummary.shift)})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${lastEndedShiftSummary.shift.platform} • ${lastEndedShiftSummary.orders.size} drops • ${Formatters.formatTk(lastEndedShiftSummary.totalEarnedCents)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { onRecallLastEndedShift(lastEndedShiftSummary) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                shape = RoundedCornerShape(20.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(38.dp)
                                    .testTag("recall_last_shift_button")
                            ) {
                                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Recall Live", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
