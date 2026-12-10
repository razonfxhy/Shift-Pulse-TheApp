package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.model.DailyQuestEvaluation
import com.example.model.DailyQuestTier
import com.example.model.FoodiDailyQuestSpec
import com.example.model.Formatters
import com.example.model.MetricsCalculator
import com.example.model.QuestBonus
import com.example.ui.components.EmptyShiftCard
import com.example.ui.components.FoodiSectionDivider
import com.example.ui.components.KpiTile
import com.example.ui.components.PlatformBadge
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularMetricStyle
import com.example.ui.theme.TabularSmallStyle
import com.example.viewmodel.ShiftPulseDashboardData
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestsScreen(
    data: ShiftPulseDashboardData,
    onEditDailyGoalsClick: () -> Unit,
    onAdjustDailyDrops: (dayMillis: Long, currentDrops: Int, delta: Int) -> Unit,
    onSyncDailyFromOrders: (dayMillis: Long) -> Unit,
    onAddQuestClick: () -> Unit,
    onEditQuestClick: (QuestBonus) -> Unit,
    onIncrementQuest: (QuestBonus) -> Unit,
    onClaimQuest: (QuestBonus) -> Unit,
    onDeleteQuest: (QuestBonus) -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var selectedDayMillis by remember {
        mutableLongStateOf(MetricsCalculator.startOfDayMillis(System.currentTimeMillis()))
    }
    var showDayPicker by remember { mutableStateOf(false) }

    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(30_000L)
        }
    }

    val selectedDayKey = remember(selectedDayMillis) {
        FoodiDailyQuestSpec.dayKeyForMillis(selectedDayMillis)
    }
    val todayDayKey = remember(nowMillis) { FoodiDailyQuestSpec.dayKeyForMillis(nowMillis) }
    val isToday = selectedDayKey == todayDayKey
    val dayQuest = data.dailyQuestsByDayKey[selectedDayKey]
    val dayDrops = (dayQuest?.completedDeliveries ?: 0L).toInt()
    val dailyEval = remember(data.dailyQuestTiers, dayDrops) {
        FoodiDailyQuestSpec.evaluate(data.dailyQuestTiers, dayDrops)
    }
    val dayOrderCount = remember(data.orders, selectedDayMillis) {
        val start = FoodiDailyQuestSpec.dayStartMillis(selectedDayMillis)
        val end = FoodiDailyQuestSpec.dayEndMillis(start)
        data.orders.count { it.completedAtMillis in start..end }
    }

    val activeCustomQuests = remember(data.quests) {
        data.quests.filter { !it.isDailyLadder && it.status != QuestBonus.STATUS_CLAIMED }
    }
    val completedQuests = remember(data.quests) {
        data.quests
            .filter { it.status == QuestBonus.STATUS_CLAIMED }
            .sortedByDescending { it.earnedAtMillis ?: FoodiDailyQuestSpec.dayMillisFromKey(it.dayKey) ?: 0L }
    }
    val totalClaimedAllCents = remember(completedQuests) {
        completedQuests.sumOf { it.bonusAmountCents }
    }

    val maxTierBonusCents = remember(data.dailyQuestTiers) {
        data.dailyQuestTiers.maxOfOrNull { it.bonusCents }?.coerceAtLeast(1L) ?: 65000L
    }
    val goalProgressFraction = remember(dailyEval, maxTierBonusCents) {
        if (dailyEval.maxTargetDrops <= 0) 0f
        else (dailyEval.completedDrops.toFloat() / dailyEval.maxTargetDrops.toFloat()).coerceIn(0f, 1f)
    }
    val goalPercent = remember(dailyEval, maxTierBonusCents) {
        if (dailyEval.unlockedBonusCents > 0L) {
            ((dailyEval.unlockedBonusCents * 100.0) / maxTierBonusCents).roundToInt().coerceIn(0, 100)
        } else {
            (goalProgressFraction * 100f).roundToInt().coerceIn(0, 100)
        }
    }

    val countdownText = remember(selectedDayMillis, nowMillis, isToday) {
        val dayEnd = FoodiDailyQuestSpec.dayEndMillis(selectedDayMillis)
        val dayStart = FoodiDailyQuestSpec.dayStartMillis(selectedDayMillis)
        when {
            isToday -> {
                val remMs = (dayEnd - nowMillis).coerceAtLeast(0L)
                val hrs = remMs / 3_600_000L
                val mins = (remMs % 3_600_000L) / 60_000L
                "Ends in $hrs hours $mins minutes"
            }
            nowMillis > dayEnd -> "Daily window completed"
            else -> "Starts ${Formatters.formatQuestBannerDate(dayStart)}"
        }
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
            contentPadding = PaddingValues(vertical = 10.dp)
        ) {
            // 1. Foodi Quest Details Header: Delivery badge + Ongoing/Completed pill + Quest title + Time window box
            item(key = "quest_details_header", contentType = "quest_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = semanticColors.cardElevated,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Inventory2,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Delivery",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = semanticColors.cardElevated,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .clickable(onClick = onEditDailyGoalsClick)
                                    .testTag("edit_daily_goals_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Edit Goals",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            val statusBg = if (dailyEval.nextTier == null && dayDrops > 0) {
                                semanticColors.emeraldSoft
                            } else {
                                semanticColors.infoBlueSoft
                            }
                            val statusTextColor = if (dailyEval.nextTier == null && dayDrops > 0) {
                                semanticColors.basePay
                            } else {
                                semanticColors.infoBlue
                            }
                            val statusLabel = when {
                                dailyEval.nextTier == null && dayDrops > 0 -> "Completed"
                                isToday -> "Ongoing"
                                else -> "Recorded"
                            }
                            Surface(
                                color = statusBg,
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = statusTextColor,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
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
                            text = "Daily Quest ${Formatters.formatDateShort(selectedDayMillis)}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedDayMillis -= 86_400_000L
                                },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Previous day"
                                )
                            }
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedDayMillis += 86_400_000L
                                },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Next day"
                                )
                            }
                        }
                    }

                    // Muted gray schedule box matching Screenshot 2
                    Surface(
                        color = semanticColors.cardElevated,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDayPicker = true }
                            .testTag("daily_quest_date_btn")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                val bannerDate = Formatters.formatQuestBannerDate(selectedDayMillis)
                                Text(
                                    text = "$bannerDate, 12:00 AM – $bannerDate, 11:59 PM",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = countdownText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            item(key = "band_1", contentType = "band") {
                FoodiSectionDivider()
            }

            // 2. Conditions + Fast Drop Counter Controls
            item(key = "quest_conditions_controls", contentType = "conditions") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Conditions & Drop Counter",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    ConditionInfoRow(text = "Daily Window 12:00 AM – 11:59 PM (${data.dailyQuestTiers.size} editable tiers)")
                    ConditionInfoRow(text = "Max Daily Tier ${dailyEval.maxTargetDrops} orders for ${Formatters.formatTk(maxTierBonusCents)}")

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (dayDrops > 0) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onAdjustDailyDrops(selectedDayMillis, dayDrops, -1)
                                }
                            },
                            enabled = dayDrops > 0,
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, semanticColors.subtleBorder),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("daily_quest_minus_button")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease drops", modifier = Modifier.size(18.dp))
                        }
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onAdjustDailyDrops(selectedDayMillis, dayDrops, 1)
                            },
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("daily_quest_plus_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("+1 Drop", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSyncDailyFromOrders(selectedDayMillis)
                            },
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, semanticColors.subtleBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("sync_daily_orders_button")
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sync ($dayOrderCount)", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            item(key = "band_2", contentType = "band") {
                FoodiSectionDivider()
            }

            // 3. Goal Completed Section + Emerald Progress Bar + 2x2 Muted Stat Grid (Exact Screenshot 2)
            item(key = "goal_completed_section", contentType = "goal_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Goal completed",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$goalPercent% of 100%",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    LinearProgressIndicator(
                        progress = {
                            if (dailyEval.unlockedBonusCents > 0L) {
                                (dailyEval.unlockedBonusCents.toFloat() / maxTierBonusCents.toFloat()).coerceIn(0f, 1f)
                            } else {
                                goalProgressFraction.coerceAtLeast(if (dayDrops > 0) 0.05f else 0f)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = semanticColors.basePay,
                        trackColor = semanticColors.subtleBorder
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = Formatters.formatTk(dailyEval.unlockedBonusCents),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = Formatters.formatTk(maxTierBonusCents),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // 2x2 Grid matching Screenshot 2
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiTile(
                            label = "Orders completed",
                            value = "${dailyEval.completedDrops}",
                            accentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        KpiTile(
                            label = "Quest earnings",
                            value = Formatters.formatTk(dailyEval.unlockedBonusCents),
                            accentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val next = dailyEval.nextTier
                        KpiTile(
                            label = "Next milestone",
                            value = if (next != null) "${next.targetDrops} orders" else "Max reached",
                            accentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        KpiTile(
                            label = "Completed quests",
                            value = Formatters.formatTk(totalClaimedAllCents),
                            accentColor = semanticColors.basePay,
                            subtitle = "${completedQuests.size} days & campaigns",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item(key = "band_3", contentType = "band") {
                FoodiSectionDivider()
            }

            // 4. "Your progress" Vertical Milestone List (Exact Screenshot 2 Bottom Checklist!)
            item(key = "your_progress_section", contentType = "progress_list") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Your progress",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    data.dailyQuestTiers.forEach { tier ->
                        val reached = dailyEval.completedDrops >= tier.targetDrops
                        val isNext = dailyEval.nextTier?.targetDrops == tier.targetDrops
                        FoodiMilestoneRow(
                            tier = tier,
                            reached = reached,
                            isNext = isNext
                        )
                    }
                }
            }

            item(key = "band_4", contentType = "band") {
                FoodiSectionDivider()
            }

            // 5. Custom & Completed Quests Section
            item(key = "custom_quest_header", contentType = "section_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Completed & Campaign Quests",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${completedQuests.size} completed • ${activeCustomQuests.size} active campaigns",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onAddQuestClick,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, semanticColors.subtleBorder),
                        modifier = Modifier.testTag("add_quest_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.add_quest))
                    }
                }
            }

            if (activeCustomQuests.isNotEmpty()) {
                item(key = "active_quests_label", contentType = "sub_label") {
                    Text(
                        text = "Active Campaign Quests (${activeCustomQuests.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
                items(activeCustomQuests, key = { it.id }, contentType = { "quest_card" }) { quest ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        QuestCard(
                            quest = quest,
                            onEdit = { onEditQuestClick(quest) },
                            onIncrement = { onIncrementQuest(quest) },
                            onClaim = { onClaimQuest(quest) },
                            onDelete = { onDeleteQuest(quest) }
                        )
                    }
                }
            }

            if (completedQuests.isNotEmpty()) {
                item(key = "completed_quests_label", contentType = "sub_label") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .testTag("completed_quests_section"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Completed Quests (${completedQuests.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = semanticColors.basePay,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = Formatters.formatTk(totalClaimedAllCents),
                            style = TabularSmallStyle,
                            color = semanticColors.basePay,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                items(completedQuests, key = { it.id }, contentType = { "completed_quest_card" }) { quest ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        if (quest.isDailyLadder) {
                            val questDayMillis = FoodiDailyQuestSpec.dayMillisFromKey(quest.dayKey)
                                ?: quest.earnedAtMillis?.let { MetricsCalculator.startOfDayMillis(it) }
                            CompletedDailyQuestCard(
                                quest = quest,
                                tiers = data.dailyQuestTiers,
                                onInspectDay = {
                                    if (questDayMillis != null) {
                                        selectedDayMillis = questDayMillis
                                        scope.launch { listState.animateScrollToItem(0) }
                                    }
                                },
                                onDelete = { onDeleteQuest(quest) }
                            )
                        } else {
                            QuestCard(
                                quest = quest,
                                onEdit = { onEditQuestClick(quest) },
                                onIncrement = {},
                                onClaim = {},
                                onDelete = { onDeleteQuest(quest) }
                            )
                        }
                    }
                }
            }

            if (activeCustomQuests.isEmpty() && completedQuests.isEmpty()) {
                item(key = "quests_empty", contentType = "empty_card") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        EmptyShiftCard(
                            title = "No completed or campaign quests yet",
                            subtitle = "Reach 4+ drops above (12:00 AM – 11:59 PM) or tap New Quest for weekend campaigns.",
                            actionLabel = stringResource(R.string.add_quest),
                            onAction = onAddQuestClick
                        )
                    }
                }
            }

            item(key = "bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(76.dp))
            }
        }
    }

    if (showDayPicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.localMillisToUtcPickerDateMillis(selectedDayMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showDayPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedUtc ->
                            selectedDayMillis = MetricsCalculator.startOfDayMillis(
                                Formatters.mergeUtcDateWithLocalTime(selectedUtc, 0, 0)
                            )
                        }
                        showDayPicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDayPicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun ConditionInfoRow(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun FoodiMilestoneRow(
    tier: DailyQuestTier,
    reached: Boolean,
    isNext: Boolean
) {
    val semanticColors = LocalShiftPulseColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .background(
                        color = when {
                            reached -> semanticColors.basePay
                            isNext -> semanticColors.peachSoft
                            else -> semanticColors.subtleBorder
                        },
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (reached) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                } else if (isNext) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    )
                }
            }
            Text(
                text = "${tier.targetDrops} orders",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (reached || isNext) FontWeight.SemiBold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (isNext) {
                Surface(
                    color = semanticColors.peachSoft,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "Next",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Text(
            text = Formatters.formatTk(tier.bonusCents),
            style = TabularSmallStyle.copy(fontSize = 15.sp),
            fontWeight = FontWeight.SemiBold,
            color = when {
                reached -> semanticColors.basePay
                isNext -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

@Composable
private fun CompletedDailyQuestCard(
    quest: QuestBonus,
    tiers: List<DailyQuestTier>,
    onInspectDay: () -> Unit,
    onDelete: () -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val drops = quest.completedDeliveries.toInt()
    val eval = remember(tiers, drops) { FoodiDailyQuestSpec.evaluate(tiers, drops) }
    val tierLabel = eval.unlockedTier?.let { "${it.targetDrops}-drop tier" } ?: "$drops drops"

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semanticColors.subtleBorder),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspectDay)
            .testTag("completed_quest_${quest.id}")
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
                        .size(36.dp)
                        .background(semanticColors.emeraldSoft, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = semanticColors.basePay,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = quest.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$drops drops • $tierLabel • Tap to inspect",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "+${Formatters.formatTk(quest.bonusAmountCents)}",
                    style = TabularSmallStyle,
                    color = semanticColors.basePay,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("delete_quest_${quest.id}")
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

@Composable
private fun QuestCard(
    quest: QuestBonus,
    onEdit: () -> Unit,
    onIncrement: () -> Unit,
    onClaim: () -> Unit,
    onDelete: () -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val isClaimed = quest.status == QuestBonus.STATUS_CLAIMED

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semanticColors.subtleBorder),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("completed_quest_${quest.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            .size(36.dp)
                            .background(
                                if (isClaimed) semanticColors.emeraldSoft else semanticColors.peachSoft,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isClaimed) Icons.Rounded.Check else Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = if (isClaimed) semanticColors.basePay else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = quest.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlatformBadge(platform = quest.platform)
                            if (isClaimed && quest.earnedAtMillis != null) {
                                Text(
                                    text = "Claimed ${Formatters.formatDateShort(quest.earnedAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semanticColors.basePay
                                )
                            }
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "+${Formatters.formatTk(quest.bonusAmountCents)}",
                        style = TabularMetricStyle,
                        color = if (isClaimed) semanticColors.basePay else MaterialTheme.colorScheme.primary
                    )
                    Row {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("edit_quest_${quest.id}")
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
                                .size(40.dp)
                                .testTag("delete_quest_${quest.id}")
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

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Deliveries",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${quest.completedDeliveries} / ${quest.targetDeliveries}",
                        style = TabularSmallStyle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                LinearProgressIndicator(
                    progress = { quest.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (isClaimed) semanticColors.basePay else MaterialTheme.colorScheme.primary,
                    trackColor = semanticColors.cardElevated
                )
            }

            if (!isClaimed) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onIncrement,
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, semanticColors.subtleBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("increment_quest_${quest.id}")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("1 Drop")
                    }
                    Button(
                        onClick = onClaim,
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = semanticColors.basePay,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("claim_quest_${quest.id}")
                    ) {
                        Text("Claim Bonus", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
