package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DateTimeFilter
import com.example.model.FoodiDailyQuestSpec
import com.example.model.Formatters
import com.example.model.MetricsCalculator
import com.example.model.TimeFilterPreset
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularMetricStyle
import com.example.ui.theme.TabularSmallStyle
import java.util.Calendar

@Composable
fun TimeFilterBar(
    filter: DateTimeFilter,
    onSelectPreset: (TimeFilterPreset) -> Unit,
    onOpenCustomFilter: () -> Unit,
    onOpenExportPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalShiftPulseColors.current
    val summaryText = remember(filter) { MetricsCalculator.formatFilterSummary(filter) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TimeFilterPreset.entries.forEach { preset ->
                FilterChip(
                    selected = filter.preset == preset,
                    onClick = {
                        if (preset == TimeFilterPreset.CUSTOM) {
                            onOpenCustomFilter()
                        } else {
                            onSelectPreset(preset)
                        }
                    },
                    leadingIcon = if (preset == TimeFilterPreset.CUSTOM) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    label = { Text(preset.label) },
                    modifier = Modifier.testTag("time_filter_chip_${preset.name.lowercase()}")
                )
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.7f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = null,
                        tint = semanticColors.questCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Tap Custom to filter exact date & time",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onOpenCustomFilter,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("open_custom_filter_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Set date and time filter",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Button(
                        onClick = onOpenExportPdf,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("export_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PDF", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomTimeFilterDialog(
    initialFilter: DateTimeFilter,
    onDismiss: () -> Unit,
    onApply: (startMillis: Long, endMillis: Long) -> Unit
) {
    val now = remember { System.currentTimeMillis() }
    val defaultBounds = remember(initialFilter, now) {
        val (s, e) = MetricsCalculator.resolveFilterBounds(initialFilter, now)
        (s ?: FoodiDailyQuestSpec.dayStartMillis(now)) to (e ?: FoodiDailyQuestSpec.dayEndMillis(now))
    }

    var startMillis by remember { mutableLongStateOf(defaultBounds.first) }
    var endMillis by remember { mutableLongStateOf(defaultBounds.second) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Filter Date & Time Range") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Quick Slots",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            val todayStart = FoodiDailyQuestSpec.dayStartMillis(System.currentTimeMillis())
                            startMillis = todayStart
                            endMillis = FoodiDailyQuestSpec.dayEndMillis(todayStart)
                            errorText = null
                        },
                        label = { Text("Today Full Day") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            val base = startMillis
                            startMillis = Formatters.updateLocalTimePreservingDate(base, 11, 0)
                            endMillis = Formatters.updateLocalTimePreservingDate(base, 16, 0)
                            errorText = null
                        },
                        label = { Text("Lunch 11AM–4PM") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            val base = startMillis
                            startMillis = Formatters.updateLocalTimePreservingDate(base, 18, 0)
                            endMillis = Formatters.updateLocalTimePreservingDate(base, 23, 59)
                            errorText = null
                        },
                        label = { Text("Dinner 6PM–12AM") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            val cal = Calendar.getInstance()
                            cal.timeInMillis = FoodiDailyQuestSpec.dayStartMillis(System.currentTimeMillis())
                            cal.add(Calendar.DAY_OF_YEAR, -1)
                            startMillis = cal.timeInMillis
                            endMillis = FoodiDailyQuestSpec.dayEndMillis(cal.timeInMillis)
                            errorText = null
                        },
                        label = { Text("Yesterday") }
                    )
                }

                DateTimePickerRow(
                    label = "From Date & Time",
                    millis = startMillis,
                    onMillisChange = {
                        startMillis = it
                        errorText = null
                    },
                    testTagPrefix = "filter_from"
                )

                DateTimePickerRow(
                    label = "To Date & Time",
                    millis = endMillis,
                    onMillisChange = {
                        endMillis = it
                        errorText = null
                    },
                    testTagPrefix = "filter_to"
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
                    if (endMillis < startMillis) {
                        errorText = "End date & time must be after start date & time"
                        return@Button
                    }
                    onApply(startMillis, endMillis)
                },
                modifier = Modifier.testTag("apply_custom_filter_button")
            ) {
                Text("Apply Filter")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ExportPdfDialog(
    filterSummary: String,
    platformFilter: String,
    shiftCount: Int,
    orderCount: Int,
    questCount: Int,
    totalEarningsCents: Long,
    onDismiss: () -> Unit,
    onSavePdf: () -> Unit,
    onSharePdf: () -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp)
                    )
                }
                Text("Export Filtered PDF", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Generates a polished multi-table A4 PDF report covering shifts, quest bonuses, and delivery orders.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Card(
                    colors = CardDefaults.cardColors(containerColor = semanticColors.cardElevated),
                    border = BorderStroke(1.dp, semanticColors.subtleBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Range", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(filterSummary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Platform", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(platformFilter, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Included Rows", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "$shiftCount shifts • $orderCount orders • $questCount quests",
                                style = TabularSmallStyle
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Report Total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                Formatters.formatCents(totalEarningsCents),
                                style = TabularMetricStyle,
                                color = semanticColors.basePay
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onSharePdf,
                    modifier = Modifier.testTag("share_pdf_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share")
                }
                Button(
                    onClick = onSavePdf,
                    modifier = Modifier.testTag("save_pdf_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save PDF")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
