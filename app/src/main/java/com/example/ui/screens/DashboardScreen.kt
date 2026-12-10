package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DailyTrendPoint
import com.example.model.Formatters
import com.example.model.MetricsCalculator
import com.example.model.PlatformBreakdown
import com.example.model.TimeFilterPreset
import com.example.model.VaultSummary
import com.example.model.VaultTransaction
import com.example.ui.components.EmptyShiftCard
import com.example.ui.components.KpiTile
import com.example.ui.components.PlatformBadge
import com.example.ui.components.TimeFilterBar
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularHeroNumberStyle
import com.example.ui.theme.TabularMetricStyle
import com.example.ui.theme.TabularSmallStyle
import com.example.viewmodel.ShiftPulseDashboardData
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    data: ShiftPulseDashboardData,
    onSelectFilterPreset: (TimeFilterPreset) -> Unit,
    onOpenCustomFilter: () -> Unit,
    onOpenExportPdf: () -> Unit,
    onStartShiftClick: () -> Unit,
    onQuickStoreVault: (amountCents: Long) -> Unit,
    onOpenStoreVaultDialog: () -> Unit,
    onOpenDisburseVaultDialog: () -> Unit,
    onOpenVaultLedger: () -> Unit,
    onEditVaultTransaction: (VaultTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val metrics = data.filteredMetrics
    val filterSummary = remember(data.dateTimeFilter) {
        MetricsCalculator.formatFilterSummary(data.dateTimeFilter)
    }
    var selectedDayIndex by remember(data.dateTimeFilter, metrics.dailyTrends.size) {
        mutableIntStateOf((metrics.dailyTrends.size - 1).coerceAtLeast(0))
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
            item(key = "time_filter_bar", contentType = "filter_bar") {
                TimeFilterBar(
                    filter = data.dateTimeFilter,
                    onSelectPreset = onSelectFilterPreset,
                    onOpenCustomFilter = onOpenCustomFilter,
                    onOpenExportPdf = onOpenExportPdf
                )
            }

            item(key = "hero_summary", contentType = "hero_card") {
                val surfaceColor = MaterialTheme.colorScheme.surface
                val heroGradient = remember(semanticColors.basePay, surfaceColor) {
                    Brush.linearGradient(
                        colors = listOf(
                            semanticColors.basePay.copy(alpha = 0.14f),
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
                            .background(heroGradient)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = filterSummary.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = semanticColors.basePay.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = Formatters.formatHourlyCents(metrics.hourlyAverageCents),
                                    style = TabularSmallStyle,
                                    color = semanticColors.basePay,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = Formatters.formatCents(metrics.totalEarningsCents),
                            style = TabularHeroNumberStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${Formatters.formatHoursDecimal(metrics.totalHoursWorked)} worked",
                                style = MaterialTheme.typography.bodyMedium,
                                color = semanticColors.questCyan
                            )
                            Text(
                                text = "${metrics.totalShifts} shifts • ${metrics.totalOrders} orders",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item(key = "kpi_grid", contentType = "kpi_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = "Avg Hourly",
                        value = Formatters.formatHourlyCents(metrics.hourlyAverageCents),
                        accentColor = semanticColors.basePay,
                        subtitle = "Incl. tips & quests",
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Avg Tip / Drop",
                        value = Formatters.formatCents(metrics.averageTipCents),
                        accentColor = semanticColors.tipGold,
                        subtitle = "Tips ${Formatters.formatCents(metrics.totalTipsCents)}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "savings_vault_card", contentType = "vault_card") {
                SavingsVaultCard(
                    vault = data.vaultSummary,
                    todayEarnedCents = data.todayEarnedCents,
                    onQuickStoreVault = onQuickStoreVault,
                    onOpenStoreVaultDialog = onOpenStoreVaultDialog,
                    onOpenDisburseVaultDialog = onOpenDisburseVaultDialog,
                    onOpenVaultLedger = onOpenVaultLedger,
                    onEditVaultTransaction = onEditVaultTransaction
                )
            }

            if (data.shifts.isEmpty() && data.orders.isEmpty() && data.quests.isEmpty()) {
                item(key = "dashboard_empty", contentType = "empty_card") {
                    EmptyShiftCard(
                        title = "Your earnings telemetry starts here",
                        subtitle = "Log your first shift and delivery tips to unlock daily earnings trends and hours worked charts.",
                        actionLabel = "Start First Shift",
                        onAction = onStartShiftClick
                    )
                }
            } else {
                item(key = "daily_earnings_chart", contentType = "chart_card") {
                    DailyEarningsTrendCard(
                        points = metrics.dailyTrends,
                        selectedIndex = selectedDayIndex.coerceIn(0, (metrics.dailyTrends.size - 1).coerceAtLeast(0)),
                        onSelectDay = { selectedDayIndex = it }
                    )
                }

                item(key = "daily_hours_chart", contentType = "chart_card") {
                    DailyHoursWorkedCard(
                        points = metrics.dailyTrends,
                        selectedIndex = selectedDayIndex.coerceIn(0, (metrics.dailyTrends.size - 1).coerceAtLeast(0)),
                        onSelectDay = { selectedDayIndex = it }
                    )
                }

                item(key = "composition_card", contentType = "composition_card") {
                    EarningsCompositionCard(
                        basePayCents = metrics.totalBasePayCents,
                        tipCents = metrics.totalTipsCents,
                        questBonusCents = metrics.totalQuestBonusCents
                    )
                }

                if (metrics.platformBreakdown.isNotEmpty()) {
                    item(key = "platform_breakdown", contentType = "breakdown_card") {
                        PlatformBreakdownCard(items = metrics.platformBreakdown)
                    }
                }
            }

            item(key = "bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }
}

@Composable
private fun DailyEarningsTrendCard(
    points: List<DailyTrendPoint>,
    selectedIndex: Int,
    onSelectDay: (Int) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val selectedPoint = points.getOrNull(selectedIndex)
    val maxTotalCents = remember(points) {
        max(1000L, points.maxOfOrNull { it.totalCents } ?: 1000L)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Daily Earnings Trend",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap a bar to inspect daily breakdown",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (selectedPoint != null) {
                    Text(
                        text = Formatters.formatCents(selectedPoint.totalCents),
                        style = TabularMetricStyle,
                        color = semanticColors.basePay
                    )
                }
            }

            if (selectedPoint != null) {
                Surface(
                    color = semanticColors.cardElevated,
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
                            text = selectedPoint.fullDateLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Base ${Formatters.formatCents(selectedPoint.basePayCents)}",
                                style = TabularSmallStyle,
                                color = semanticColors.basePay
                            )
                            Text(
                                text = "Tips ${Formatters.formatCents(selectedPoint.tipCents)}",
                                style = TabularSmallStyle,
                                color = semanticColors.tipGold
                            )
                            if (selectedPoint.questBonusCents > 0) {
                                Text(
                                    text = "Bonus ${Formatters.formatCents(selectedPoint.questBonusCents)}",
                                    style = TabularSmallStyle,
                                    color = semanticColors.questCyan
                                )
                            }
                        }
                    }
                }
            }

            val gridColor = semanticColors.subtleBorder.copy(alpha = 0.4f)
            val baseColor = semanticColors.basePay
            val tipColor = semanticColors.tipGold
            val questColor = semanticColors.questCyan
            val highlightColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .pointerInput(points.size) {
                        detectTapGestures { offset ->
                            if (points.isNotEmpty() && size.width > 0) {
                                val slotWidth = size.width.toFloat() / points.size
                                val tapped = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                                onSelectDay(tapped)
                            }
                        }
                    }
            ) {
                if (points.isEmpty()) return@Canvas
                val chartHeight = size.height
                val slotWidth = size.width / points.size
                val barWidth = (slotWidth * 0.56f).coerceIn(8f, 44f)

                for (i in 1..4) {
                    val fraction = i * 0.25f
                    val y = chartHeight * (1f - fraction)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                points.forEachIndexed { idx, point ->
                    val xCenter = slotWidth * idx + slotWidth / 2f
                    val barLeft = xCenter - barWidth / 2f

                    if (idx == selectedIndex) {
                        drawRoundRect(
                            color = highlightColor,
                            topLeft = Offset(slotWidth * idx + 2f, 0f),
                            size = Size((slotWidth - 4f).coerceAtLeast(1f), chartHeight),
                            cornerRadius = CornerRadius(8.dp.toPx())
                        )
                    }

                    val totalHeight = (point.totalCents.toFloat() / maxTotalCents.toFloat()) * (chartHeight - 10f)
                    if (totalHeight > 1f) {
                        val baseH = (point.basePayCents.toFloat() / maxTotalCents.toFloat()) * (chartHeight - 10f)
                        val tipH = (point.tipCents.toFloat() / maxTotalCents.toFloat()) * (chartHeight - 10f)
                        val questH = (point.questBonusCents.toFloat() / maxTotalCents.toFloat()) * (chartHeight - 10f)

                        var currentBottom = chartHeight
                        if (baseH > 0f) {
                            drawRoundRect(
                                color = baseColor,
                                topLeft = Offset(barLeft, currentBottom - baseH),
                                size = Size(barWidth, baseH),
                                cornerRadius = CornerRadius(4.dp.toPx())
                            )
                            currentBottom -= baseH
                        }
                        if (tipH > 0f) {
                            drawRoundRect(
                                color = tipColor,
                                topLeft = Offset(barLeft, currentBottom - tipH),
                                size = Size(barWidth, tipH),
                                cornerRadius = CornerRadius(4.dp.toPx())
                            )
                            currentBottom -= tipH
                        }
                        if (questH > 0f) {
                            drawRoundRect(
                                color = questColor,
                                topLeft = Offset(barLeft, currentBottom - questH),
                                size = Size(barWidth, questH),
                                cornerRadius = CornerRadius(4.dp.toPx())
                            )
                        }
                    } else {
                        drawRoundRect(
                            color = gridColor,
                            topLeft = Offset(barLeft, chartHeight - 4.dp.toPx()),
                            size = Size(barWidth, 4.dp.toPx()),
                            cornerRadius = CornerRadius(2.dp.toPx())
                        )
                    }
                }
            }

            val step = when {
                points.size <= 7 -> 1
                points.size <= 14 -> 2
                else -> 5
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                points.forEachIndexed { idx, point ->
                    if (idx % step == 0 || idx == points.lastIndex) {
                        Text(
                            text = point.dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (idx == selectedIndex) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartLegendItem(color = semanticColors.basePay, label = "Base Pay")
                ChartLegendItem(color = semanticColors.tipGold, label = "Tips")
                ChartLegendItem(color = semanticColors.questCyan, label = "Quests")
            }
        }
    }
}

@Composable
private fun DailyHoursWorkedCard(
    points: List<DailyTrendPoint>,
    selectedIndex: Int,
    onSelectDay: (Int) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val selectedPoint = points.getOrNull(selectedIndex)
    val maxHours = remember(points) {
        max(2f, points.maxOfOrNull { it.hoursWorked } ?: 2f)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Hours Worked & Daily ৳/hr",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (selectedPoint != null) {
                            "${selectedPoint.fullDateLabel}: ${Formatters.formatHoursDecimal(selectedPoint.hoursWorked.toDouble())} • ${Formatters.formatHourlyCents(selectedPoint.hourlyAverageCents)}"
                        } else {
                            "Daily shift duration"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = semanticColors.questCyan
                    )
                }
            }

            val barColor = semanticColors.questCyan
            val lineColor = semanticColors.basePay
            val gridColor = semanticColors.subtleBorder.copy(alpha = 0.4f)
            val linePath = remember { Path() }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .pointerInput(points.size) {
                        detectTapGestures { offset ->
                            if (points.isNotEmpty() && size.width > 0) {
                                val slotWidth = size.width.toFloat() / points.size
                                val tapped = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                                onSelectDay(tapped)
                            }
                        }
                    }
            ) {
                if (points.isEmpty()) return@Canvas
                val chartHeight = size.height
                val slotWidth = size.width / points.size
                val barWidth = (slotWidth * 0.45f).coerceIn(6f, 36f)

                drawLine(
                    color = gridColor,
                    start = Offset(0f, chartHeight * 0.5f),
                    end = Offset(size.width, chartHeight * 0.5f),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = gridColor,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx()
                )

                linePath.reset()
                var startedLine = false

                points.forEachIndexed { idx, point ->
                    val xCenter = slotWidth * idx + slotWidth / 2f
                    val h = (point.hoursWorked / maxHours) * (chartHeight - 10f)
                    val topY = (chartHeight - h).coerceAtMost(chartHeight - 3.dp.toPx())
                    drawRoundRect(
                        color = if (idx == selectedIndex) barColor else barColor.copy(alpha = 0.55f),
                        topLeft = Offset(xCenter - barWidth / 2f, topY),
                        size = Size(barWidth, (chartHeight - topY).coerceAtLeast(3.dp.toPx())),
                        cornerRadius = CornerRadius(4.dp.toPx())
                    )

                    if (!startedLine) {
                        linePath.moveTo(xCenter, topY)
                        startedLine = true
                    } else {
                        linePath.lineTo(xCenter, topY)
                    }
                }

                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )

                points.forEachIndexed { idx, point ->
                    val xCenter = slotWidth * idx + slotWidth / 2f
                    val h = (point.hoursWorked / maxHours) * (chartHeight - 10f)
                    val topY = (chartHeight - h).coerceAtMost(chartHeight - 3.dp.toPx())
                    drawCircle(
                        color = lineColor,
                        radius = if (idx == selectedIndex) 4.5.dp.toPx() else 2.5.dp.toPx(),
                        center = Offset(xCenter, topY)
                    )
                }
            }
        }
    }
}

