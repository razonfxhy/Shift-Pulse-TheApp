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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DailyQuestEvaluation
import com.example.model.DailyQuestTier
import com.example.model.FoodiDailyQuestSpec
import com.example.model.Formatters
import com.example.model.MetricsCalculator
import com.example.model.QuestBonus
import com.example.ui.components.EmptyShiftCard
import com.example.ui.components.KpiTile
import com.example.ui.components.PlatformBadge
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularHeroNumberStyle
import com.example.ui.theme.TabularMetricStyle
import com.example.ui.theme.TabularSmallStyle
import com.example.viewmodel.ShiftPulseDashboardData
import kotlinx.coroutines.launch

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
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    var selectedDayMillis by remember {
        mutableLongStateOf(MetricsCalculator.startOfDayMillis(System.currentTimeMillis()))
    }
    var showDayPicker by remember { mutableStateOf(false) }

    val selectedDayKey = remember(selectedDayMillis) {
        FoodiDailyQuestSpec.dayKeyForMillis(selectedDayMillis)
    }
    val todayDayKey = remember { FoodiDailyQuestSpec.dayKeyForMillis(System.currentTimeMillis()) }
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

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "quest_summary_row", contentType = "kpi_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = if (selectedDayKey == todayDayKey) "Today's Quest Bonus" else "${Formatters.formatDateShort(selectedDayMillis)} Bonus",
                        value = Formatters.formatCents(dailyEval.unlockedBonusCents),
                        accentColor = semanticColors.basePay,
                        subtitle = "$dayDrops drops (${Formatters.formatDateShort(selectedDayMillis)})",
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Completed Quests",
                        value = Formatters.formatCents(totalClaimedAllCents),
                        accentColor = semanticColors.tipGold,
                        subtitle = "${completedQuests.size} completed • ${activeCustomQuests.size} active",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "daily_quest_ladder", contentType = "daily_ladder") {
                FoodiDailyQuestLadderCard(
                    selectedDayMillis = selectedDayMillis,
                    isToday = selectedDayKey == todayDayKey,
                    dayOrderCount = dayOrderCount,
                    tiers = data.dailyQuestTiers,
                    evaluation = dailyEval,
                    onPreviousDay = {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        selectedDayMillis -= 86_400_000L
                    },
                    onNextDay = {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        selectedDayMillis += 86_400_000L
                    },
                    onPickDay = { showDayPicker = true },
                    onDecrementDrop = {
                        if (dayDrops > 0) {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            onAdjustDailyDrops(selectedDayMillis, dayDrops, -1)
                        }
                    },
                    onIncrementDrop = {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        onAdjustDailyDrops(selectedDayMillis, dayDrops, 1)
                    },
                    onSyncOrders = {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        onSyncDailyFromOrders(selectedDayMillis)
                    },
                    onEditGoals = onEditDailyGoalsClick
                )
            }

            item(key = "custom_quest_header", contentType = "section_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Custom & Campaign Quests",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Extra weekly or weekend targets",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onAddQuestClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("add_quest_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.add_quest))
                    }
                }
            }

            if (activeCustomQuests.isNotEmpty()) {
                item(key = "active_quests_label", contentType = "sub_label") {
                    Text(
                        text = "Active Custom Quests (${activeCustomQuests.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(activeCustomQuests, key = { it.id }, contentType = { "quest_card" }) { quest ->
                    QuestCard(
                        quest = quest,
                        onEdit = { onEditQuestClick(quest) },
                        onIncrement = { onIncrementQuest(quest) },
                        onClaim = { onClaimQuest(quest) },
                        onDelete = { onDeleteQuest(quest) }
                    )
                }
            }

            if (completedQuests.isNotEmpty()) {
                item(key = "completed_quests_label", contentType = "sub_label") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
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
                            text = Formatters.formatCents(totalClaimedAllCents),
                            style = TabularSmallStyle,
                            color = semanticColors.basePay,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                items(completedQuests, key = { it.id }, contentType = { "completed_quest_card" }) { quest ->
                    if (quest.isDailyLadder) {
                        val questDayMillis = FoodiDailyQuestSpec.dayMillisFromKey(quest.dayKey)
                            ?: quest.earnedAtMillis?.let { MetricsCalculator.startOfDayMillis(it) }
                        CompletedDailyQuestCard(
                            quest = quest,
                            tiers = data.dailyQuestTiers,
                            onInspectDay = {
                                if (questDayMillis != null) {
                                    selectedDayMillis = questDayMillis
                                    scope.launch { listState.animateScrollToItem(1) }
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

            if (activeCustomQuests.isEmpty() && completedQuests.isEmpty()) {
                item(key = "quests_empty", contentType = "empty_card") {
                    EmptyShiftCard(
                        title = "No completed or custom quests yet",
                        subtitle = "Complete 4+ drops in the Foodi Daily Quest above (12:00 AM – 11:59 PM) or tap New Quest for extra weekend targets.",
                        actionLabel = stringResource(R.string.add_quest),
                        onAction = onAddQuestClick
                    )
                }
            }

            item(key = "bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(72.dp))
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
private fun CompletedDailyQuestCard(
    quest: QuestBonus,
    tiers: List<DailyQuestTier>,
    onInspectDay: () -> Unit,
    onDelete: () -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val drops = quest.completedDeliveries.toInt()
    val eval = remember(tiers, drops) { FoodiDailyQuestSpec.evaluate(tiers, drops) }
    val tierLabel = eval.unlockedTier?.let { "${it.targetDrops}-drop tier reached" } ?: "$drops drops"

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semanticColors.basePay.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(18.dp),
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
                Surface(
                    color = semanticColors.basePay.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = semanticColors.basePay,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = quest.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PlatformBadge(platform = quest.platform)
                        Surface(
                            color = semanticColors.basePay.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Daily",
                                style = MaterialTheme.typography.labelSmall,
                                color = semanticColors.basePay,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "$drops drops • $tierLabel • Tap to open day",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "+${Formatters.formatCents(quest.bonusAmountCents)}",
                    style = TabularMetricStyle,
                    color = semanticColors.basePay,
                    fontWeight = FontWeight.Bold
                )
                Row {
                    IconButton(
                        onClick = onInspectDay,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("edit_quest_${quest.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "View or adjust day drops",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(44.dp)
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
}

@Composable
private fun FoodiDailyQuestLadderCard(
    selectedDayMillis: Long,
    isToday: Boolean,
    dayOrderCount: Int,
    tiers: List<DailyQuestTier>,
    evaluation: DailyQuestEvaluation,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onPickDay: () -> Unit,
    onDecrementDrop: () -> Unit,
    onIncrementDrop: () -> Unit,
    onSyncOrders: () -> Unit,
    onEditGoals: () -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val surfaceColor = MaterialTheme.colorScheme.surface
    val primaryColor = MaterialTheme.colorScheme.primary
    val headerBrush = remember(primaryColor, surfaceColor) {
        Brush.linearGradient(
            colors = listOf(primaryColor.copy(alpha = 0.14f), surfaceColor)
        )
    }

    val progressFraction = if (evaluation.nextTargetDrops <= 0) 1f
    else (evaluation.completedDrops.toFloat() / evaluation.nextTargetDrops.toFloat()).coerceIn(0f, 1f)

    Card(
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
        border = BorderStroke(1.2.dp, primaryColor.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBrush)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Foodi Daily Quest",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "12:00 AM – 11:59 PM • ${tiers.size} tiers",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onEditGoals,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("edit_daily_goals_button")
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit Goals", style = MaterialTheme.typography.labelMedium)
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
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPreviousDay, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Previous day"
                        )
                    }
                    TextButton(
                        onClick = onPickDay,
                        modifier = Modifier.testTag("daily_quest_date_btn")
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isToday) {
                                "Today • ${Formatters.formatDateShort(selectedDayMillis)}"
                            } else {
                                Formatters.formatDateFull(selectedDayMillis)
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    IconButton(onClick = onNextDay, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next day"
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
                        text = "Completed Drops",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${evaluation.completedDrops}",
                            style = TabularHeroNumberStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "/ ${evaluation.maxTargetDrops} max",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Unlocked Reward",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = Formatters.formatCents(evaluation.unlockedBonusCents),
                        style = TabularHeroNumberStyle,
                        color = if (evaluation.unlockedBonusCents > 0L) semanticColors.basePay else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val next = evaluation.nextTier
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (next != null) {
                            "${next.targetDrops - evaluation.completedDrops} more drops for ${Formatters.formatCents(next.bonusCents)}"
                        } else {
                            "Top milestone reached!"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (next != null) semanticColors.tipGold else semanticColors.basePay,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (next != null) "${evaluation.completedDrops}/${next.targetDrops}" else "100%",
                        style = TabularSmallStyle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(5.dp)),
                    color = if (evaluation.unlockedTier != null) semanticColors.basePay else primaryColor,
                    trackColor = semanticColors.cardElevated
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDecrementDrop,
                    enabled = evaluation.completedDrops > 0,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("daily_quest_minus_button")
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease drops", modifier = Modifier.size(18.dp))
                }
                Button(
                    onClick = onIncrementDrop,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("daily_quest_plus_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("+1 Drop")
                }
                OutlinedButton(
                    onClick = onSyncOrders,
                    shape = RoundedCornerShape(12.dp),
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

            Text(
                text = "Daily Milestones",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val chunkedTiers = remember(tiers) { tiers.chunked(3) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                chunkedTiers.forEach { rowTiers ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowTiers.forEach { tier ->
                            val reached = evaluation.completedDrops >= tier.targetDrops
                            val isNext = evaluation.nextTier?.targetDrops == tier.targetDrops
                            val bg = when {
                                reached -> semanticColors.basePay.copy(alpha = 0.16f)
                                isNext -> semanticColors.tipGold.copy(alpha = 0.14f)
                                else -> semanticColors.cardElevated
                            }
                            val borderColor = when {
                                reached -> semanticColors.basePay.copy(alpha = 0.6f)
                                isNext -> semanticColors.tipGold.copy(alpha = 0.65f)
                                else -> semanticColors.subtleBorder.copy(alpha = 0.6f)
                            }
                            Surface(
                                color = bg,
                                border = BorderStroke(1.dp, borderColor),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${tier.targetDrops} drops",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (reached) semanticColors.basePay else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (reached) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = semanticColors.basePay,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = Formatters.formatCents(tier.bonusCents),
                                        style = TabularSmallStyle,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            reached -> semanticColors.basePay
                                            isNext -> semanticColors.tipGold
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                        repeat(3 - rowTiers.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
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

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isClaimed) {
                semanticColors.basePay.copy(alpha = 0.5f)
            } else {
                semanticColors.subtleBorder.copy(alpha = 0.7f)
            }
        ),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("completed_quest_${quest.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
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
                    Surface(
                        color = if (isClaimed) {
                            semanticColors.basePay.copy(alpha = 0.16f)
                        } else {
                            semanticColors.tipGold.copy(alpha = 0.16f)
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isClaimed) Icons.Rounded.CheckCircle else Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = if (isClaimed) semanticColors.basePay else semanticColors.tipGold,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = quest.title,
                            style = MaterialTheme.typography.titleMedium,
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
                        text = "+${Formatters.formatCents(quest.bonusAmountCents)}",
                        style = TabularMetricStyle,
                        color = if (isClaimed) semanticColors.basePay else semanticColors.tipGold,
                        fontWeight = FontWeight.Bold
                    )
                    Row {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .size(48.dp)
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
                                .size(48.dp)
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
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (isClaimed) semanticColors.basePay else semanticColors.tipGold,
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
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("increment_quest_${quest.id}")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("1 Drop")
                    }
                    Button(
                        onClick = onClaim,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = semanticColors.tipGold,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("claim_quest_${quest.id}")
                    ) {
                        Text("Claim Bonus")
                    }
                }
            }
        }
    }
}
