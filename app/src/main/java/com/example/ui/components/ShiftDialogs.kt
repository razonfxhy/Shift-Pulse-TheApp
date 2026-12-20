package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DailyQuestTier
import com.example.model.DeliveryOrder
import com.example.model.DeliveryPlatform
import com.example.model.FoodiDailyQuestSpec
import com.example.model.Formatters
import com.example.model.MetricsCalculator
import com.example.model.QuestBonus
import com.example.model.ShiftReconciliationSummary
import com.example.model.ShiftRecord
import com.example.model.ShiftSummary
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularMetricStyle
import com.example.ui.theme.TabularSmallStyle
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlatformSelectorRow(
    selectedPlatform: String,
    onSelect: (String) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        DeliveryPlatform.entries.forEach { platform ->
            FilterChip(
                selected = selectedPlatform == platform.displayName,
                onClick = { onSelect(platform.displayName) },
                label = { Text(platform.displayName) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimePickerRow(
    label: String,
    millis: Long,
    onMillisChange: (Long) -> Unit,
    testTagPrefix: String
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1.1f)
                    .height(48.dp)
                    .testTag("${testTagPrefix}_date_btn")
            ) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(Formatters.formatDateShort(millis), maxLines = 1)
            }
            OutlinedButton(
                onClick = { showTimePicker = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("${testTagPrefix}_time_btn")
            ) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(Formatters.formatTime(millis), maxLines = 1)
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.localMillisToUtcPickerDateMillis(millis)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedUtc ->
                            onMillisChange(Formatters.updateLocalDatePreservingTime(millis, selectedUtc))
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val (initHour, initMinute) = Formatters.extractHourMinute(millis)
        val timePickerState = rememberTimePickerState(
            initialHour = initHour,
            initialMinute = initMinute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Time") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onMillisChange(
                            Formatters.updateLocalTimePreservingDate(
                                baseMillis = millis,
                                hour24 = timePickerState.hour,
                                minute = timePickerState.minute
                            )
                        )
                        showTimePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StartShiftDialog(
    onDismiss: () -> Unit,
    onConfirm: (platform: String, startedAtMillis: Long, notes: String, openingCashCents: Long) -> Unit
) {
    var platform by remember { mutableStateOf(DeliveryPlatform.FOODI.displayName) }
    var startMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var openingCashText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val quickOffsets = remember { listOf(0 to "Now", 15 to "-15m", 30 to "-30m", 60 to "-1h") }
    val quickCashPresets = remember { listOf(0L, 200L, 500L, 1000L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Start Live Shift") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Primary Platform",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PlatformSelectorRow(selectedPlatform = platform, onSelect = { platform = it })

                DateTimePickerRow(
                    label = "Shift Start Date & Time",
                    millis = startMillis,
                    onMillisChange = { startMillis = it },
                    testTagPrefix = "start_shift"
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickOffsets.forEach { (mins, label) ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                startMillis = System.currentTimeMillis() - mins * 60_000L
                            },
                            label = { Text(label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = openingCashText,
                    onValueChange = { raw ->
                        openingCashText = raw.filter { it.isDigit() }.take(7)
                    },
                    label = { Text("Opening Personal Cash (৳, optional)") },
                    placeholder = { Text("Cash already in your pocket") },
                    prefix = { Text("৳ ", fontWeight = FontWeight.Bold) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("start_shift_opening_cash_input")
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickCashPresets.forEach { presetTaka ->
                        val selected = (openingCashText.toLongOrNull() ?: 0L) == presetTaka && openingCashText.isNotEmpty()
                        FilterChip(
                            selected = selected,
                            onClick = {
                                openingCashText = if (presetTaka == 0L) "0" else presetTaka.toString()
                            },
                            label = { Text("৳$presetTaka") }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 200) notes = it },
                    label = { Text("Zone / Notes (optional)") },
                    placeholder = { Text("e.g. Gulshan dinner rush, Dhanmondi") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("start_shift_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val openingCashCents = (openingCashText.toLongOrNull() ?: 0L)
                        .coerceIn(0L, 1_000_000L) * 100L
                    onConfirm(platform, startMillis, notes, openingCashCents)
                },
                modifier = Modifier.testTag("confirm_start_shift_button")
            ) {
                Text("Start Shift")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogOrEditShiftDialog(
    editingShift: ShiftRecord? = null,
    onDismiss: () -> Unit,
    onConfirmCreate: (platform: String, startedAtMillis: Long, endedAtMillis: Long, notes: String, openingCashCents: Long) -> Unit,
    onConfirmEdit: (shiftId: String, platform: String, startedAtMillis: Long, endedAtMillis: Long?, status: String, notes: String, openingCashCents: Long) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val now = remember { System.currentTimeMillis() }
    val isEditingActive = editingShift?.status == ShiftRecord.STATUS_ACTIVE

    var platform by remember {
        mutableStateOf(editingShift?.platform ?: DeliveryPlatform.FOODI.displayName)
    }
    var startMillis by remember {
        mutableLongStateOf(editingShift?.startedAtMillis ?: (now - 3 * 3_600_000L))
    }
    var endMillis by remember {
        mutableLongStateOf(editingShift?.endedAtMillis ?: now)
    }
    var openingCashText by remember {
        mutableStateOf(
            editingShift?.openingCashCents?.takeIf { it > 0L }?.let { Formatters.formatInputInt(it) } ?: ""
        )
    }
    var notes by remember { mutableStateOf(editingShift?.notes ?: "") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val computedDurationMs = if (isEditingActive) {
        (now - startMillis).coerceAtLeast(0L)
    } else {
        (endMillis - startMillis).coerceAtLeast(0L)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    editingShift == null -> "Log Missed Shift"
                    isEditingActive -> "Edit Live Shift"
                    else -> "Edit Shift"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Platform",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PlatformSelectorRow(selectedPlatform = platform, onSelect = { platform = it })

                DateTimePickerRow(
                    label = "Shift Start",
                    millis = startMillis,
                    onMillisChange = {
                        startMillis = it
                        errorText = null
                    },
                    testTagPrefix = "shift_start"
                )

                if (!isEditingActive) {
                    DateTimePickerRow(
                        label = "Shift End",
                        millis = endMillis,
                        onMillisChange = {
                            endMillis = it
                            errorText = null
                        },
                        testTagPrefix = "shift_end"
                    )

                    Text(
                        text = "Quick duration from start",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3, 4, 6).forEach { hrs ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    endMillis = startMillis + hrs * 3_600_000L
                                    errorText = null
                                },
                                label = { Text("${hrs}h") }
                            )
                        }
                    }
                }

                Surface(
                    color = semanticColors.cardElevated,
                    border = BorderStroke(1.dp, semanticColors.subtleBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isEditingActive) "Elapsed So Far" else "Total Shift Duration",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = Formatters.formatDurationCompact(computedDurationMs),
                            style = TabularMetricStyle,
                            color = semanticColors.questCyan
                        )
                    }
                }

                OutlinedTextField(
                    value = openingCashText,
                    onValueChange = { raw ->
                        openingCashText = raw.filter { it.isDigit() }.take(7)
                    },
                    label = { Text("Opening Personal Cash (৳, optional)") },
                    prefix = { Text("৳ ", fontWeight = FontWeight.Bold) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shift_opening_cash_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 200) notes = it },
                    label = { Text("Zone / Notes (optional)") },
                    placeholder = { Text("e.g. Uttara afternoon missed shift") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shift_notes_input")
                )

                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (startMillis <= 0L) {
                        errorText = "Please choose a valid start time"
                        return@Button
                    }
                    if (!isEditingActive && endMillis <= startMillis) {
                        errorText = "End time must be after start time"
                        return@Button
                    }
                    val openingCashCents = (openingCashText.toLongOrNull() ?: 0L)
                        .coerceIn(0L, 1_000_000L) * 100L
                    if (editingShift == null) {
                        onConfirmCreate(platform, startMillis, endMillis, notes, openingCashCents)
                    } else {
                        onConfirmEdit(
                            editingShift.id,
                            platform,
                            startMillis,
                            if (isEditingActive) null else endMillis,
                            editingShift.status,
                            notes,
                            openingCashCents
                        )
                    }
                },
                modifier = Modifier.testTag("confirm_shift_dialog_button")
            ) {
                Text(if (editingShift == null) "Save Missed Shift" else "Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun EndShiftDialog(
    summary: ShiftSummary,
    nowMillis: Long,
    reconciliation: ShiftReconciliationSummary? = null,
    initialActualCashCents: Long? = null,
    onDismiss: () -> Unit,
    onConfirm: (
        endedAtMillis: Long,
        notes: String,
        totalExpensesCents: Long,
        codDepositedCents: Long,
        netTakeHomeProfitCents: Long,
        actualCashInHandCents: Long?,
        cashVarianceCents: Long?,
        cashVarianceStatus: String
    ) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    var notes by remember { mutableStateOf(summary.shift.notes) }
    var endMillis by remember { mutableLongStateOf(nowMillis.coerceAtLeast(summary.shift.startedAtMillis)) }
    var actualCashText by remember(initialActualCashCents) {
        mutableStateOf(initialActualCashCents?.let { Formatters.formatInputInt(it) } ?: "")
    }

    val durationMs = (endMillis - summary.shift.startedAtMillis).coerceAtLeast(0L)
    val hourlyCents = if (durationMs < 60_000L) 0L else ((summary.totalEarnedCents / (durationMs / 3_600_000.0)).toLong())

    val totalExpensesCents = reconciliation?.totalExpensesCents ?: summary.shift.totalExpensesCents
    val codDepositedCents = reconciliation?.codDepositedCents ?: summary.shift.codDepositedCents
    val codCollectedCents = reconciliation?.codCollectedCents ?: summary.shift.codCollectedCents
    val appEarningsCents = reconciliation?.appEarningsCents ?: summary.appEarningsCents
    val netTakeHomeProfitCents = appEarningsCents - totalExpensesCents
    val expectedCashCents = reconciliation?.expectedCashInHandCents ?: summary.shift.expectedCashInHandCents

    val actualCashCents = remember(actualCashText) {
        if (actualCashText.isBlank()) null else {
            actualCashText.filter { it.isDigit() }.toLongOrNull()?.takeIf { it in 0L..1_000_000L }?.times(100L)
        }
    }
    val varianceCents = actualCashCents?.let { it - expectedCashCents }
    val varianceStatus = varianceCents?.let { ShiftRecord.varianceStatusFor(it) } ?: ""

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("End-of-Shift Receipt") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DateTimePickerRow(
                    label = "Shift End Time",
                    millis = endMillis,
                    onMillisChange = {
                        endMillis = it.coerceAtLeast(summary.shift.startedAtMillis)
                    },
                    testTagPrefix = "end_shift"
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, semanticColors.frostedBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Duration • Orders", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${Formatters.formatDurationCompact(durationMs)} • ${summary.orders.size} drops",
                                style = TabularSmallStyle,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("App Earnings", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                Formatters.formatTakaInt(appEarningsCents),
                                style = TabularMetricStyle,
                                color = semanticColors.basePay
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Shift Hourly Avg", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${Formatters.formatTakaInt(hourlyCents)}/hr",
                                style = TabularSmallStyle,
                                color = semanticColors.tipGold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total Expenses", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "-${Formatters.formatTakaInt(totalExpensesCents)}",
                                style = TabularMetricStyle,
                                color = semanticColors.cashShort
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("COD Collected / Deposited", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${Formatters.formatTakaInt(codCollectedCents)} / ${Formatters.formatTakaInt(codDepositedCents)}",
                                style = TabularSmallStyle
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Expected Cash in Hand", style = MaterialTheme.typography.bodySmall)
                            Text(
                                Formatters.formatTakaInt(expectedCashCents),
                                style = TabularSmallStyle,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Net Take-Home Profit", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            Text(
                                Formatters.formatTakaInt(netTakeHomeProfitCents),
                                style = TabularMetricStyle,
                                fontWeight = FontWeight.Bold,
                                color = if (netTakeHomeProfitCents >= 0L) semanticColors.cashBalanced else semanticColors.cashShort
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = actualCashText,
                    onValueChange = { raw ->
                        actualCashText = raw.filter { it.isDigit() }.take(7)
                    },
                    label = { Text("Actual Cash in Hand (৳)") },
                    placeholder = { Text("Count pocket cash for variance") },
                    prefix = { Text("৳ ", fontWeight = FontWeight.Bold) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("end_shift_actual_cash_input")
                )

                if (varianceCents != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Final Cash Variance",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        CashVarianceBadge(varianceCents = varianceCents)
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 200) notes = it },
                    label = { Text("Shift summary note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        endMillis,
                        notes,
                        totalExpensesCents,
                        codDepositedCents,
                        netTakeHomeProfitCents,
                        actualCashCents,
                        varianceCents,
                        varianceStatus
                    )
                },
                modifier = Modifier.testTag("confirm_end_shift_button")
            ) {
                Text("End & Save Receipt")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Keep Running") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditOrderDialog(
    shifts: List<ShiftRecord>,
    defaultShiftId: String?,
    activeCustomQuests: List<QuestBonus>,
    merchantSuggestions: List<String>,
    dailyQuestTiers: List<DailyQuestTier>,
    dailyQuestsByDayKey: Map<String, QuestBonus>,
    editingOrder: DeliveryOrder? = null,
    onDismiss: () -> Unit,
    onConfirm: (
        shiftId: String,
        platform: String,
        merchantName: String,
        basePayCents: Long,
        tipCents: Long,
        completedAtMillis: Long,
        countTowardDailyQuest: Boolean,
        customQuestToIncrement: QuestBonus?
    ) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val initialShift = remember(shifts, defaultShiftId, editingOrder) {
        shifts.firstOrNull { it.id == (editingOrder?.shiftId ?: defaultShiftId) } ?: shifts.firstOrNull()
    }

    var shiftDateMillis by remember {
        mutableLongStateOf(
            MetricsCalculator.startOfDayMillis(
                editingOrder?.completedAtMillis
                    ?: initialShift?.startedAtMillis
                    ?: System.currentTimeMillis()
            )
        )
    }
    var showShiftDatePicker by remember { mutableStateOf(false) }

    val availableShiftsForDate = remember(shifts, shiftDateMillis) {
        MetricsCalculator.shiftsForLocalDate(shifts, shiftDateMillis)
    }

    var selectedShiftId by remember { mutableStateOf(initialShift?.id ?: "") }
    var platform by remember {
        mutableStateOf(editingOrder?.platform ?: initialShift?.platform ?: DeliveryPlatform.FOODI.displayName)
    }
    var merchantName by remember { mutableStateOf(editingOrder?.merchantName ?: "") }
    var basePayText by remember {
        mutableStateOf(editingOrder?.let { Formatters.formatInputAmount(it.basePayCents) } ?: "")
    }
    var tipText by remember {
        mutableStateOf(editingOrder?.let { Formatters.formatInputAmount(it.tipCents) } ?: "")
    }
    var completedAtMillis by remember {
        mutableLongStateOf(
            editingOrder?.completedAtMillis ?: run {
                if (initialShift != null && initialShift.status == ShiftRecord.STATUS_COMPLETED) {
                    initialShift.endedAtMillis ?: initialShift.startedAtMillis
                } else {
                    System.currentTimeMillis()
                }
            }
        )
    }

    // Quest selection: default ON for Foodi Daily Quest on new orders
    var countTowardDailyQuest by remember { mutableStateOf(editingOrder == null) }
    var selectedCustomQuestId by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    // Keep selectedShiftId synchronized when user changes the Shift Date
    LaunchedEffect(availableShiftsForDate) {
        if (availableShiftsForDate.none { it.id == selectedShiftId }) {
            val preferred = availableShiftsForDate.firstOrNull { it.status == ShiftRecord.STATUS_ACTIVE }
                ?: availableShiftsForDate.firstOrNull()
            if (preferred != null) {
                selectedShiftId = preferred.id
                if (editingOrder == null) {
                    platform = preferred.platform
                    if (preferred.status == ShiftRecord.STATUS_COMPLETED) {
                        completedAtMillis = preferred.endedAtMillis ?: preferred.startedAtMillis
                    }
                }
            } else {
                selectedShiftId = ""
            }
        }
    }

    val selectedShift = remember(availableShiftsForDate, selectedShiftId) {
        availableShiftsForDate.firstOrNull { it.id == selectedShiftId }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editingOrder == null) "Log Delivery Order" else "Edit Order") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Date-filtered Shift Selector
                Text(
                    text = "Shift Date",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val todayStart = remember { MetricsCalculator.startOfDayMillis(System.currentTimeMillis()) }
                    val yesterdayStart = remember(todayStart) { todayStart - 86_400_000L }

                    FilterChip(
                        selected = shiftDateMillis == todayStart,
                        onClick = { shiftDateMillis = todayStart },
                        label = { Text("Today") }
                    )
                    FilterChip(
                        selected = shiftDateMillis == yesterdayStart,
                        onClick = { shiftDateMillis = yesterdayStart },
                        label = { Text("Yesterday") }
                    )
                    OutlinedButton(
                        onClick = { showShiftDatePicker = true },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("order_shift_date_btn")
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(Formatters.formatDateShort(shiftDateMillis), maxLines = 1)
                    }
                }

                if (availableShiftsForDate.isNotEmpty()) {
                    Text(
                        text = "Shifts on ${Formatters.formatDateShort(shiftDateMillis)} (${availableShiftsForDate.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(availableShiftsForDate, key = { it.id }) { shift ->
                            val isSelected = selectedShiftId == shift.id
                            val isLive = shift.status == ShiftRecord.STATUS_ACTIVE
                            Surface(
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    semanticColors.cardElevated
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        semanticColors.subtleBorder
                                    }
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .clickable {
                                        selectedShiftId = shift.id
                                        if (editingOrder == null) {
                                            platform = shift.platform
                                            if (shift.status == ShiftRecord.STATUS_COMPLETED) {
                                                completedAtMillis = shift.endedAtMillis ?: shift.startedAtMillis
                                            }
                                        }
                                        errorText = null
                                    }
                                    .testTag("shift_option_${shift.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (isLive) "LIVE • ${shift.platform}" else shift.platform,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = Formatters.formatShiftWindow(shift),
                                        style = TabularSmallStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (selectedShift != null) {
                        Surface(
                            color = semanticColors.cardElevated.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Timing: ${Formatters.formatShiftWindow(selectedShift)}",
                                    style = TabularSmallStyle,
                                    color = semanticColors.questCyan
                                )
                                if (selectedShift.notes.isNotBlank()) {
                                    Text(
                                        text = selectedShift.notes,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No shifts found on ${Formatters.formatDateShort(shiftDateMillis)}. Pick another date or log a shift first.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Text(
                    text = "Platform",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PlatformSelectorRow(selectedPlatform = platform, onSelect = { platform = it })

                // Isolated restaurant input + autocomplete suggestions
                MerchantInputWithSuggestions(
                    merchantName = merchantName,
                    suggestions = merchantSuggestions,
                    onMerchantChange = {
                        merchantName = it
                        errorText = null
                    }
                )

                // Isolated numeric fields
                OrderAmountsRow(
                    basePayText = basePayText,
                    tipText = tipText,
                    onBasePayChange = {
                        basePayText = it
                        errorText = null
                    },
                    onTipChange = {
                        tipText = it
                        errorText = null
                    }
                )

                DateTimePickerRow(
                    label = "Order Time",
                    millis = completedAtMillis,
                    onMillisChange = { completedAtMillis = it },
                    testTagPrefix = "order_time"
                )

                if (editingOrder == null) {
                    val orderDayKey = remember(completedAtMillis) {
                        FoodiDailyQuestSpec.dayKeyForMillis(completedAtMillis)
                    }
                    val currentDayDrops = (dailyQuestsByDayKey[orderDayKey]?.completedDeliveries ?: 0L).toInt()
                    val dailyEval = remember(dailyQuestTiers, currentDayDrops) {
                        FoodiDailyQuestSpec.evaluate(dailyQuestTiers, currentDayDrops)
                    }

                    Text(
                        text = "Count Toward Quest (+1)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = countTowardDailyQuest,
                            onClick = {
                                countTowardDailyQuest = true
                                selectedCustomQuestId = null
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    "Foodi Daily (${Formatters.formatDateShort(completedAtMillis)}: $currentDayDrops/${dailyEval.nextTargetDrops})"
                                )
                            },
                            modifier = Modifier.testTag("count_daily_quest_chip")
                        )

                        activeCustomQuests.forEach { quest ->
                            FilterChip(
                                selected = !countTowardDailyQuest && selectedCustomQuestId == quest.id,
                                onClick = {
                                    countTowardDailyQuest = false
                                    selectedCustomQuestId = quest.id
                                },
                                label = {
                                    Text("${quest.title} (${quest.completedDeliveries}/${quest.targetDeliveries})")
                                }
                            )
                        }

                        FilterChip(
                            selected = !countTowardDailyQuest && selectedCustomQuestId == null,
                            onClick = {
                                countTowardDailyQuest = false
                                selectedCustomQuestId = null
                            },
                            label = { Text("None") },
                            modifier = Modifier.testTag("count_quest_none_chip")
                        )
                    }
                }

                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanMerchant = merchantName.trim()
                    if (cleanMerchant.isEmpty()) {
                        errorText = "Please enter a restaurant or store name"
                        return@Button
                    }
                    val baseCents = Formatters.parseDollarsToCents(basePayText)
                    val tipCents = Formatters.parseDollarsToCents(tipText)
                    if (baseCents == null || tipCents == null) {
                        errorText = "Enter valid BDT amounts"
                        return@Button
                    }
                    if (selectedShiftId.isBlank()) {
                        errorText = "Select a shift date with an available shift"
                        return@Button
                    }
                    val customQuest = if (!countTowardDailyQuest && selectedCustomQuestId != null) {
                        activeCustomQuests.firstOrNull { it.id == selectedCustomQuestId }
                    } else null

                    onConfirm(
                        selectedShiftId,
                        platform,
                        cleanMerchant,
                        baseCents,
                        tipCents,
                        completedAtMillis,
                        if (editingOrder == null) countTowardDailyQuest else false,
                        customQuest
                    )
                },
                modifier = Modifier.testTag("confirm_order_button")
            ) {
                Text(if (editingOrder == null) "Save Order" else "Update Order")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showShiftDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.localMillisToUtcPickerDateMillis(shiftDateMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showShiftDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedUtc ->
                            shiftDateMillis = MetricsCalculator.startOfDayMillis(
                                Formatters.mergeUtcDateWithLocalTime(selectedUtc, 0, 0)
                            )
                        }
                        showShiftDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showShiftDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun MerchantInputWithSuggestions(
    merchantName: String,
    suggestions: List<String>,
    onMerchantChange: (String) -> Unit
) {
    val filteredSuggestions = remember(merchantName, suggestions) {
        if (suggestions.isEmpty()) {
            emptyList()
        } else {
            val query = merchantName.trim()
            if (query.isEmpty()) {
                suggestions.take(5)
            } else {
                val exactMatch = suggestions.any { it.equals(query, ignoreCase = true) }
                if (exactMatch) {
                    emptyList()
                } else {
                    val startsWith = suggestions.filter { it.startsWith(query, ignoreCase = true) }
                    val contains = suggestions.filter {
                        !it.startsWith(query, ignoreCase = true) && it.contains(query, ignoreCase = true)
                    }
                    (startsWith + contains).take(6)
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = merchantName,
            onValueChange = { if (it.length <= 80) onMerchantChange(it) },
            label = { Text("Restaurant / Store") },
            placeholder = { Text("e.g. Kacchi Bhai, Sultan's Dine, Chillox") },
            leadingIcon = {
                Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("order_merchant_input")
        )

        if (filteredSuggestions.isNotEmpty()) {
            Text(
                text = if (merchantName.isBlank()) "Recent Restaurants" else "Matching Suggestions",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filteredSuggestions, key = { it }) { suggestion ->
                    SuggestionChip(
                        onClick = { onMerchantChange(suggestion) },
                        label = { Text(suggestion, maxLines = 1) },
                        modifier = Modifier.testTag("merchant_suggestion_${suggestion}")
                    )
                }
            }
        }
    }
}

@Composable
private fun OrderAmountsRow(
    basePayText: String,
    tipText: String,
    onBasePayChange: (String) -> Unit,
    onTipChange: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = basePayText,
            onValueChange = onBasePayChange,
            label = { Text("Base Pay (৳)") },
            placeholder = { Text("65") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
                .weight(1f)
                .testTag("order_base_pay_input")
        )
        OutlinedTextField(
            value = tipText,
            onValueChange = onTipChange,
            label = { Text("Tip (৳)") },
            placeholder = { Text("30") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
                .weight(1f)
                .testTag("order_tip_input")
        )
    }
}

private data class EditableTierRow(
    val id: Long,
    var dropsText: String,
    var bonusText: String
)

@Composable
fun EditDailyQuestGoalsDialog(
    initialTiers: List<DailyQuestTier>,
    onDismiss: () -> Unit,
    onSave: (List<DailyQuestTier>) -> Unit
) {
    val rows = remember(initialTiers) {
        mutableStateListOf<EditableTierRow>().apply {
            initialTiers.forEachIndexed { idx, tier ->
                add(
                    EditableTierRow(
                        id = idx.toLong() + 1L,
                        dropsText = tier.targetDrops.toString(),
                        bonusText = Formatters.formatInputAmount(tier.bonusCents)
                    )
                )
            }
        }
    }
    var nextRowId by remember { mutableLongStateOf(rows.size.toLong() + 10L) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Foodi Daily Goals") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Active window: 12:00 AM – 11:59 PM daily. Modify drops or ৳ reward anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = {
                            rows.clear()
                            FoodiDailyQuestSpec.DEFAULT_TIERS.forEach { tier ->
                                nextRowId += 1L
                                rows.add(
                                    EditableTierRow(
                                        id = nextRowId,
                                        dropsText = tier.targetDrops.toString(),
                                        bonusText = Formatters.formatInputAmount(tier.bonusCents)
                                    )
                                )
                            }
                            errorText = null
                        },
                        modifier = Modifier.testTag("reset_default_tiers_button")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset 12 Defaults")
                    }
                    TextButton(
                        onClick = {
                            if (rows.size < 30) {
                                val lastDrops = rows.lastOrNull()?.dropsText?.toIntOrNull() ?: 30
                                val lastBonus = rows.lastOrNull()?.bonusText?.toDoubleOrNull()?.toInt() ?: 650
                                nextRowId += 1L
                                rows.add(
                                    EditableTierRow(
                                        id = nextRowId,
                                        dropsText = (lastDrops + 2).toString(),
                                        bonusText = (lastBonus + 50).toString()
                                    )
                                )
                                errorText = null
                            }
                        },
                        modifier = Modifier.testTag("add_tier_row_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Tier")
                    }
                }

                rows.forEachIndexed { index, row ->
                    var drops by remember(row.id) { mutableStateOf(row.dropsText) }
                    var bonus by remember(row.id) { mutableStateOf(row.bonusText) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${index + 1}.",
                            style = TabularSmallStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(24.dp)
                        )
                        OutlinedTextField(
                            value = drops,
                            onValueChange = {
                                drops = it
                                row.dropsText = it
                                errorText = null
                            },
                            label = { Text("Drops") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = bonus,
                            onValueChange = {
                                bonus = it
                                row.bonusText = it
                                errorText = null
                            },
                            label = { Text("Reward (৳)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1.2f)
                        )
                        IconButton(
                            onClick = {
                                if (rows.size > 1) {
                                    rows.removeAt(index)
                                    errorText = null
                                } else {
                                    errorText = "Keep at least 1 milestone tier"
                                }
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove tier",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = mutableListOf<DailyQuestTier>()
                    for (idx in rows.indices) {
                        val drops = rows[idx].dropsText.trim().toIntOrNull()
                        val bonusCents = Formatters.parseDollarsToCents(rows[idx].bonusText)
                        if (drops == null || drops !in 1..1000) {
                            errorText = "Row ${idx + 1}: drops must be 1–1000"
                            return@Button
                        }
                        if (bonusCents == null || bonusCents <= 0L) {
                            errorText = "Row ${idx + 1}: enter valid ৳ bonus"
                            return@Button
                        }
                        parsed.add(DailyQuestTier(targetDrops = drops, bonusCents = bonusCents))
                    }
                    onSave(FoodiDailyQuestSpec.normalizeTiers(parsed))
                },
                modifier = Modifier.testTag("save_daily_quest_goals_button")
            ) {
                Text("Save Goals")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AddEditQuestDialog(
    editingQuest: QuestBonus? = null,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        platform: String,
        targetDeliveries: Long,
        completedDeliveries: Long,
        bonusAmountCents: Long,
        earnedAtMillis: Long
    ) -> Unit
) {
    var title by remember { mutableStateOf(editingQuest?.title ?: "") }
    var platform by remember {
        mutableStateOf(editingQuest?.platform ?: DeliveryPlatform.FOODI.displayName)
    }
    var targetText by remember {
        mutableStateOf(editingQuest?.targetDeliveries?.toString() ?: "10")
    }
    var completedText by remember {
        mutableStateOf(editingQuest?.completedDeliveries?.toString() ?: "0")
    }
    var bonusText by remember {
        mutableStateOf(
            editingQuest?.let { Formatters.formatInputAmount(it.bonusAmountCents) } ?: "300"
        )
    }
    var earnedAtMillis by remember {
        mutableLongStateOf(editingQuest?.earnedAtMillis ?: System.currentTimeMillis())
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val parsedTarget = targetText.trim().toLongOrNull() ?: 0L
    val parsedCompleted = completedText.trim().toLongOrNull() ?: 0L
    val showEarnedPicker = parsedTarget > 0L && parsedCompleted >= parsedTarget

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editingQuest == null) "New Custom Quest" else "Edit Quest Bonus") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        if (it.length <= 80) title = it
                        errorText = null
                    },
                    label = { Text("Quest Title") },
                    placeholder = { Text("e.g. Dhaka Weekend 15-Drop Quest") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quest_title_input")
                )

                Text(
                    text = "Platform",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PlatformSelectorRow(selectedPlatform = platform, onSelect = { platform = it })

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = {
                            targetText = it
                            errorText = null
                        },
                        label = { Text("Target Drops") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quest_target_input")
                    )
                    OutlinedTextField(
                        value = completedText,
                        onValueChange = {
                            completedText = it
                            errorText = null
                        },
                        label = { Text("Done So Far") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quest_completed_input")
                    )
                }

                OutlinedTextField(
                    value = bonusText,
                    onValueChange = {
                        bonusText = it
                        errorText = null
                    },
                    label = { Text("Bonus Payout (৳)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quest_bonus_input")
                )

                if (showEarnedPicker) {
                    DateTimePickerRow(
                        label = "Bonus Earned Date & Time",
                        millis = earnedAtMillis,
                        onMillisChange = { earnedAtMillis = it },
                        testTagPrefix = "quest_earned"
                    )
                }

                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isEmpty()) {
                        errorText = "Enter a quest title"
                        return@Button
                    }
                    val target = targetText.trim().toLongOrNull()
                    val done = completedText.trim().toLongOrNull() ?: 0L
                    val bonusCents = Formatters.parseDollarsToCents(bonusText)
                    if (target == null || target !in 1L..1000L) {
                        errorText = "Target deliveries must be between 1 and 1000"
                        return@Button
                    }
                    if (done < 0L || done > target) {
                        errorText = "Completed drops must be 0 to $target"
                        return@Button
                    }
                    if (bonusCents == null || bonusCents <= 0L) {
                        errorText = "Enter a valid BDT bonus payout"
                        return@Button
                    }
                    onConfirm(cleanTitle, platform, target, done, bonusCents, earnedAtMillis)
                },
                modifier = Modifier.testTag("confirm_quest_button")
            ) {
                Text(if (editingQuest == null) "Save Quest" else "Update Quest")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
