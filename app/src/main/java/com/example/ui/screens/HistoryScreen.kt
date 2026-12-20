package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DeliveryOrder
import com.example.model.DeliveryPlatform
import com.example.model.FoodiDailyQuestSpec
import com.example.model.Formatters
import com.example.model.MetricsCalculator
import com.example.model.ShiftRecord
import com.example.model.ShiftSummary
import com.example.model.TimeFilterPreset
import com.example.ui.components.CashVarianceBadge
import com.example.ui.components.EmptyShiftCard
import com.example.ui.components.KpiTile
import com.example.ui.components.OrderRowCard
import com.example.ui.components.PlatformBadge
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularMetricStyle
import com.example.ui.theme.TabularSmallStyle
import com.example.viewmodel.ShiftPulseDashboardData
import java.util.Calendar

@Composable
fun HistoryScreen(
    data: ShiftPulseDashboardData,
    selectedPlatformFilter: String,
    onSelectPlatformFilter: (String) -> Unit,
    onSelectFilterPreset: (TimeFilterPreset) -> Unit,
    onSelectCustomDayRange: (startMillis: Long, endMillis: Long) -> Unit,
    onOpenCustomFilter: () -> Unit,
    onOpenExportPdf: () -> Unit,
    onLogPastShiftClick: () -> Unit,
    onEditShiftClick: (ShiftRecord) -> Unit,
    onRecallShiftClick: (ShiftSummary) -> Unit,
    onAddOrderToShiftClick: (String) -> Unit,
    onEditOrderClick: (DeliveryOrder) -> Unit,
    onDeleteOrderClick: (DeliveryOrder) -> Unit,
    onDeleteShiftClick: (ShiftSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val haptic = LocalHapticFeedback.current
    var searchQuery by remember { mutableStateOf("") }
    val expandedShiftIds = remember { mutableStateMapOf<String, Boolean>() }
    val nowMillis = remember(data.filteredShiftSummaries) { System.currentTimeMillis() }

    val todayStartMillis = remember(nowMillis) { MetricsCalculator.startOfDayMillis(nowMillis) }
    val stripDays = remember(todayStartMillis) {
        val cal = Calendar.getInstance()
        cal.timeInMillis = todayStartMillis
        cal.add(Calendar.DAY_OF_YEAR, -6)
        List(7) {
            val ms = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 1)
            ms
        }
    }

    val activeStripDayStart = remember(data.dateTimeFilter, todayStartMillis) {
        when (data.dateTimeFilter.preset) {
            TimeFilterPreset.TODAY -> todayStartMillis
            TimeFilterPreset.YESTERDAY -> todayStartMillis - 86_400_000L
            TimeFilterPreset.CUSTOM -> {
                val sDay = MetricsCalculator.startOfDayMillis(data.dateTimeFilter.customStartMillis)
                val eDay = MetricsCalculator.startOfDayMillis(data.dateTimeFilter.customEndMillis)
                if (sDay == eDay) sDay else null
            }
            else -> null
        }
    }

    val headerMonthLabel = remember(activeStripDayStart, todayStartMillis) {
        Formatters.formatMonthYear(activeStripDayStart ?: todayStartMillis)
    }

    val filteredSummaries = remember(data.filteredShiftSummaries, selectedPlatformFilter, searchQuery) {
        val q = searchQuery.trim()
        data.filteredShiftSummaries.mapNotNull { summary ->
            if (selectedPlatformFilter != "All" && summary.shift.platform != selectedPlatformFilter) {
                return@mapNotNull null
            }
            if (q.isEmpty()) {
                summary
            } else {
                val shiftMatches = summary.shift.notes.contains(q, ignoreCase = true) ||
                    summary.shift.platform.contains(q, ignoreCase = true)
                val matchingOrders = summary.orders.filter {
                    it.merchantName.contains(q, ignoreCase = true)
                }
                when {
                    matchingOrders.isNotEmpty() -> summary.copy(
                        orders = matchingOrders,
                        totalBasePayCents = matchingOrders.sumOf { it.basePayCents },
                        totalTipCents = matchingOrders.sumOf { it.tipCents }
                    )
                    shiftMatches -> summary
                    else -> null
                }
            }
        }
    }

    val totalFilteredOrders = remember(filteredSummaries) {
        filteredSummaries.sumOf { it.orders.size }
    }
    val totalFilteredTipsCents = remember(filteredSummaries) {
        filteredSummaries.sumOf { it.totalTipCents }
    }
    val totalFilteredBaseCents = remember(filteredSummaries) {
        filteredSummaries.sumOf { it.totalBasePayCents }
    }

    val filteredCompletedQuests = remember(data.filteredClaimedQuests, selectedPlatformFilter, searchQuery) {
        val q = searchQuery.trim()
        data.filteredClaimedQuests.filter { quest ->
            val platformOk = selectedPlatformFilter == "All" || quest.platform == selectedPlatformFilter
            val searchOk = q.isEmpty() ||
                quest.title.contains(q, ignoreCase = true) ||
                quest.platform.contains(q, ignoreCase = true)
            platformOk && searchOk
        }
    }

    val newestOrderId = remember(filteredSummaries) {
        filteredSummaries.flatMap { it.orders }.maxByOrNull { it.completedAtMillis }?.id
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Month Dropdown + "Today" Orange Link + PDF & Missed Shift (Screenshot 4)
            item(key = "history_month_bar", contentType = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenCustomFilter)
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                            .testTag("open_custom_filter_button")
                    ) {
                        Text(
                            text = headerMonthLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Choose date range",
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Today",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectFilterPreset(TimeFilterPreset.TODAY)
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("history_today_btn")
                        )
                        Surface(
                            color = semanticColors.peachSoft,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .clickable(onClick = onOpenExportPdf)
                                .testTag("export_pdf_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = "Export PDF",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(7.dp)
                                    .size(18.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = onLogPastShiftClick,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, semanticColors.subtleBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("history_log_past_shift_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Shift", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // 2. Horizontal 7-Day Calendar Strip (Exact Screenshot 4 Day Boxes)
            item(key = "history_day_strip", contentType = "day_strip") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    stripDays.forEach { dayMs ->
                        val isSelected = activeStripDayStart == dayMs
                        val letter = Formatters.formatWeekdayShort(dayMs).firstOrNull()?.toString() ?: ""
                        val dayNum = Formatters.formatDayOfMonth(dayMs)

                        Surface(
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = if (isSelected) null else BorderStroke(1.dp, semanticColors.subtleBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val dayStart = FoodiDailyQuestSpec.dayStartMillis(dayMs)
                                    val dayEnd = FoodiDailyQuestSpec.dayEndMillis(dayStart)
                                    onSelectCustomDayRange(dayStart, dayEnd)
                                }
                                .testTag("history_day_chip_$dayNum")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = letter,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = dayNum,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // 3. Soft Mint & Peach Summary Stat Boxes (Exact Screenshot 4 Colors!)
            item(key = "history_summary_tiles", contentType = "kpi_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = "Deliveries • ${filteredSummaries.size} shifts",
                        value = "$totalFilteredOrders",
                        accentColor = MaterialTheme.colorScheme.onSurface,
                        containerColor = semanticColors.emeraldSoft,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Tips • Fare ${Formatters.formatTk(totalFilteredBaseCents)}",
                        value = Formatters.formatTk(totalFilteredTipsCents),
                        accentColor = MaterialTheme.colorScheme.onSurface,
                        containerColor = semanticColors.peachSoft,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4. Filter Range Chips + Search + Platform Filters
            item(key = "history_range_chips", contentType = "range_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimeFilterPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = data.dateTimeFilter.preset == preset && activeStripDayStart == null ||
                                (preset == TimeFilterPreset.TODAY && activeStripDayStart == todayStartMillis),
                            onClick = {
                                if (preset == TimeFilterPreset.CUSTOM) {
                                    onOpenCustomFilter()
                                } else {
                                    onSelectFilterPreset(preset)
                                }
                            },
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("time_filter_chip_${preset.name.lowercase()}")
                        )
                    }
                }
            }

            item(key = "history_search_box", contentType = "search_bar") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { if (it.length <= 60) searchQuery = it },
                    placeholder = { Text("Search restaurant or shift notes...") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input")
                )
            }

            item(key = "platform_filters", contentType = "platform_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedPlatformFilter == "All",
                        onClick = { onSelectPlatformFilter("All") },
                        label = { Text("All Platforms") }
                    )
                    DeliveryPlatform.entries.forEach { platform ->
                        FilterChip(
                            selected = selectedPlatformFilter == platform.displayName,
                            onClick = { onSelectPlatformFilter(platform.displayName) },
                            label = { Text(platform.displayName) }
                        )
                    }
                }
            }

            item(key = "all_deliveries_heading", contentType = "sub_header") {
                Text(
                    text = "All Deliveries ($totalFilteredOrders)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            if (filteredSummaries.isEmpty() && filteredCompletedQuests.isEmpty()) {
                item(key = "history_empty", contentType = "empty_card") {
                    EmptyShiftCard(
                        title = if (data.shifts.isEmpty()) "No shifts recorded" else "No deliveries in this filter",
                        subtitle = if (data.shifts.isEmpty()) {
                            "Log a missed shift period or start a live shift to build your cloud-synced history."
                        } else {
                            "Tap another day above, switch to 7D/All, or clear search."
                        },
                        actionLabel = stringResource(R.string.log_past_shift),
                        onAction = onLogPastShiftClick
                    )
                }
            } else {
                filteredSummaries.forEachIndexed { index, summary ->
                    val defaultExpanded = index < 3 || summary.shift.status == ShiftRecord.STATUS_ACTIVE || searchQuery.isNotBlank()
                    val isExpanded = expandedShiftIds[summary.shift.id] ?: defaultExpanded

                    item(key = "shift_hdr_${summary.shift.id}", contentType = "shift_header") {
                        ShiftHistoryHeaderCard(
                            summary = summary,
                            nowMillis = nowMillis,
                            isExpanded = isExpanded,
                            onToggleExpand = {
                                expandedShiftIds[summary.shift.id] = !isExpanded
                            },
                            onAddOrder = { onAddOrderToShiftClick(summary.shift.id) },
                            onRecallLive = { onRecallShiftClick(summary) },
                            onEditShift = { onEditShiftClick(summary.shift) },
                            onDeleteShift = { onDeleteShiftClick(summary) }
                        )
                    }

                    if (isExpanded && summary.orders.isNotEmpty()) {
                        itemsIndexed(
                            items = summary.orders,
                            key = { _, order -> "hist_order_${order.id}" },
                            contentType = { _, _ -> "order_row" }
                        ) { _, order ->
                            OrderRowCard(
                                order = order,
                                isLatest = order.id == newestOrderId,
                                onEdit = { onEditOrderClick(order) },
                                onDelete = { onDeleteOrderClick(order) }
                            )
                        }
                    }
                }

                if (filteredCompletedQuests.isNotEmpty()) {
                    item(key = "hist_quests_hdr", contentType = "sub_header") {
                        val questSum = filteredCompletedQuests.sumOf { it.bonusAmountCents }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Completed Quests (${filteredCompletedQuests.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = semanticColors.basePay,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "+${Formatters.formatTk(questSum)}",
                                style = TabularSmallStyle,
                                color = semanticColors.basePay,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    itemsIndexed(
                        items = filteredCompletedQuests,
                        key = { _, q -> "hist_quest_${q.id}" },
                        contentType = { _, _ -> "hist_quest_row" }
                    ) { _, quest ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, semanticColors.subtleBorder),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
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
                                            .size(34.dp)
                                            .background(semanticColors.emeraldSoft, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.EmojiEvents,
                                            contentDescription = null,
                                            tint = semanticColors.basePay,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = quest.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = buildString {
                                                append(quest.platform)
                                                append(" • ${quest.completedDeliveries} drops")
                                                quest.earnedAtMillis?.let {
                                                    append(" • ${Formatters.formatDateShort(it)}")
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = "+${Formatters.formatTk(quest.bonusAmountCents)}",
                                    style = TabularMetricStyle,
                                    color = semanticColors.basePay,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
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
private fun ShiftHistoryHeaderCard(
    summary: ShiftSummary,
    nowMillis: Long,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onAddOrder: () -> Unit,
    onRecallLive: () -> Unit,
    onEditShift: () -> Unit,
    onDeleteShift: () -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val isLive = summary.shift.status == ShiftRecord.STATUS_ACTIVE
    val durationMs = summary.shift.durationMillis(nowMillis)
    val hourlyCents = summary.hourlyRateCents(nowMillis)

    Surface(
        color = semanticColors.cardElevated,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand)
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PlatformBadge(platform = summary.shift.platform)
                        if (isLive) {
                            Surface(
                                color = semanticColors.peachSoft,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${Formatters.formatDateShort(summary.shift.startedAtMillis)} • ${Formatters.formatShiftWindow(summary.shift)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (summary.shift.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = summary.shift.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.formatTk(summary.totalEarnedCents),
                        style = TabularSmallStyle.copy(fontSize = 15.sp),
                        fontWeight = FontWeight.Bold,
                        color = semanticColors.basePay
                    )
                    Text(
                        text = "${Formatters.formatHourlyTk(hourlyCents)} • ${Formatters.formatDurationCompact(durationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (summary.orders.isNotEmpty()) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse orders" else "Expand orders",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "${summary.orders.size} drops • Fare ${Formatters.formatTk(summary.totalBasePayCents)} • Tip ${Formatters.formatTk(summary.totalTipCents)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (summary.shift.hasCashActivity()) {
                val shift = summary.shift
                val profitCents = if (shift.status == ShiftRecord.STATUS_COMPLETED && shift.netTakeHomeProfitCents != 0L) {
                    shift.netTakeHomeProfitCents
                } else {
                    summary.netTakeHomeProfitCents
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, semanticColors.frostedBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Exp ${Formatters.formatTakaInt(shift.totalExpensesCents)} • COD ${Formatters.formatTakaInt(shift.codDepositedCents)} • Net ${Formatters.formatTakaInt(profitCents)}",
                            style = TabularSmallStyle.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        shift.cashVarianceCents?.let { variance ->
                            Spacer(modifier = Modifier.width(6.dp))
                            CashVarianceBadge(varianceCents = variance)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onAddOrder,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, semanticColors.subtleBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("add_order_shift_${summary.shift.id}")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Order", style = MaterialTheme.typography.labelSmall)
                    }

                    if (!isLive) {
                        Button(
                            onClick = onRecallLive,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = semanticColors.peachSoft,
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("recall_shift_${summary.shift.id}")
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Recall Live", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEditShift,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("edit_shift_${summary.shift.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_item),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = onDeleteShift,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("delete_shift_${summary.shift.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}
