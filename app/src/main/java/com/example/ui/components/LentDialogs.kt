package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.FoodiDailyQuestSpec
import com.example.model.Formatters
import com.example.model.LentRecord
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularSmallStyle
import java.util.Calendar
import kotlin.math.roundToLong

private fun addDaysEndOfDay(baseMillis: Long, days: Int): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = baseMillis
    cal.add(Calendar.DAY_OF_YEAR, days)
    return FoodiDailyQuestSpec.dayEndMillis(cal.timeInMillis)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddOrEditLentDialog(
    editingRecord: LentRecord?,
    borrowerSuggestions: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (
        borrowerName: String,
        borrowerPhone: String,
        amountCents: Long,
        returnedAmountCents: Long,
        lentAtMillis: Long,
        dueBackAtMillis: Long,
        returnedAtMillisIfReturned: Long,
        note: String
    ) -> Unit
) {
    val initialNow = remember { System.currentTimeMillis() }
    var borrowerName by remember(editingRecord) {
        mutableStateOf(editingRecord?.borrowerName ?: "")
    }
    var borrowerPhone by remember(editingRecord) {
        mutableStateOf(editingRecord?.borrowerPhone ?: "")
    }
    var amountText by remember(editingRecord) {
        mutableStateOf(
            if (editingRecord != null) Formatters.formatInputAmount(editingRecord.amountCents)
            else ""
        )
    }
    var returnedText by remember(editingRecord) {
        mutableStateOf(
            if (editingRecord != null && editingRecord.returnedAmountCents > 0L) {
                Formatters.formatInputAmount(editingRecord.returnedAmountCents)
            } else {
                ""
            }
        )
    }
    var lentAtMillis by remember(editingRecord) {
        mutableLongStateOf(editingRecord?.lentAtMillis ?: initialNow)
    }
    var dueBackAtMillis by remember(editingRecord) {
        mutableLongStateOf(editingRecord?.dueBackAtMillis ?: addDaysEndOfDay(initialNow, 7))
    }
    var returnedAtMillis by remember(editingRecord) {
        mutableLongStateOf(editingRecord?.returnedAtMillis ?: initialNow)
    }
    var note by remember(editingRecord) {
        mutableStateOf(editingRecord?.note ?: "")
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val matchingSuggestions = remember(borrowerName, borrowerSuggestions) {
        val query = borrowerName.trim()
        if (query.isEmpty()) {
            borrowerSuggestions.take(6)
        } else {
            borrowerSuggestions
                .filter { it.contains(query, ignoreCase = true) && !it.equals(query, ignoreCase = true) }
                .take(5)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (editingRecord != null) "Edit Lent Record" else "Lend Money")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = borrowerName,
                    onValueChange = {
                        if (it.length <= 80) borrowerName = it
                        errorText = null
                    },
                    label = { Text("Given to (Person name)") },
                    placeholder = { Text("e.g., Rahim Bhai / Tanvir") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lent_borrower_name_input")
                )

                if (matchingSuggestions.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        matchingSuggestions.forEach { suggestedName ->
                            SuggestionChip(
                                onClick = {
                                    borrowerName = suggestedName
                                    errorText = null
                                },
                                label = { Text(suggestedName) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = borrowerPhone,
                    onValueChange = {
                        if (it.length <= 30) borrowerPhone = it
                        errorText = null
                    },
                    label = { Text("Phone (optional)") },
                    placeholder = { Text("e.g., 017xxxxxxxx") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lent_borrower_phone_input")
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorText = null
                    },
                    label = { Text("Amount Lent (৳)") },
                    placeholder = { Text("e.g., 1000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lent_amount_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(200L, 500L, 1000L, 2000L).forEach { quickTk ->
                        SuggestionChip(
                            onClick = {
                                amountText = quickTk.toString()
                                errorText = null
                            },
                            label = { Text("TK $quickTk") }
                        )
                    }
                }

                if (editingRecord != null) {
                    OutlinedTextField(
                        value = returnedText,
                        onValueChange = {
                            returnedText = it
                            errorText = null
                        },
                        label = { Text("Already Returned (৳)") },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lent_returned_amount_input")
                    )
                }

                DateTimePickerRow(
                    label = "Given Date & Time",
                    millis = lentAtMillis,
                    onMillisChange = { newLentMs ->
                        lentAtMillis = newLentMs
                        if (dueBackAtMillis < newLentMs) {
                            dueBackAtMillis = addDaysEndOfDay(newLentMs, 7)
                        }
                        errorText = null
                    },
                    testTagPrefix = "lent_given"
                )

                DateTimePickerRow(
                    label = "Get Back By (Return Date)",
                    millis = dueBackAtMillis,
                    onMillisChange = { newDueMs ->
                        dueBackAtMillis = newDueMs
                        errorText = null
                    },
                    testTagPrefix = "lent_due"
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(
                        1 to "Tomorrow",
                        3 to "+3 Days",
                        7 to "+7 Days",
                        15 to "+15 Days",
                        30 to "+30 Days"
                    ).forEach { (days, label) ->
                        SuggestionChip(
                            onClick = {
                                dueBackAtMillis = addDaysEndOfDay(lentAtMillis, days)
                                errorText = null
                            },
                            label = { Text(label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 200) note = it },
                    label = { Text("Note / Reason (optional)") },
                    placeholder = { Text("e.g., Bike repair, Fuel, Urgent need") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lent_note_input")
                )

                errorText?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = borrowerName.trim()
                    if (cleanName.isEmpty()) {
                        errorText = "Enter who you gave money to."
                        return@Button
                    }
                    val amountCents = Formatters.parseDollarsToCents(amountText)
                    if (amountCents == null || amountCents <= 0L) {
                        errorText = "Enter a lent amount greater than ৳0."
                        return@Button
                    }
                    if (amountCents > 100_000_000L) {
                        errorText = "Amount exceeds maximum allowed limit."
                        return@Button
                    }
                    val returnedCents = if (editingRecord == null) {
                        0L
                    } else {
                        val parsed = Formatters.parseDollarsToCents(returnedText)
                        if (parsed == null || parsed < 0L) {
                            errorText = "Enter a valid returned amount."
                            return@Button
                        }
                        if (parsed > amountCents) {
                            errorText = "Returned amount cannot exceed total lent (${Formatters.formatTk(amountCents)})."
                            return@Button
                        }
                        parsed
                    }
                    if (dueBackAtMillis < lentAtMillis) {
                        errorText = "Get back date cannot be earlier than given date."
                        return@Button
                    }
                    onConfirm(
                        cleanName,
                        borrowerPhone.trim(),
                        amountCents,
                        returnedCents,
                        lentAtMillis,
                        dueBackAtMillis,
                        returnedAtMillis,
                        note.trim()
                    )
                },
                modifier = Modifier.testTag("lent_dialog_confirm_btn")
            ) {
                Text(if (editingRecord != null) "Save" else "Save Loan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordRepaymentDialog(
    record: LentRecord,
    onDismiss: () -> Unit,
    onConfirm: (additionalRepaidCents: Long, occurredAtMillis: Long) -> Unit
) {
    val semanticColors = LocalShiftPulseColors.current
    val remainingCents = record.outstandingCents
    var amountText by remember(record) {
        mutableStateOf(
            if (remainingCents > 0L) Formatters.formatInputAmount(remainingCents) else ""
        )
    }
    var occurredAtMillis by remember(record) { mutableLongStateOf(System.currentTimeMillis()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Got Money Back") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = semanticColors.cardElevated,
                    border = BorderStroke(1.dp, semanticColors.subtleBorder.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = record.borrowerName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Lent ${Formatters.formatTk(record.amountCents)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Remaining ${Formatters.formatTk(remainingCents)}",
                                style = TabularSmallStyle,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.basePay
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorText = null
                    },
                    label = { Text("Amount Received (৳)") },
                    placeholder = { Text("e.g., 500") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("repay_amount_input")
                )

                if (remainingCents > 0L) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.25 to "25%", 0.50 to "50%", 1.0 to "Full").forEach { (ratio, label) ->
                            val candidate = (remainingCents * ratio).roundToLong().coerceIn(1L, remainingCents)
                            SuggestionChip(
                                onClick = {
                                    amountText = Formatters.formatInputAmount(candidate)
                                    errorText = null
                                },
                                label = { Text("$label • ${Formatters.formatTk(candidate)}") }
                            )
                        }
                    }
                }

                DateTimePickerRow(
                    label = "Received Date & Time",
                    millis = occurredAtMillis,
                    onMillisChange = { occurredAtMillis = it },
                    testTagPrefix = "lent_repay"
                )

                errorText?.let { err ->
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cents = Formatters.parseDollarsToCents(amountText)
                    if (cents == null || cents <= 0L) {
                        errorText = "Enter an amount greater than ৳0."
                        return@Button
                    }
                    if (cents > remainingCents) {
                        errorText = "Cannot exceed remaining balance of ${Formatters.formatTk(remainingCents)}."
                        return@Button
                    }
                    onConfirm(cents, occurredAtMillis)
                },
                enabled = remainingCents > 0L,
                modifier = Modifier.testTag("repay_confirm_btn")
            ) {
                Text("Confirm Return")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
