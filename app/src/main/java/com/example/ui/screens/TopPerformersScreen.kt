package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DateTimeFilter
import com.example.model.Formatters
import com.example.model.MetricsCalculator
import com.example.model.TimeFilterPreset
import com.example.model.TopDayPerformance
import com.example.model.TopRestaurantStats
import com.example.ui.components.EmptyShiftCard
import com.example.ui.components.FoodiSectionDivider
import com.example.ui.components.PlatformBadge
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularMetricStyle
import com.example.ui.theme.TabularSmallStyle
import com.example.viewmodel.ShiftPulseDashboardData

private enum class DaySortMode(val label: String, val tagSuffix: String) {
    EARNINGS("Highest Earned", "earnings"),
    ORDERS("Most Orders", "orders"),
    HOURLY("Best TK/hr", "hourly")
}

private enum class RestaurantSortMode(val label: String, val tagSuffix: String) {
    ORDERS("Most Ordered", "orders"),
    EARNINGS("Highest Earned", "earnings"),
    TIPS("Most Tips", "tips")
}

@Composable
fun TopPerformersScreen(
    data: ShiftPulseDashboardData,
    onSelectFilterPreset: (TimeFilterPreset) -> Unit,
    onOpenCustomFilter: () -> Unit,
    onOpenExportPdf: () -> Unit,
    onInspectDay: (Long) -> Unit,
    onStartShiftClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val haptic = LocalHapticFeedback.current
    val summary = data.topPerformance
    val isAllTime = data.dateTimeFilter.preset == TimeFilterPreset.ALL

    var daySortMode by rememberSaveable { mutableStateOf(DaySortMode.EARNINGS) }
    var restaurantSortMode by rememberSaveable { mutableStateOf(RestaurantSortMode.ORDERS) }
    var restaurantQuery by rememberSaveable { mutableStateOf("") }
    var showAllDays by rememberSaveable { mutableStateOf(false) }
    var showAllRestaurants by rememberSaveable { mutableStateOf(false) }

    val nowMillis = remember(data.dateTimeFilter) { System.currentTimeMillis() }
    val dateWindowLabel = remember(data.dateTimeFilter, nowMillis) {
        val (s, e) = MetricsCalculator.resolveFilterBounds(data.dateTimeFilter, nowMillis)
        if (s != null && e != null) {
            if (data.dateTimeFilter.preset == TimeFilterPreset.CUSTOM) {
                "${Formatters.formatDateTime(s)} – ${Formatters.formatDateTime(e)}"
            } else {
                "${Formatters.formatDayMonthShort(s)} – ${Formatters.formatDayMonthShort(e)}"
            }
        } else {
            "All Dates & Times"
        }
    }

    val sortedDays = remember(summary, daySortMode) {
        when (daySortMode) {
            DaySortMode.EARNINGS -> summary.topDaysByEarnings
            DaySortMode.ORDERS -> summary.topDaysByOrders
            DaySortMode.HOURLY -> summary.topDaysByHourly
        }
    }
    val visibleDays = remember(sortedDays, showAllDays) {
        if (showAllDays || sortedDays.size <= 8) sortedDays else sortedDays.take(8)
    }

    val baseRestaurants = remember(summary, restaurantSortMode) {
        when (restaurantSortMode) {
            RestaurantSortMode.ORDERS -> summary.topRestaurantsByOrders
            RestaurantSortMode.EARNINGS -> summary.topRestaurantsByEarnings
            RestaurantSortMode.TIPS -> summary.topRestaurantsByTips
        }
    }
    val filteredRestaurants = remember(baseRestaurants, restaurantQuery) {
        val q = restaurantQuery.trim()
        if (q.isEmpty()) baseRestaurants
        else baseRestaurants.filter { it.merchantName.contains(q, ignoreCase = true) }
    }
    val visibleRestaurants = remember(filteredRestaurants, showAllRestaurants) {
        if (showAllRestaurants || filteredRestaurants.size <= 12) filteredRestaurants else filteredRestaurants.take(12)
    }

    val bestDay = summary.topDaysByEarnings.firstOrNull()
    val topOrderedRestaurant = summary.topRestaurantsByOrders.firstOrNull()

    val maxDayMetricValue = remember(sortedDays, daySortMode) {
        when (daySortMode) {
            DaySortMode.EARNINGS -> (sortedDays.maxOfOrNull { it.totalEarningsCents } ?: 1L).coerceAtLeast(1L)
            DaySortMode.ORDERS -> (sortedDays.maxOfOrNull { it.orderCount.toLong() } ?: 1L).coerceAtLeast(1L)
            DaySortMode.HOURLY -> (sortedDays.maxOfOrNull { it.hourlyAverageCents } ?: 1L).coerceAtLeast(1L)
        }
    }

    val maxRestaurantMetricValue = remember(filteredRestaurants, restaurantSortMode) {
        when (restaurantSortMode) {
            RestaurantSortMode.ORDERS -> (filteredRestaurants.maxOfOrNull { it.orderCount.toLong() } ?: 1L).coerceAtLeast(1L)
            RestaurantSortMode.EARNINGS -> (filteredRestaurants.maxOfOrNull { it.totalEarnedCents } ?: 1L).coerceAtLeast(1L)
            RestaurantSortMode.TIPS -> (filteredRestaurants.maxOfOrNull { it.totalTipCents } ?: 1L).coerceAtLeast(1L)
        }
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
            contentPadding = PaddingValues(vertical = 10.dp)
        ) {
            // 1. All Time / Specific Segmented Toggle + Period Dropdown + Date/Time Window Picker
            item(key = "top_controls", contentType = "controls") {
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
                        val allTimeBg by animateColorAsState(
                            targetValue = if (isAllTime) MaterialTheme.colorScheme.primary else semanticColors.peachSoft,
                            label = "top_all_time_bg"
                        )
                        val specificBg by animateColorAsState(
                            targetValue = if (!isAllTime) MaterialTheme.colorScheme.primary else semanticColors.peachSoft,
                            label = "top_specific_bg"
                        )
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectFilterPreset(TimeFilterPreset.ALL)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = allTimeBg,
                                contentColor = if (isAllTime) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("top_filter_all_time")
                        ) {
                            Text("All Time", fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (isAllTime) {
                                    onSelectFilterPreset(TimeFilterPreset.SEVEN_DAYS)
                                } else {
                                    onOpenCustomFilter()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = specificBg,
                                contentColor = if (!isAllTime) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("top_filter_specific")
                        ) {
                            Text("Date & Time", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TopPeriodDropdownPill(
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
                                .weight(1.2f)
                                .height(46.dp)
                                .clickable(onClick = onOpenCustomFilter)
                                .testTag("top_custom_filter_button")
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
                                    style = MaterialTheme.typography.bodySmall,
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
                                            contentDescription = "Choose custom date and time",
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
                                .testTag("top_export_pdf_button")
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

                    // 2. Highlight Pair: Best Performance Day & #1 Most Ordered Restaurant
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = semanticColors.emeraldSoft,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .then(
                                    if (bestDay != null) Modifier.clickable { onInspectDay(bestDay.dayStartMillis) }
                                    else Modifier
                                )
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "BEST DAY",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semanticColors.basePay
                                )
                                Text(
                                    text = if (bestDay != null) Formatters.formatTk(bestDay.totalEarningsCents) else "TK 0",
                                    style = TabularMetricStyle.copy(fontSize = 20.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = bestDay?.fullDateLabel ?: "No shifts logged",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (bestDay != null) {
                                        "${bestDay.orderCount} orders • ${Formatters.formatHourlyTk(bestDay.hourlyAverageCents)}"
                                    } else {
                                        "Tap Specific or All Time"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            color = semanticColors.peachSoft,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "#1 RESTAURANT",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = topOrderedRestaurant?.merchantName ?: "None yet",
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (topOrderedRestaurant != null) {
                                        "${topOrderedRestaurant.orderCount} orders"
                                    } else {
                                        "0 orders"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (topOrderedRestaurant != null) {
                                        "Earned ${Formatters.formatTk(topOrderedRestaurant.totalEarnedCents)}"
                                    } else {
                                        "Log orders to rank spots"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Compact filter summary strip
                    Surface(
                        color = semanticColors.cardElevated,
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
                                text = "${summary.totalFilteredOrders} orders • ${summary.uniqueRestaurantsCount} spots • ${summary.activeDaysCount} active days",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = Formatters.formatTk(summary.totalFilteredEarningsCents),
                                style = TabularSmallStyle,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (summary.activeDaysCount == 0 && summary.uniqueRestaurantsCount == 0) {
                item(key = "top_empty", contentType = "empty_card") {
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EmptyShiftCard(
                            title = if (isAllTime) "No performance records yet" else "No records in selected filter",
                            subtitle = if (isAllTime) {
                                "Start a shift or log deliveries to rank your best days and highest-earning restaurants."
                            } else {
                                "Try switching to All Time or widening your date & time window."
                            },
                            actionLabel = if (isAllTime) "Start First Shift" else "View All Time",
                            onAction = if (isAllTime) onStartShiftClick else {
                                { onSelectFilterPreset(TimeFilterPreset.ALL) }
                            }
                        )
                    }
                }
            } else {
                item(key = "band_days", contentType = "band") {
                    Spacer(modifier = Modifier.height(14.dp))
                    FoodiSectionDivider()
                }

                // 3. Top Performance Days Header & Sort Chips
                item(key = "top_days_header", contentType = "section_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.EmojiEvents,
                                            contentDescription = null,
                                            tint = semanticColors.basePay,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Top Performance Days",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "Tap any day to open its shifts & orders",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                color = semanticColors.cardElevated,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "${sortedDays.size} days",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DaySortMode.entries.forEach { mode ->
                                val selected = daySortMode == mode
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        daySortMode = mode
                                    },
                                    label = { Text(mode.label, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = semanticColors.peachSoft,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("top_days_sort_${mode.tagSuffix}")
                                )
                            }
                        }
                    }
                }

                itemsIndexed(
                    items = visibleDays,
                    key = { _, day -> "day_${day.dayStartMillis}" },
                    contentType = { _, _ -> "top_day_card" }
                ) { index, day ->
                    val fraction = when (daySortMode) {
                        DaySortMode.EARNINGS -> (day.totalEarningsCents.toFloat() / maxDayMetricValue.toFloat())
                        DaySortMode.ORDERS -> (day.orderCount.toFloat() / maxDayMetricValue.toFloat())
                        DaySortMode.HOURLY -> (day.hourlyAverageCents.toFloat() / maxDayMetricValue.toFloat())
                    }.coerceIn(0f, 1f)

                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                        TopDayPerformanceCard(
                            rank = index + 1,
                            day = day,
                            sortMode = daySortMode,
                            progressFraction = fraction,
                            onClick = { onInspectDay(day.dayStartMillis) },
                            modifier = Modifier.testTag("top_day_card_$index")
                        )
                    }
                }

                if (sortedDays.size > 8) {
                    item(key = "toggle_all_days", contentType = "toggle_button") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showAllDays = !showAllDays },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("toggle_all_days_button")
                            ) {
                                Text(
                                    text = if (showAllDays) "Show top 8 days" else "Show all ${sortedDays.size} days",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                item(key = "band_restaurants", contentType = "band") {
                    Spacer(modifier = Modifier.height(10.dp))
                    FoodiSectionDivider()
                }

                // 4. Top Restaurants Header + Search + Sort Chips
                item(key = "top_restaurants_header", contentType = "section_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                    color = semanticColors.peachSoft,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Storefront,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Top Restaurants",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "Ranked by order volume, earnings & tips",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                color = semanticColors.cardElevated,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "${filteredRestaurants.size} spots",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = restaurantQuery,
                            onValueChange = { restaurantQuery = it },
                            placeholder = { Text("Search restaurant name...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null
                                )
                            },
                            trailingIcon = {
                                if (restaurantQuery.isNotEmpty()) {
                                    IconButton(onClick = { restaurantQuery = "" }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear search"
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("top_restaurants_search_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RestaurantSortMode.entries.forEach { mode ->
                                val selected = restaurantSortMode == mode
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        restaurantSortMode = mode
                                    },
                                    label = { Text(mode.label, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = semanticColors.peachSoft,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("top_restaurants_sort_${mode.tagSuffix}")
                                )
                            }
                        }
                    }
                }

                if (visibleRestaurants.isEmpty()) {
                    item(key = "restaurants_no_match", contentType = "empty_search") {
                        Surface(
                            color = semanticColors.cardElevated,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (restaurantQuery.isNotBlank()) {
                                    "No restaurants matching \"$restaurantQuery\" in this filter."
                                } else {
                                    "No named restaurant deliveries logged in this filter."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = visibleRestaurants,
                        key = { _, r -> "rest_${r.merchantName.lowercase()}" },
                        contentType = { _, _ -> "top_restaurant_card" }
                    ) { index, restaurant ->
                        val fraction = when (restaurantSortMode) {
                            RestaurantSortMode.ORDERS -> (restaurant.orderCount.toFloat() / maxRestaurantMetricValue.toFloat())
                            RestaurantSortMode.EARNINGS -> (restaurant.totalEarnedCents.toFloat() / maxRestaurantMetricValue.toFloat())
                            RestaurantSortMode.TIPS -> (restaurant.totalTipCents.toFloat() / maxRestaurantMetricValue.toFloat())
                        }.coerceIn(0f, 1f)

                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                            TopRestaurantCard(
                                rank = index + 1,
                                stats = restaurant,
                                sortMode = restaurantSortMode,
                                progressFraction = fraction,
                                modifier = Modifier.testTag("top_restaurant_card_$index")
                            )
                        }
                    }

                    if (filteredRestaurants.size > 12) {
                        item(key = "toggle_all_restaurants", contentType = "toggle_button") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showAllRestaurants = !showAllRestaurants },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("toggle_all_restaurants_button")
                                ) {
                                    Text(
                                        text = if (showAllRestaurants) "Show top 12 restaurants" else "Show all ${filteredRestaurants.size} restaurants",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "top_bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }
}

@Composable
private fun TopPeriodDropdownPill(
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
        TimeFilterPreset.ALL -> "All Time"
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
                .testTag("top_period_dropdown_button")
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
                    TimeFilterPreset.ALL -> "All Time"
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
                    modifier = Modifier.testTag("top_period_option_${preset.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun TopDayPerformanceCard(
    rank: Int,
    day: TopDayPerformance,
    sortMode: DaySortMode,
    progressFraction: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val rankBg: Color
    val rankFg: Color
    when (rank) {
        1 -> {
            rankBg = MaterialTheme.colorScheme.primary
            rankFg = MaterialTheme.colorScheme.onPrimary
        }
        2 -> {
            rankBg = semanticColors.basePay
            rankFg = Color.White
        }
        3 -> {
            rankBg = semanticColors.infoBlue
            rankFg = Color.White
        }
        else -> {
            rankBg = semanticColors.cardElevated
            rankFg = MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    val barColor = when (sortMode) {
        DaySortMode.EARNINGS -> semanticColors.basePay
        DaySortMode.ORDERS -> MaterialTheme.colorScheme.primary
        DaySortMode.HOURLY -> semanticColors.infoBlue
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (rank == 1) 1.5.dp else 1.dp,
            color = if (rank == 1) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else semanticColors.subtleBorder
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = rankBg,
                    shape = CircleShape,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "#$rank",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = rankFg
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = day.fullDateLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (rank == 1) {
                            Surface(
                                color = semanticColors.emeraldSoft,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = when (sortMode) {
                                        DaySortMode.EARNINGS -> "Peak Day"
                                        DaySortMode.ORDERS -> "Most Drops"
                                        DaySortMode.HOURLY -> "Fastest TK/hr"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = semanticColors.basePay,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${day.orderCount} orders • ${day.shiftCount} shifts (${Formatters.formatDurationCompact(day.durationMillis)}) • ${Formatters.formatHourlyTk(day.hourlyAverageCents)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.formatTk(day.totalEarningsCents),
                        style = TabularSmallStyle.copy(fontSize = 15.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (day.averageOrderCents > 0L) {
                        Text(
                            text = "Avg ${Formatters.formatTk(day.averageOrderCents)}/drop",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = barColor,
                trackColor = semanticColors.cardElevated
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Fare ${Formatters.formatTk(day.basePayCents)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (day.tipCents > 0L) {
                    Text(
                        text = "Tips ${Formatters.formatTk(day.tipCents)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (day.questBonusCents > 0L) {
                    Text(
                        text = "Quest ${Formatters.formatTk(day.questBonusCents)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = semanticColors.basePay
                    )
                }
            }
        }
    }
}

@Composable
private fun TopRestaurantCard(
    rank: Int,
    stats: TopRestaurantStats,
    sortMode: RestaurantSortMode,
    progressFraction: Float,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val rankBg: Color
    val rankFg: Color
    when (rank) {
        1 -> {
            rankBg = MaterialTheme.colorScheme.primary
            rankFg = MaterialTheme.colorScheme.onPrimary
        }
        2 -> {
            rankBg = semanticColors.basePay
            rankFg = Color.White
        }
        3 -> {
            rankBg = semanticColors.infoBlue
            rankFg = Color.White
        }
        else -> {
            rankBg = semanticColors.cardElevated
            rankFg = MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    val barColor = when (sortMode) {
        RestaurantSortMode.ORDERS -> MaterialTheme.colorScheme.primary
        RestaurantSortMode.EARNINGS -> semanticColors.basePay
        RestaurantSortMode.TIPS -> semanticColors.tipGold
    }

    val primaryPlatform = stats.platforms.firstOrNull()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (rank == 1) 1.5.dp else 1.dp,
            color = if (rank == 1) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else semanticColors.subtleBorder
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = rankBg,
                    shape = CircleShape,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "#$rank",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = rankFg
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stats.merchantName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (rank == 1) {
                            Surface(
                                color = semanticColors.peachSoft,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = when (sortMode) {
                                        RestaurantSortMode.ORDERS -> "Most Ordered"
                                        RestaurantSortMode.EARNINGS -> "Top Earner"
                                        RestaurantSortMode.TIPS -> "Top Tipped"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        } else if (primaryPlatform != null && !primaryPlatform.equals("Foodi", ignoreCase = true)) {
                            PlatformBadge(platform = primaryPlatform)
                        }
                    }

                    Text(
                        text = "Avg ${Formatters.formatTk(stats.averageOrderCents)}/order • Last ${Formatters.formatDayMonthShort(stats.lastOrderAtMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Surface(
                        color = semanticColors.peachSoft,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (stats.orderCount == 1) "1 order" else "${stats.orderCount} orders",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = Formatters.formatTk(stats.totalEarnedCents),
                        style = TabularSmallStyle.copy(fontSize = 15.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = barColor,
                trackColor = semanticColors.cardElevated
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Fare ${Formatters.formatTk(stats.totalBasePayCents)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (stats.totalTipCents > 0L) {
                    Text(
                        text = "Tips ${Formatters.formatTk(stats.totalTipCents)} (${stats.tippedOrderCount} tipped)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = semanticColors.basePay
                    )
                }
            }
        }
    }
}
