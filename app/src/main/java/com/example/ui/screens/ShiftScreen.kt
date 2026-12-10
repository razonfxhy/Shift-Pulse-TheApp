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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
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
import com.example.R
import com.example.model.DeliveryOrder
import com.example.model.Formatters
import com.example.model.ShiftRecord
import com.example.model.ShiftSummary
import com.example.ui.components.EmptyShiftCard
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
    onAddOrderClick: (defaultShiftId: String?) -> Unit,
    onEditOrderClick: (DeliveryOrder) -> Unit,
    onDeleteOrderClick: (DeliveryOrder) -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val activeSummary = remember(data.shiftSummaries, data.activeShift?.id) {
        data.shiftSummaries.firstOrNull { it.shift.id == data.activeShift?.id }
    }

    val displayedOrders = remember(activeSummary, data.orders) {
        activeSummary?.orders ?: data.orders.take(8)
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                        metricsHourlyCents = data.metrics.hourlyAverageCents,
                        metricsTotalCents = data.metrics.totalEarningsCents,
                        onStartShift = onStartShiftClick,
                        onLogPastShift = onLogPastShiftClick,
                        onLogOrder = { onAddOrderClick(data.shifts.firstOrNull()?.id) }
                    )
                }
            }

            item(key = "quick_metrics_row", contentType = "kpi_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = "7D Hourly Avg",
                        value = Formatters.formatHourlyCents(data.metrics.hourlyAverageCents),
                        accentColor = semanticColors.basePay,
                        subtitle = "${Formatters.formatHoursDecimal(data.metrics.totalHoursWorked)} logged",
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "7D Tips + Quests",
                        value = Formatters.formatCents(data.metrics.totalTipsCents + data.metrics.totalQuestBonusCents),
                        accentColor = semanticColors.tipGold,
                        subtitle = "${data.metrics.totalOrders} orders",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "orders_header", contentType = "section_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (activeSummary != null) "Current Shift Orders" else "Recent Orders & Tips",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (activeSummary != null) {
                                "${displayedOrders.size} drops in this shift"
                            } else {
                                "Latest deliveries across your shifts"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (data.shifts.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { onAddOrderClick(activeSummary?.shift?.id ?: data.shifts.firstOrNull()?.id) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("header_log_order_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.log_order))
                        }
                    }
                }
            }

            if (displayedOrders.isEmpty()) {
                item(key = "orders_empty", contentType = "empty_card") {
                    EmptyShiftCard(
                        title = if (activeSummary != null) "Ready for your first drop" else "No deliveries logged yet",
                        subtitle = if (activeSummary != null) {
                            "Tap Log Order to record base pay and customer tips in ৳ for this shift."
                        } else {
                            "Start a live shift or log a missed shift period to track your hourly ৳ average."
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
            } else {
                items(
                    items = displayedOrders,
                    key = { it.id },
                    contentType = { "order_row" }
                ) { order ->
                    OrderRowCard(
                        order = order,
                        onEdit = { onEditOrderClick(order) },
                        onDelete = { onDeleteOrderClick(order) },
                        modifier = Modifier.animateItem()
                    )
                }
            }

            item(key = "bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(72.dp))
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
    val surfaceColor = MaterialTheme.colorScheme.surface
    val cardGradient = remember(semanticColors.livePulse, surfaceColor) {
        Brush.linearGradient(
            colors = listOf(
                semanticColors.livePulse.copy(alpha = 0.14f),
                surfaceColor
            )
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
        border = BorderStroke(1.5.dp, semanticColors.livePulse.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardGradient)
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LivePulseDot(color = semanticColors.livePulse)
                        Text(
                            text = "LIVE SHIFT",
                            style = MaterialTheme.typography.labelLarge,
                            color = semanticColors.livePulse,
                            fontWeight = FontWeight.Bold
                        )
                        PlatformBadge(platform = summary.shift.platform)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LiveTimerText(
                            startedAtMillis = summary.shift.startedAtMillis,
                            nowMillisState = nowMillisState
                        )
                        IconButton(
                            onClick = onEditShift,
                            modifier = Modifier
                                .size(48.dp)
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
                            text = "Current Hourly Avg",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LiveHourlyAvgText(
                            summary = summary,
                            nowMillisState = nowMillisState,
                            color = semanticColors.livePulse
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Shift Total",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = Formatters.formatCents(summary.totalEarnedCents),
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
                            Text("Base Pay", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatCents(summary.totalBasePayCents), style = TabularSmallStyle, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Tips", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatCents(summary.totalTipCents), style = TabularSmallStyle, color = semanticColors.tipGold)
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
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("active_shift_log_order_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Log Order")
                    }
                    OutlinedButton(
                        onClick = onEndShift,
                        shape = RoundedCornerShape(14.dp),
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
            .size(10.dp)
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
        text = Formatters.formatHourlyCents(hourlyCents),
        style = TabularHeroNumberStyle,
        color = color
    )
}

@Composable
private fun IdleShiftHeroCard(
    hasAnyShift: Boolean,
    metricsHourlyCents: Long,
    metricsTotalCents: Long,
    onStartShift: () -> Unit,
    onLogPastShift: () -> Unit,
    onLogOrder: () -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val cardGradient = remember(primaryColor, surfaceColor) {
        Brush.linearGradient(
            colors = listOf(
                primaryColor.copy(alpha = 0.12f),
                surfaceColor
            )
        )
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
        border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardGradient)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "No Active Shift",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = if (hasAnyShift) {
                    "Your 7-day average is ${Formatters.formatHourlyCents(metricsHourlyCents)} (${Formatters.formatCents(metricsTotalCents)} earned)."
                } else {
                    "Clock in to start tracking your live hourly average, tips, and quests."
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onStartShift,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("start_live_shift_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Start Shift")
                }
                OutlinedButton(
                    onClick = onLogPastShift,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("log_past_shift_button")
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Missed Shift")
                }
            }

            AnimatedVisibility(visible = hasAnyShift) {
                OutlinedButton(
                    onClick = onLogOrder,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("idle_log_order_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Order to Recent Shift")
                }
            }
        }
    }
}
