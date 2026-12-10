package com.example

import com.example.model.DailyQuestTier
import com.example.model.DateTimeFilter
import com.example.model.DeliveryOrder
import com.example.model.FoodiDailyQuestSpec
import com.example.model.Formatters
import com.example.model.MetricsCalculator
import com.example.model.QuestBonus
import com.example.model.ShiftRecord
import com.example.model.TimeFilterPreset
import com.example.model.TrendRange
import com.example.model.VaultTransaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ShiftPulseMetricsTest {

    @Test
    fun `computeDashboardMetrics aggregates Foodi shifts, BDT orders, tips, quests, and hourly rate`() {
        val now = 1_760_000_000_000L
        val twoHoursMs = 7_200_000L
        val shifts = listOf(
            ShiftRecord(
                id = "shift_1",
                userId = "u1",
                platform = "Foodi",
                startedAtMillis = now - twoHoursMs,
                endedAtMillis = now,
                status = ShiftRecord.STATUS_COMPLETED
            )
        )
        val orders = listOf(
            DeliveryOrder(
                id = "o1",
                userId = "u1",
                shiftId = "shift_1",
                platform = "Foodi",
                merchantName = "Kacchi Bhai",
                basePayCents = 6500L,
                tipCents = 3500L,
                completedAtMillis = now - 3_600_000L
            ),
            DeliveryOrder(
                id = "o2",
                userId = "u1",
                shiftId = "shift_1",
                platform = "Foodi",
                merchantName = "Sultan's Dine",
                basePayCents = 7500L,
                tipCents = 2500L,
                completedAtMillis = now - 1_800_000L
            )
        )
        val quests = listOf(
            QuestBonus(
                id = "q1",
                userId = "u1",
                title = "Dhaka Lunch Bonus",
                platform = "Foodi",
                targetDeliveries = 2L,
                completedDeliveries = 2L,
                bonusAmountCents = 20000L,
                status = QuestBonus.STATUS_CLAIMED,
                earnedAtMillis = now - 600_000L
            )
        )

        val metrics = MetricsCalculator.computeDashboardMetrics(
            shifts = shifts,
            orders = orders,
            quests = quests,
            range = TrendRange.SEVEN_DAYS,
            nowMillis = now
        )

        assertEquals(14000L, metrics.totalBasePayCents)
        assertEquals(6000L, metrics.totalTipsCents)
        assertEquals(20000L, metrics.totalQuestBonusCents)
        assertEquals(40000L, metrics.totalEarningsCents)
        assertEquals(2.0, metrics.totalHoursWorked, 0.001)
        assertEquals(20000L, metrics.hourlyAverageCents)
        assertEquals(3000L, metrics.averageTipCents)
        assertEquals(7, metrics.dailyTrends.size)
    }

    @Test
    fun `formatCents and parseDollarsToCents handle Bangladeshi Taka cleanly`() {
        assertEquals("৳450", Formatters.formatCents(45000L))
        assertEquals("৳1,250.50", Formatters.formatCents(125050L))
        assertEquals("৳200/hr", Formatters.formatHourlyCents(20000L))
        assertEquals(12550L, Formatters.parseDollarsToCents("125.50"))
        assertEquals(7000L, Formatters.parseDollarsToCents("৳70"))
        assertEquals(0L, Formatters.parseDollarsToCents(""))
        assertEquals(null, Formatters.parseDollarsToCents("-5.00"))
    }

    @Test
    fun `FoodiDailyQuestSpec evaluates all 12 default tiers and modified goals accurately`() {
        val tiers = FoodiDailyQuestSpec.DEFAULT_TIERS
        assertEquals(12, tiers.size)

        val eval0 = FoodiDailyQuestSpec.evaluate(tiers, 3)
        assertNull(eval0.unlockedTier)
        assertEquals(0L, eval0.unlockedBonusCents)
        assertEquals(4, eval0.nextTargetDrops)

        val expectedMilestones = listOf(
            4 to 3000L,
            7 to 7000L,
            9 to 10000L,
            11 to 14000L,
            13 to 18000L,
            15 to 22000L,
            17 to 30000L,
            19 to 35000L,
            22 to 45000L,
            24 to 55000L,
            26 to 60000L,
            30 to 65000L
        )
        expectedMilestones.forEach { (drops, expectedBonusCents) ->
            val ev = FoodiDailyQuestSpec.evaluate(tiers, drops)
            assertNotNull(ev.unlockedTier)
            assertEquals(expectedBonusCents, ev.unlockedBonusCents)
        }

        val eval23 = FoodiDailyQuestSpec.evaluate(tiers, 23)
        assertEquals(45000L, eval23.unlockedBonusCents)
        assertEquals(24, eval23.nextTargetDrops)

        val eval35 = FoodiDailyQuestSpec.evaluate(tiers, 35)
        assertEquals(65000L, eval35.unlockedBonusCents)
        assertNull(eval35.nextTier)

        val customTiers = FoodiDailyQuestSpec.normalizeTiers(
            listOf(
                DailyQuestTier(10, 15000L),
                DailyQuestTier(5, 5000L),
                DailyQuestTier(5, 8000L)
            )
        )
        assertEquals(2, customTiers.size)
        assertEquals(5, customTiers.first().targetDrops)
        assertEquals(15000L, FoodiDailyQuestSpec.evaluate(customTiers, 12).unlockedBonusCents)
    }

    @Test
    fun `computeMerchantSuggestions ranks by frequency then recency`() {
        val orders = listOf(
            DeliveryOrder(id = "1", merchantName = "Chillox", completedAtMillis = 1000L),
            DeliveryOrder(id = "2", merchantName = "Kacchi Bhai", completedAtMillis = 2000L),
            DeliveryOrder(id = "3", merchantName = "Chillox", completedAtMillis = 3000L),
            DeliveryOrder(id = "4", merchantName = "Sultan's Dine", completedAtMillis = 5000L),
            DeliveryOrder(id = "5", merchantName = "Kacchi Bhai", completedAtMillis = 4000L)
        )
        val ranked = MetricsCalculator.computeMerchantSuggestions(orders)
        assertEquals(listOf("Kacchi Bhai", "Chillox", "Sultan's Dine"), ranked)
    }

    @Test
    fun `shiftsForLocalDate and custom date time filter narrow data accurately`() {
        val cal = Calendar.getInstance()
        cal.set(2026, Calendar.NOVEMBER, 20, 10, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val day1Morning = cal.timeInMillis
        val day1Afternoon = day1Morning + 4 * 3_600_000L

        cal.add(Calendar.DAY_OF_YEAR, 1)
        val day2Morning = cal.timeInMillis

        val s1 = ShiftRecord(
            id = "s1",
            platform = "Foodi",
            startedAtMillis = day1Morning,
            endedAtMillis = day1Afternoon,
            status = ShiftRecord.STATUS_COMPLETED
        )
        val s2 = ShiftRecord(
            id = "s2",
            platform = "Foodi",
            startedAtMillis = day2Morning,
            endedAtMillis = day2Morning + 2 * 3_600_000L,
            status = ShiftRecord.STATUS_COMPLETED
        )

        val day1Shifts = MetricsCalculator.shiftsForLocalDate(listOf(s1, s2), day1Morning)
        assertEquals(listOf("s1"), day1Shifts.map { it.id })

        val o1 = DeliveryOrder(id = "o1", shiftId = "s1", basePayCents = 5000L, tipCents = 1000L, completedAtMillis = day1Morning + 30 * 60_000L)
        val o2 = DeliveryOrder(id = "o2", shiftId = "s2", basePayCents = 8000L, tipCents = 2000L, completedAtMillis = day2Morning + 30 * 60_000L)

        val customFilter = DateTimeFilter(
            preset = TimeFilterPreset.CUSTOM,
            customStartMillis = FoodiDailyQuestSpec.dayStartMillis(day1Morning),
            customEndMillis = FoodiDailyQuestSpec.dayEndMillis(day1Morning)
        )
        val filtered = MetricsCalculator.computeFilteredMetrics(
            shifts = listOf(s1, s2),
            orders = listOf(o1, o2),
            quests = emptyList(),
            filter = customFilter,
            nowMillis = day2Morning + 7_200_000L
        )
        assertEquals(1, filtered.totalShifts)
        assertEquals(1, filtered.totalOrders)
        assertEquals(6000L, filtered.totalEarningsCents)
        assertTrue(MetricsCalculator.formatFilterSummary(customFilter).contains("→"))
    }

    @Test
    fun `computeVaultSummary tracks deposits, disbursements, available balance, and today stored accurately`() {
        val cal = Calendar.getInstance()
        cal.set(2026, Calendar.DECEMBER, 9, 21, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val yesterdayEvening = cal.timeInMillis

        cal.add(Calendar.DAY_OF_YEAR, 1)
        val todayEvening = cal.timeInMillis

        val transactions = listOf(
            VaultTransaction(
                id = "v1",
                type = VaultTransaction.TYPE_DEPOSIT,
                amountCents = 120_000L, // ৳1,200
                occurredAtMillis = yesterdayEvening,
                note = "Day 1 EOD"
            ),
            VaultTransaction(
                id = "v2",
                type = VaultTransaction.TYPE_DEPOSIT,
                amountCents = 85_000L, // ৳850
                occurredAtMillis = todayEvening - 3_600_000L,
                note = "Day 2 EOD"
            ),
            VaultTransaction(
                id = "v3",
                type = VaultTransaction.TYPE_DISBURSEMENT,
                amountCents = 50_000L, // ৳500
                occurredAtMillis = todayEvening,
                note = "bKash cashout"
            )
        )

        val summaryToday = MetricsCalculator.computeVaultSummary(
            transactions = transactions,
            filter = DateTimeFilter(preset = TimeFilterPreset.TODAY),
            nowMillis = todayEvening + 60_000L
        )

        assertEquals(205_000L, summaryToday.totalStoredCents)
        assertEquals(50_000L, summaryToday.totalDisbursedCents)
        assertEquals(155_000L, summaryToday.currentBalanceCents)
        assertEquals(85_000L, summaryToday.todayStoredCents)
        assertEquals(85_000L, summaryToday.storedInFilterCents)
        assertEquals(50_000L, summaryToday.disbursedInFilterCents)
        assertEquals(2, summaryToday.depositCount)
        assertEquals(1, summaryToday.disbursementCount)
        assertEquals(listOf("v3", "v2", "v1"), summaryToday.transactions.map { it.id })
    }
}