@Composable
private fun EarningsCompositionCard(
    basePayCents: Long,
    tipCents: Long,
    questBonusCents: Long
) {
    val semanticColors = LocalShiftPulseColors.current
    val total = (basePayCents + tipCents + questBonusCents).coerceAtLeast(1L)
    val basePct = ((basePayCents * 100.0) / total).roundToInt()
    val tipPct = ((tipCents * 100.0) / total).roundToInt()
    val questPct = (100 - basePct - tipPct).coerceAtLeast(0)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Earnings Mix",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
            ) {
                if (basePayCents > 0) {
                    Box(
                        modifier = Modifier
                            .weight(basePayCents.toFloat())
                            .fillMaxSize()
                            .background(semanticColors.basePay)
                    )
                }
                if (tipCents > 0) {
                    Box(
                        modifier = Modifier
                            .weight(tipCents.toFloat())
                            .fillMaxSize()
                            .background(semanticColors.tipGold)
                    )
                }
                if (questBonusCents > 0) {
                    Box(
                        modifier = Modifier
                            .weight(questBonusCents.toFloat())
                            .fillMaxSize()
                            .background(semanticColors.questCyan)
                    )
                }
                if (basePayCents == 0L && tipCents == 0L && questBonusCents == 0L) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(semanticColors.subtleBorder)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    ChartLegendItem(color = semanticColors.basePay, label = "Base ($basePct%)")
                    Text(Formatters.formatCents(basePayCents), style = TabularSmallStyle)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ChartLegendItem(color = semanticColors.tipGold, label = "Tips ($tipPct%)")
                    Text(Formatters.formatCents(tipCents), style = TabularSmallStyle)
                }
                Column(horizontalAlignment = Alignment.End) {
                    ChartLegendItem(color = semanticColors.questCyan, label = "Quests ($questPct%)")
                    Text(Formatters.formatCents(questBonusCents), style = TabularSmallStyle)
                }
            }
        }
    }
}

