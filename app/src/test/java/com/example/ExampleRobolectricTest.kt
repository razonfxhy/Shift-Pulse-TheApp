package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.export.PdfReportData
import com.example.export.PdfReportExporter
import com.example.model.DateTimeFilter
import com.example.model.DeliveryOrder
import com.example.model.MetricsCalculator
import com.example.model.QuestBonus
import com.example.model.ShiftRecord
import com.example.model.ShiftSummary
import com.example.model.TimeFilterPreset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ShiftPulse", appName)
    }

    @Test
    fun `generatePdfBytes creates valid PDF table document`() = runBlocking {
        val now = 1_760_000_000_000L
        val shift = ShiftRecord(
            id = "s1",
            userId = "u1",
            platform = "Foodi",
            startedAtMillis = now - 7_200_000L,
            endedAtMillis = now,
            status = ShiftRecord.STATUS_COMPLETED,
            notes = "Gulshan"
        )
        val order = DeliveryOrder(
            id = "o1",
            userId = "u1",
            shiftId = "s1",
            platform = "Foodi",
            merchantName = "Kacchi Bhai",
            basePayCents = 7000L,
            tipCents = 3000L,
            completedAtMillis = now - 3_600_000L
        )
        val quest = QuestBonus(
            id = "q1",
            userId = "u1",
            title = "Foodi Daily Quest • Nov 22",
            platform = "Foodi",
            targetDeliveries = 7L,
            completedDeliveries = 4L,
            bonusAmountCents = 3000L,
            status = QuestBonus.STATUS_CLAIMED,
            earnedAtMillis = now - 1_800_000L,
            questType = QuestBonus.TYPE_DAILY_LADDER,
            dayKey = "2026-11-22"
        )
        val filter = DateTimeFilter(preset = TimeFilterPreset.ALL)
        val metrics = MetricsCalculator.computeFilteredMetrics(
            shifts = listOf(shift),
            orders = listOf(order),
            quests = listOf(quest),
            filter = filter,
            nowMillis = now
        )
        val report = PdfReportData(
            riderLabel = "Test Rider",
            filterSummary = "All Time",
            platformFilter = "All Platforms",
            generatedAtMillis = now,
            metrics = metrics,
            shiftSummaries = listOf(
                ShiftSummary(
                    shift = shift,
                    orders = listOf(order),
                    totalBasePayCents = 7000L,
                    totalTipCents = 3000L
                )
            ),
            orders = listOf(order),
            quests = listOf(quest)
        )

        val bytes = PdfReportExporter.generatePdfBytes(report)
        assertTrue(bytes.size > 500)
        val header = String(bytes, 0, 5, Charsets.US_ASCII)
        assertEquals("%PDF-", header)
    }
}
