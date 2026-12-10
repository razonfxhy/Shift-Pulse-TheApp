package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DailyTrendPoint
import com.example.model.DateTimeFilter
import com.example.model.FoodiDailyQuestSpec
import com.example.model.Formatters
import com.example.model.MetricsCalculator
import com.example.model.PlatformBreakdown
import com.example.model.TimeFilterPreset
import com.example.ui.components.EmptyShiftCard
import com.example.ui.components.FoodiSectionDivider
import com.example.ui.components.KpiTile
import com.example.ui.components.PlatformBadge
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
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val haptic = LocalHapticFeedback.current
    val metrics = data.filteredMetrics
    val isLifetime = data.dateTimeFilter.preset == TimeFilterPreset.ALL

    val nowMillis = remember(data.dateTimeFilter) { System.currentTimeMillis() }
    val dateWindowLabel = remember(data.dateTimeFilter, nowMillis) {
        val (s, e) = MetricsCalculator.resolveFilterBounds(data.dateTimeFilter, nowMillis)
        if (s != null && e != null) {
            "${Formatters.formatDayMonthShort(s)} – ${Formatters.formatDayMonthShort(e)}"
        } else {
            "All Dates"
        }
    }

    var selectedDayIndex by remember(data.dateTimeFilter, metrics.dailyTrends.size) {
        mutableIntStateOf((metrics.dailyTrends.size - 1).coerceAtLeast(0))
    }

    val totalEarnings = metrics.totalEarningsCents.coerceAtLeast(1L)
    val basePct = if (metrics.totalEarningsCents > 0L) {
        ((metrics.totalBasePayCents * 100.0) / totalEarnings).roundToInt().coerceIn(0, 100)
    } else 0
    val bonusAndTipPct = if (metrics.totalEarningsCents > 0L) {
        (100 - basePct).coerceIn(0, 100)
    } else 0

    // Today's Foodi Daily Quest completion rate for the 2nd circular gauge
    val todayKey = remember { FoodiDailyQuestSpec.dayKeyForMillis(System.currentTimeMillis()) }
    val todayDrops = (data.dailyQuestsByDayKey[todayKey]?.completedDeliveries ?: 0L).toInt()
    val todayEval = remember(data.dailyQuestTiers, todayDrops) {
        FoodiDailyQuestSpec.evaluate(data.dailyQuestTiers, todayDrops)
    }
    val questMaxBonus = data.dailyQuestTiers.maxOfOrNull { it.bonusCents }?.coerceAtLeast(1L) ?: 65000L
    val questGoalPct = ((todayEval.unlockedBonusCents * 100.0) / questMaxBonus).roundToInt().coerceIn(0, 100)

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
            contentPadding = PaddingValues(vertical = 10.dp)
        ) {
            // 1. Lifetime / Specific Top Toggle + Period & Date Range Row (Foodi Earnings Screen)
            item(key = "earnings_controls", contentType = "controls") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val lifetimeBg by animateColorAsState(
                            targetValue = if (isLifetime) MaterialTheme.colorScheme.primary else semanticColors.peachSoft,
                            label = "lifetime_bg"
                        )
                        val specificBg by animateColorAsState(
                            targetValue = if (!isLifetime) MaterialTheme.colorScheme.primary else semanticColors.peachSoft,
                            label = "specific_bg"
                        )
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectFilterPreset(TimeFilterPreset.ALL)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = lifetimeBg,
                                contentColor = if (isLifetime) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("time_filter_chip_all")
                        ) {
                            Text("Lifetime", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (isLifetime) {
                                    onSelectFilterPreset(TimeFilterPreset.SEVEN_DAYS)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = specificBg,
                                contentColor = if (!isLifetime) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("time_filter_chip_seven_days")
                        ) {
                            Text("Specific", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PeriodDropdownPill(
                            filter = data.dateTimeFilter,
                            onSelectPreset = onSelectFilterPreset,
                            onOpenCustomFilter = onOpenCustomFilter,
                            modifier = Modifier.weight(0.95f)
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, semanticColors.subtleBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.15f)
                                .height(46.dp)
                                .clickable(onClick = onOpenCustomFilter)
                                .testTag("open_custom_filter_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = dateWindowLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = semanticColors.cardElevated,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "Select custom date range",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Surface(
                            color = semanticColors.peachSoft,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(46.dp)
                                .clickable(onClick = onOpenExportPdf)
                                .testTag("export_pdf_button")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureAsPdf,
                                    contentDescription = "Export filtered PDF",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Centered Net Earnings Hero + Hourly Rate Badge
            item(key = "net_earnings_hero", contentType = "hero_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Net earnings",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = Formatters.formatTk(metrics.totalEarningsCents),
                        style = TabularHeroNumberStyle.copy(fontSize = 34.sp, lineHeight = 40.sp),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        color = semanticColors.emeraldSoft,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text(
                            text = "${Formatters.formatHourlyTk(metrics.hourlyAverageCents)} • ${Formatters.formatHoursDecimal(metrics.totalHoursWorked)}",
                            style = TabularSmallStyle,
                            color = semanticColors.basePay,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (data.shifts.isEmpty() && data.orders.isEmpty() && data.quests.isEmpty()) {
                item(key = "dashboard_empty", contentType = "empty_card") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        EmptyShiftCard(
                            title = "Your Foodi earnings start here",
                            subtitle = "Start a live shift or log deliveries & tips to visualize daily TK bars and hourly averages.",
                            actionLabel = "Start First Shift",
                            onAction = onStartShiftClick
                        )
                    }
                }
            } else {
                // 3. Foodi Signature Rounded Orange Bar Chart + Selected Day Hint
                item(key = "daily_earnings_chart", contentType = "chart_card") {
                    FoodiOrangeBarChartSection(
                        points = metrics.dailyTrends,
                        selectedIndex = selectedDayIndex.coerceIn(0, (metrics.dailyTrends.size - 1).coerceAtLeast(0)),
                        onSelectDay = { idx ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedDayIndex = idx
                        }
                    )
                }

                // 4. Two Muted Gray Stat Tiles (Orders Completed & Hourly Avg)
                item(key = "kpi_grid", contentType = "kpi_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiTile(
                            label = "Orders Completed",
                            value = "${metrics.totalOrders}",
                            accentColor = MaterialTheme.colorScheme.onSurface,
                            subtitle = "${metrics.totalShifts} shifts logged",
                            modifier = Modifier.weight(1f)
                        )
                        KpiTile(
                            label = "Hourly Average",
                            value = Formatters.formatHourlyTk(metrics.hourlyAverageCents),
                            accentColor = MaterialTheme.colorScheme.onSurface,
                            subtitle = "Avg Tip ${Formatters.formatTk(metrics.averageTipCents)}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(key = "band_1", contentType = "band") {
                    Spacer(modifier = Modifier.height(6.dp))
                    FoodiSectionDivider()
                }

                // 5. Two Circular Rate Rings (Base Fare Share & Quest Milestone Progress)
                item(key = "circular_rates", contentType = "rate_rings") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FoodiCircularRateCard(
                            percentage = basePct,
                            label = "Base Fare\nShare",
                            ringColor = semanticColors.basePay,
                            modifier = Modifier.weight(1f)
                        )
                        FoodiCircularRateCard(
                            percentage = if (todayDrops > 0) questGoalPct else bonusAndTipPct,
                            label = if (todayDrops > 0) "Daily Quest\nProgress" else "Tips & Quest\nShare",
                            ringColor = semanticColors.basePay,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 6. Hours Worked Daily Bar Strip
                item(key = "daily_hours_chart", contentType = "hours_card") {
                    HoursWorkedSummarySection(
                        points = metrics.dailyTrends,
                        selectedIndex = selectedDayIndex.coerceIn(0, (metrics.dailyTrends.size - 1).coerceAtLeast(0)),
                        onSelectDay = { selectedDayIndex = it }
                    )
                }

                item(key = "band_2", contentType = "band") {
                    FoodiSectionDivider()
                }

                // 7. "How you earned it" Breakdown List (Exact Screenshot 1 Bottom List)
                item(key = "how_you_earned", contentType = "earned_list") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = "How you earned it",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        EarnedBreakdownRow(
                            icon = Icons.Rounded.TrendingUp,
                            label = "Net fare",
                            amountText = Formatters.formatTk(metrics.totalBasePayCents)
                        )
                        HorizontalDivider(color = semanticColors.subtleBorder)
                        EarnedBreakdownRow(
                            icon = Icons.Rounded.Payments,
                            label = "Tips",
                            amountText = Formatters.formatTk(metrics.totalTipsCents)
                        )
                        HorizontalDivider(color = semanticColors.subtleBorder)
                        EarnedBreakdownRow(
                            icon = Icons.Rounded.EmojiEvents,
                            label = "Quest bonuses",
                            amountText = Formatters.formatTk(metrics.totalQuestBonusCents)
                        )
                        HorizontalDivider(color = semanticColors.subtleBorder)
                        EarnedBreakdownRow(
                            icon = Icons.Rounded.Schedule,
                            label = "Hours worked (${metrics.totalShifts} shifts)",
                            amountText = Formatters.formatHoursDecimal(metrics.totalHoursWorked)
                        )
                    }
                }

                if (metrics.platformBreakdown.size > 1) {
                    item(key = "band_3", contentType = "band") {
                        FoodiSectionDivider()
                    }
                    item(key = "platform_breakdown", contentType = "breakdown_card") {
                        PlatformBreakdownSection(items = metrics.platformBreakdown)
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
private fun PeriodDropdownPill(
    filter: DateTimeFilter,
    onSelectPreset: (TimeFilterPreset) -> Unit,
    onOpenCustomFilter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    var expanded by remember { mutableStateOf(false) }

    val label = when (filter.preset) {
        TimeFilterPreset.TODAY -> "Today"
        TimeFilterPreset.YESTERDAY -> "Yesterday"
        TimeFilterPreset.SEVEN_DAYS -> "Weekly"
        TimeFilterPreset.THIRTY_DAYS -> "Monthly"
        TimeFilterPreset.ALL -> "Lifetime"
        TimeFilterPreset.CUSTOM -> "Custom"
    }

    Box(modifier = modifier) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semanticColors.subtleBorder),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clickable { expanded = true }
                .testTag("period_dropdown_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    color = semanticColors.cardElevated,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Choose period",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            TimeFilterPreset.entries.forEach { preset ->
                val itemLabel = when (preset) {
                    TimeFilterPreset.TODAY -> "Today"
                    TimeFilterPreset.YESTERDAY -> "Yesterday"
                    TimeFilterPreset.SEVEN_DAYS -> "Weekly (7 Days)"
                    TimeFilterPreset.THIRTY_DAYS -> "Monthly (30 Days)"
                    TimeFilterPreset.ALL -> "Lifetime (All)"
                    TimeFilterPreset.CUSTOM -> "Custom Date & Time..."
                }
                DropdownMenuItem(
                    text = {
                        Text(
                            text = itemLabel,
                            fontWeight = if (filter.preset == preset) FontWeight.Bold else FontWeight.Normal,
                            color = if (filter.preset == preset) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    onClick = {
                        expanded = false
                        if (preset == TimeFilterPreset.CUSTOM) {
                            onOpenCustomFilter()
                        } else {
                            onSelectPreset(preset)
                        }
                    },
                    modifier = Modifier.testTag("period_option_${preset.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun FoodiOrangeBarChartSection(
    points: List<DailyTrendPoint>,
    selectedIndex: Int,
    onSelectDay: (Int) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val maxTotalCents = remember(points) {
        max(100_00L, points.maxOfOrNull { it.totalCents } ?: 100_00L)
    }
    val selectedPoint = points.getOrNull(selectedIndex)
    val useHorizontalScroll = points.size > 7

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val barsContainerModifier = if (useHorizontalScroll) {
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        } else {
            Modifier.fillMaxWidth()
        }

        Row(
            modifier = barsContainerModifier.padding(top = 4.dp),
            horizontalArrangement = if (useHorizontalScroll) Arrangement.spacedBy(10.dp) else Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            points.forEachIndexed { idx, point ->
                val isSelected = idx == selectedIndex
                val fraction = (point.totalCents.toFloat() / maxTotalCents.toFloat()).coerceIn(0f, 1f)
                val animatedFraction by animateFloatAsState(
                    targetValue = fraction,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "bar_height_$idx"
                )
                val barHeightDp = (118.dp * animatedFraction).coerceAtLeast(if (point.totalCents > 0) 14.dp else 6.dp)
                val weekday = remember(point.dayStartMillis) { Formatters.formatWeekdayShort(point.dayStartMillis) }
                val dayNum = remember(point.dayStartMillis) { Formatters.formatDayOfMonth(point.dayStartMillis) }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = (if (useHorizontalScroll) Modifier.width(46.dp) else Modifier.weight(1f))
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectDay(idx) }
                        .padding(vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier.height(142.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = if (point.totalCents > 0L) Formatters.formatTk(point.totalCents) else "TK 0",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .height(barHeightDp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (point.totalCents <= 0L) {
                                            semanticColors.subtleBorder
                                        } else if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                                        }
                                    )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = weekday,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                    Text(
                        text = dayNum,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tap a day to see its breakdown",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (selectedPoint != null) {
                Text(
                    text = "${selectedPoint.orderCount} orders • ${Formatters.formatHoursDecimal(selectedPoint.hoursWorked.toDouble())}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (selectedPoint != null) {
            Surface(
                color = semanticColors.peachSoft,
                shape = RoundedCornerShape(10.dp),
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
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Fare ${Formatters.formatTk(selectedPoint.basePayCents)} • Tips ${Formatters.formatTk(selectedPoint.tipCents)} • Quest ${Formatters.formatTk(selectedPoint.questBonusCents)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun FoodiCircularRateCard(
    percentage: Int,
    label: String,
    ringColor: Color,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val trackColor = semanticColors.subtleBorder
    val animatedProgress by animateFloatAsState(
        targetValue = (percentage.coerceIn(0, 100) / 100f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "ring_progress"
    )

    Surface(
        color = semanticColors.cardElevated,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(56.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 6.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    if (animatedProgress > 0f) {
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }
                Text(
                    text = "$percentage%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun HoursWorkedSummarySection(
    points: List<DailyTrendPoint>,
    selectedIndex: Int,
    onSelectDay: (Int) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val maxHours = remember(points) { max(2f, points.maxOfOrNull { it.hoursWorked } ?: 2f) }
    val selectedPoint = points.getOrNull(selectedIndex)
    val totalHours = remember(points) { points.sumOf { it.hoursWorked.toDouble() } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Hours Worked Trend",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (selectedPoint != null) {
                    "${selectedPoint.dayLabel}: ${Formatters.formatHoursDecimal(selectedPoint.hoursWorked.toDouble())} (${Formatters.formatHourlyTk(selectedPoint.hourlyAverageCents)})"
                } else {
                    Formatters.formatHoursDecimal(totalHours)
                },
                style = MaterialTheme.typography.labelMedium,
                color = semanticColors.infoBlue,
                fontWeight = FontWeight.SemiBold
            )
        }

        Surface(
            color = semanticColors.cardElevated,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                points.takeLast(7).forEachIndexed { idx, point ->
                    val actualIndex = (points.size - minOf(7, points.size)) + idx
                    val isSelected = actualIndex == selectedIndex
                    val frac = (point.hoursWorked / maxHours).coerceIn(0f, 1f)
                    val barHeight = (46.dp * frac).coerceAtLeast(if (point.hoursWorked > 0f) 8.dp else 4.dp)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectDay(actualIndex) }
                            .padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = if (point.hoursWorked > 0f) String.format(java.util.Locale.US, "%.1fh", point.hoursWorked) else "0h",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(48.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(barHeight)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (point.hoursWorked <= 0f) semanticColors.subtleBorder
                                        else if (isSelected) semanticColors.infoBlue
                                        else semanticColors.infoBlue.copy(alpha = 0.65f)
                                    )
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = Formatters.formatWeekdayShort(point.dayStartMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) semanticColors.infoBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EarnedBreakdownRow(
    icon: ImageVector,
    label: String,
    amountText: String
) {
    val semanticColors = LocalShiftPulseColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                color = semanticColors.cardElevated,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = amountText,
            style = TabularSmallStyle.copy(fontSize = 15.sp),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PlatformBreakdownSection(items: List<PlatformBreakdown>) {
    val semanticColors = LocalShiftPulseColors.current
    val maxPlatformCents = remember(items) {
        items.maxOfOrNull { it.totalCents }?.coerceAtLeast(1L) ?: 1L
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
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
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = Formatters.formatTk(item.totalCents),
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
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = semanticColors.cardElevated
                )
            }
        }
    }
}