@Composable
private fun PlatformBreakdownCard(items: List<PlatformBreakdown>) {
    val semanticColors = LocalShiftPulseColors.current
    val maxPlatformCents = remember(items) {
        items.maxOfOrNull { it.totalCents }?.coerceAtLeast(1L) ?: 1L
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "By Platform",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            items.forEach { item ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlatformBadge(platform = item.platform)
                            Text(
                                text = "${item.orderCount} orders • ${Formatters.formatHoursDecimal(item.hoursWorked)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = Formatters.formatCents(item.totalCents),
                            style = TabularSmallStyle,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (item.totalCents.toFloat() / maxPlatformCents.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = semanticColors.basePay,
                        trackColor = semanticColors.cardElevated
                    )
                }
            }
        }
    }
}

@Composable
private fun SavingsVaultCard(
    vault: VaultSummary,
    todayEarnedCents: Long,
    onQuickStoreVault: (Long) -> Unit,
    onOpenStoreVaultDialog: () -> Unit,
    onOpenDisburseVaultDialog: () -> Unit,
    onOpenVaultLedger: () -> Unit,
    onEditVaultTransaction: (VaultTransaction) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val surfaceColor = MaterialTheme.colorScheme.surface
    val vaultGradient = remember(semanticColors.basePay, surfaceColor) {
        Brush.linearGradient(
            colors = listOf(
                semanticColors.basePay.copy(alpha = 0.11f),
                surfaceColor
            )
        )
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
        border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.75f)),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(vaultGradient)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        color = semanticColors.basePay.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Savings,
                            contentDescription = null,
                            tint = semanticColors.basePay,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Daily Savings Reserve",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Set aside EOD earnings for lump-sum payout",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onOpenVaultLedger,
                    modifier = Modifier.testTag("vault_ledger_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Ledger (${vault.transactions.size})")
                }
            }

            Surface(
                color = semanticColors.cardElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "AVAILABLE STORED",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (vault.todayStoredCents > 0L) {
                            Surface(
                                color = semanticColors.basePay.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Today +${Formatters.formatCents(vault.todayStoredCents)}",
                                    style = TabularSmallStyle,
                                    color = semanticColors.basePay,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Stored ${Formatters.formatCents(vault.totalStoredCents)}",
                            style = TabularSmallStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Disbursed ${Formatters.formatCents(vault.totalDisbursedCents)}",
                            style = TabularSmallStyle,
                            color = semanticColors.tipGold
                        )
                    }
                }
            }

            VaultQuickStoreSection(
                todayEarnedCents = todayEarnedCents,
                onQuickStoreVault = onQuickStoreVault,
                onOpenStoreVaultDialog = onOpenStoreVaultDialog,
                onOpenDisburseVaultDialog = onOpenDisburseVaultDialog,
                canDisburse = vault.currentBalanceCents > 0L
            )

            if (vault.transactions.isNotEmpty()) {
                HorizontalDivider(color = semanticColors.subtleBorder.copy(alpha = 0.45f))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Reserve Activity",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (vault.transactions.size > 2) {
                            TextButton(onClick = onOpenVaultLedger) {
                                Text("View All")
                            }
                        }
                    }
                    vault.transactions.take(2).forEach { tx ->
                        val isDeposit = tx.isDepositEntry()
                        val accent = if (isDeposit) semanticColors.basePay else semanticColors.tipGold
                        Surface(
                            color = semanticColors.cardElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isDeposit) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.note.ifBlank { if (isDeposit) "End of day savings" else "Disbursement" },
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
                                Text(
                                    text = "${if (isDeposit) "+" else "-"}${Formatters.formatCents(tx.amountCents)}",
                                    style = TabularSmallStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                                IconButton(
                                    onClick = { onEditVaultTransaction(tx) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit reserve entry",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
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

@Composable
private fun VaultQuickStoreSection(
    todayEarnedCents: Long,
    onQuickStoreVault: (Long) -> Unit,
    onOpenStoreVaultDialog: () -> Unit,
    onOpenDisburseVaultDialog: () -> Unit,
    canDisburse: Boolean
) {
    val focusManager = LocalFocusManager.current
    var amountInput by rememberSaveable { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }

    fun submitQuickStore() {
        val cents = Formatters.parseDollarsToCents(amountInput)
        if (cents == null || cents <= 0L) {
            inputError = "Enter an amount > ৳0"
            return
        }
        if (cents > 100_000_000L) {
            inputError = "Amount too large"
            return
        }
        inputError = null
        amountInput = ""
        focusManager.clearFocus()
        onQuickStoreVault(cents)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

        if (todayEarnedCents > 0L) {
            SuggestionChip(
                onClick = {
                    amountInput = Formatters.formatInputAmount(todayEarnedCents)
                    inputError = null
                },
                label = { Text("Fill today's earned: ${Formatters.formatCents(todayEarnedCents)}") },
                modifier = Modifier.testTag("vault_fill_today_chip")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenStoreVaultDialog,
                shape = RoundedCornerShape(12.dp),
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
                shape = RoundedCornerShape(12.dp),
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
                Spacer(modifier = Modifier.size(6.dp))
                Text("Disburse", maxLines = 1)
            }
        }
    }
}

@Composable
private fun ChartLegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
