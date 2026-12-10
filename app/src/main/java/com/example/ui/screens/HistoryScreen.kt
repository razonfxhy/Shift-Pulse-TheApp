package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DeliveryOrder
import com.example.model.DeliveryPlatform
import com.example.model.Formatters
import com.example.model.ShiftRecord
import com.example.model.ShiftSummary
import com.example.model.TimeFilterPreset
import com.example.ui.components.EmptyShiftCard
import com.example.ui.components.OrderRowCard
import com.example.ui.components.PlatformBadge
import com.example.ui.components.TimeFilterBar
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularMetricStyle
import com.example.ui.theme.TabularSmallStyle
import com.example.viewmodel.ShiftPulseDashboardData

@Composable
fun HistoryScreen(
    data: ShiftPulseDashboardData,
    selectedPlatformFilter: String,
    onSelectPlatformFilter: (String) -> Unit,
    onSelectFilterPreset: (TimeFilterPreset) -> Unit,
    onOpenCustomFilter: () -> Unit,
    onOpenExportPdf: () -> Unit,
    onLogPastShiftClick: () -> Unit,
    onEditShiftClick: (ShiftRecord) -> Unit,
    onAddOrderToShiftClick: (String) -> Unit,
    onEditOrderClick: (DeliveryOrder) -> Unit,
    onDeleteOrderClick: (DeliveryOrder) -> Unit,
    onDeleteShiftClick: (ShiftSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val expandedShiftIds = remember { mutableStateMapOf<String, Boolean>() }
    val nowMillis = remember(data.filteredShiftSummaries) { System.currentTimeMillis() }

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

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "history_header", contentType = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Shift & Order History",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${filteredSummaries.size} shifts • $totalFilteredOrders orders shown",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onLogPastShiftClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("history_log_past_shift_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Missed Shift")
                    }
                }
            }

            item(key = "history_time_filter", contentType = "filter_bar") {
                TimeFilterBar(
                    filter = data.dateTimeFilter,
                    onSelectPreset = onSelectFilterPreset,
                    onOpenCustomFilter = onOpenCustomFilter,
                    onOpenExportPdf = onOpenExportPdf
                )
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
                    shape = RoundedCornerShape(14.dp),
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
                        label = { Text("All") }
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

            if (filteredSummaries.isEmpty() && filteredCompletedQuests.isEmpty()) {
                item(key = "history_empty", contentType = "empty_card") {
                    EmptyShiftCard(
                        title = if (data.shifts.isEmpty()) "No shifts recorded" else "No matching shifts in filter",
                        subtitle = if (data.shifts.isEmpty()) {
                            "Log a missed shift period or start a live shift to build your cloud-synced earnings history."
                        } else {
                            "Try widening your Date & Time filter or clearing the search text."
                        },
                        actionLabel = stringResource(R.string.log_past_shift),
                        onAction = onLogPastShiftClick
                    )
                }
            } else {
                filteredSummaries.forEachIndexed { index, summary ->
                    val defaultExpanded = index < 2 || summary.shift.status == ShiftRecord.STATUS_ACTIVE || searchQuery.isNotBlank()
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
                            onEditShift = { onEditShiftClick(summary.shift) },
                            onDeleteShift = { onDeleteShiftClick(summary) }
                        )
                    }

                    if (isExpanded && summary.orders.isNotEmpty()) {
                        items(
                            items = summary.orders,
                            key = { "hist_order_${it.id}" },
                            contentType = { "order_row" }
                        ) { order ->
                            OrderRowCard(
                                order = order,
                                onEdit = { onEditOrderClick(order) },
                                onDelete = { onDeleteOrderClick(order) },
                                modifier = Modifier.padding(start = 10.dp)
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
                                color = LocalShiftPulseColors.current.basePay,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "+${Formatters.formatCents(questSum)}",
                                style = TabularSmallStyle,
                                color = LocalShiftPulseColors.current.basePay,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    items(
                        items = filteredCompletedQuests,
                        key = { "hist_quest_${it.id}" },
                        contentType = { "hist_quest_row" }
                    ) { quest ->
                        val semanticColors = LocalShiftPulseColors.current
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, semanticColors.basePay.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(16.dp),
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
                                    Icon(
                                        imageVector = Icons.Rounded.EmojiEvents,
                                        contentDescription = null,
                                        tint = semanticColors.basePay,
                                        modifier = Modifier.size(20.dp)
                                    )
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
                                    text = "+${Formatters.formatCents(quest.bonusAmountCents)}",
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
                Spacer(modifier = Modifier.height(72.dp))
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
    onEditShift: () -> Unit,
    onDeleteShift: () -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val isLive = summary.shift.status == ShiftRecord.STATUS_ACTIVE
    val durationMs = summary.shift.durationMillis(nowMillis)
    val hourlyCents = summary.hourlyRateCents(nowMillis)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isLive) semanticColors.livePulse.copy(alpha = 0.5f) else semanticColors.subtleBorder.copy(alpha = 0.7f)
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand)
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
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlatformBadge(platform = summary.shift.platform)
                        if (isLive) {
                            Surface(
                                color = semanticColors.livePulse.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semanticColors.livePulse,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${Formatters.formatDateShort(summary.shift.startedAtMillis)} • ${Formatters.formatShiftWindow(summary.shift)} (${Formatters.formatDurationCompact(durationMs)})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (summary.shift.notes.isNotBlank()) {
                        Text(
                            text = summary.shift.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.formatCents(summary.totalEarnedCents),
                        style = TabularMetricStyle,
                        color = semanticColors.basePay
                    )
                    Text(
                        text = Formatters.formatHourlyCents(hourlyCents),
                        style = TabularSmallStyle,
                        color = semanticColors.tipGold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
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
                        text = "${summary.orders.size} orders • Base ${Formatters.formatCents(summary.totalBasePayCents)} • Tips ${Formatters.formatCents(summary.totalTipCents)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = onAddOrder,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("add_order_shift_${summary.shift.id}")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Order", style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(
                        onClick = onEditShift,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("edit_shift_${summary.shift.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_item),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDeleteShift,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("delete_shift_${summary.shift.id}")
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
