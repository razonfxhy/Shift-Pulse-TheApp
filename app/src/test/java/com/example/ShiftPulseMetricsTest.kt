package com.example

import com.example.model.DailyQuestTier
import com.example.model.DateTimeFilter
import com.example.model.DeliveryOrder
import com.example.model.FoodiDailyQuestSpec
import com.example.model.Formatters
import com.example.model.LentRecord
import com.example.model.MetricsCalculator
import com.example.model.QuestBonus
import com.example.model.ShiftRecord
import com.example.model.TimeFilterPreset
import com.example.model.TrendRange
import com.example.model.VaultTransaction
import com.example.update.InAppUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun `computeTopPerformance ranks top days and top restaurants across all time and custom date-time windows`() {
        val cal = Calendar.getInstance()
        cal.set(2026, Calendar.DECEMBER, 8, 10, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val day1Morning = cal.timeInMillis // 10:00 AM

        cal.add(Calendar.DAY_OF_YEAR, 1)
        val day2Morning = cal.timeInMillis // Dec 9, 10:00 AM
        val day2Evening = day2Morning + 9 * 3_600_000L // Dec 9, 7:00 PM

        val shifts = listOf(
            ShiftRecord(
                id = "s1",
                platform = "Foodi",
                startedAtMillis = day1Morning,
                endedAtMillis = day1Morning + 4 * 3_600_000L, // 4h
                status = ShiftRecord.STATUS_COMPLETED
            ),
            ShiftRecord(
                id = "s2",
                platform = "Foodi",
                startedAtMillis = day2Morning,
                endedAtMillis = day2Morning + 2 * 3_600_000L, // 2h -> higher TK/hr
                status = ShiftRecord.STATUS_COMPLETED
            )
        )

        val orders = listOf(
            DeliveryOrder(
                id = "o1",
                shiftId = "s1",
                platform = "Foodi",
                merchantName = "Kacchi Bhai",
                basePayCents = 8000L,
                tipCents = 2000L,
                completedAtMillis = day1Morning + 30 * 60_000L
            ),
            DeliveryOrder(
                id = "o2",
                shiftId = "s1",
                platform = "Foodi",
                merchantName = "kacchi bhai ",
                basePayCents = 7000L,
                tipCents = 0L,
                completedAtMillis = day1Morning + 90 * 60_000L
            ),
            DeliveryOrder(
                id = "o3",
                shiftId = "s1",
                platform = "Foodi",
                merchantName = "Chillox",
                basePayCents = 6000L,
                tipCents = 4000L,
                completedAtMillis = day1Morning + 120 * 60_000L
            ),
            DeliveryOrder(
                id = "o4",
                shiftId = "s2",
                platform = "Foodi",
                merchantName = "Sultan's Dine",
                basePayCents = 18000L,
                tipCents = 5000L,
                completedAtMillis = day2Morning + 45 * 60_000L
            ),
            DeliveryOrder(
                id = "o5",
                shiftId = "s2",
                platform = "Foodi",
                merchantName = "Kacchi Bhai",
                basePayCents = 9000L,
                tipCents = 1000L,
                completedAtMillis = day2Evening
            )
        )

        val quests = listOf(
            QuestBonus(
                id = "q1",
                title = "Daily Quest",
                platform = "Foodi",
                targetDeliveries = 3L,
                completedDeliveries = 3L,
                bonusAmountCents = 10000L,
                status = QuestBonus.STATUS_CLAIMED,
                earnedAtMillis = day1Morning + 180 * 60_000L
            )
        )

        val allTime = MetricsCalculator.computeTopPerformance(
            shifts = shifts,
            orders = orders,
            quests = quests,
            filter = DateTimeFilter(preset = TimeFilterPreset.ALL),
            nowMillis = day2Evening + 60_000L
        )

        assertEquals(5, allTime.totalFilteredOrders)
        assertEquals(3, allTime.uniqueRestaurantsCount)
        assertEquals(2, allTime.activeDaysCount)
        // Day 1 total = 10000 + 7000 + 10000 + 10000(quest) = 37000 over 4h (9250/hr), 3 orders
        // Day 2 total = 23000 + 10000 = 33000 over 2h (16500/hr), 2 orders
        assertEquals(FoodiDailyQuestSpec.dayStartMillis(day1Morning), allTime.topDaysByEarnings.first().dayStartMillis)
        assertEquals(37000L, allTime.topDaysByEarnings.first().totalEarningsCents)
        assertEquals(FoodiDailyQuestSpec.dayStartMillis(day1Morning), allTime.topDaysByOrders.first().dayStartMillis)
        assertEquals(FoodiDailyQuestSpec.dayStartMillis(day2Morning), allTime.topDaysByHourly.first().dayStartMillis)
        assertEquals(16500L, allTime.topDaysByHourly.first().hourlyAverageCents)

        // Restaurants All Time:
        // Kacchi Bhai: 3 orders, 24000+3000=27000, tips=3000 (2 tipped)
        // Sultan's Dine: 1 order, 23000, tips=5000 (1 tipped)
        // Chillox: 1 order, 10000, tips=4000 (1 tipped)
        assertEquals("Kacchi Bhai", allTime.topRestaurantsByOrders.first().merchantName)
        assertEquals(3, allTime.topRestaurantsByOrders.first().orderCount)
        assertEquals(27000L, allTime.topRestaurantsByOrders.first().totalEarnedCents)
        assertEquals(2, allTime.topRestaurantsByOrders.first().tippedOrderCount)
        assertEquals("Sultan's Dine", allTime.topRestaurantsByTips.first().merchantName)

        // Custom exact time window: Day 2 morning only (excludes day2Evening)
        val morningOnly = DateTimeFilter(
            preset = TimeFilterPreset.CUSTOM,
            customStartMillis = day2Morning,
            customEndMillis = day2Morning + 3 * 3_600_000L
        )
        val morningSummary = MetricsCalculator.computeTopPerformance(
            shifts = shifts,
            orders = orders,
            quests = quests,
            filter = morningOnly,
            nowMillis = day2Evening + 60_000L
        )
        assertEquals(1, morningSummary.totalFilteredOrders)
        assertEquals(1, morningSummary.uniqueRestaurantsCount)
        assertEquals("Sultan's Dine", morningSummary.topRestaurantsByOrders.first().merchantName)
        assertEquals(23000L, morningSummary.totalFilteredEarningsCents)
    }

    @Test
    fun `InAppUpdateManager strips leading v and compares numeric version segments accurately`() {
        assertEquals("1.2.3", InAppUpdateManager.stripLeadingV("v1.2.3"))
        assertEquals("2.0.0", InAppUpdateManager.stripLeadingV(" V2.0.0 "))
        assertEquals(listOf(1, 10, 2), InAppUpdateManager.parseNumericSegments("v1.10.2"))

        assertTrue(InAppUpdateManager.isNewerVersion("v1.0.1", "1.0.0"))
        assertTrue(InAppUpdateManager.isNewerVersion("v1.10.0", "1.2.0"))
        assertTrue(InAppUpdateManager.isNewerVersion("2.0", "1.9.9"))
        assertTrue(InAppUpdateManager.isNewerVersion("v1.2.0.1", "1.2.0"))

        assertFalse(InAppUpdateManager.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(InAppUpdateManager.isNewerVersion("v1.2", "1.2.0"))
        assertFalse(InAppUpdateManager.isNewerVersion("v1.1.9", "1.2.0"))
        assertFalse(InAppUpdateManager.isNewerVersion("v0.9.5", "1.0.0"))
    }

    @Test
    fun `computeLentSummary and computeIncomeVsStored calculate gaps, overdue loans, and receivable accurately`() {
        val cal = Calendar.getInstance()
        cal.set(2026, Calendar.DECEMBER, 10, 14, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val now = cal.timeInMillis

        val orders = listOf(
            DeliveryOrder(
                id = "o_yesterday",
                basePayCents = 100_000L, // ৳1,000 yesterday
                tipCents = 10_000L,      // ৳100 yesterday
                completedAtMillis = now - 86_400_000L
            ),
            DeliveryOrder(
                id = "o_today",
                basePayCents = 80_000L,  // ৳800 today
                tipCents = 10_000L,      // ৳100 today
                completedAtMillis = now - 3_600_000L
            )
        )
        val quests = listOf(
            QuestBonus(
                id = "q_today",
                bonusAmountCents = 10_000L, // ৳100 today
                status = QuestBonus.STATUS_CLAIMED,
                earnedAtMillis = now - 1_800_000L
            )
        )
        val vaultTx = listOf(
            VaultTransaction(
                id = "v1",
                type = VaultTransaction.TYPE_DEPOSIT,
                amountCents = 90_000L, // ৳900 stored yesterday
                occurredAtMillis = now - 80_000_000L
            ),
            VaultTransaction(
                id = "v2",
                type = VaultTransaction.TYPE_DEPOSIT,
                amountCents = 60_000L, // ৳600 stored today
                occurredAtMillis = now - 600_000L
            ),
            VaultTransaction(
                id = "v3",
                type = VaultTransaction.TYPE_DISBURSEMENT,
                amountCents = 30_000L, // ৳300 disbursed today
                occurredAtMillis = now - 300_000L
            )
        )
        val lentRecords = listOf(
            LentRecord(
                id = "l_overdue",
                borrowerName = "Rahim",
                amountCents = 50_000L,
                returnedAmountCents = 20_000L,
                lentAtMillis = now - 5 * 86_400_000L,
                dueBackAtMillis = now - 86_400_000L,
                status = LentRecord.STATUS_OUTSTANDING
            ),
            LentRecord(
                id = "l_active",
                borrowerName = "Karim",
                amountCents = 40_000L,
                returnedAmountCents = 0L,
                lentAtMillis = now - 86_400_000L,
                dueBackAtMillis = now + 3 * 86_400_000L,
                status = LentRecord.STATUS_OUTSTANDING
            ),
            LentRecord(
                id = "l_returned",
                borrowerName = "Rahim",
                amountCents = 25_000L,
                returnedAmountCents = 25_000L,
                lentAtMillis = now - 10 * 86_400_000L,
                dueBackAtMillis = now - 7 * 86_400_000L,
                returnedAtMillis = now - 6 * 86_400_000L,
                status = LentRecord.STATUS_RETURNED
            )
        )

        val filter = DateTimeFilter(preset = TimeFilterPreset.TODAY)
        val vaultSummary = MetricsCalculator.computeVaultSummary(vaultTx, filter, now, lentRecords)
        val lentSummary = MetricsCalculator.computeLentSummary(lentRecords, now)
        val comparison = MetricsCalculator.computeIncomeVsStored(
            orders = orders,
            quests = quests,
            vaultSummary = vaultSummary,
            lentSummary = lentSummary,
            filter = filter,
            nowMillis = now
        )

        assertEquals(70_000L, lentSummary.totalOutstandingCents) // 30k + 40k
        assertEquals(2, lentSummary.activeLoansCount)
        assertEquals(1, lentSummary.overdueLoansCount)
        assertEquals(1, lentSummary.returnedLoansCount)
        assertEquals(listOf("Rahim", "Karim"), lentSummary.borrowerSuggestions)

        assertEquals(100_000L, comparison.todayIncomeCents) // 90k orders + 10k quest
        assertEquals(60_000L, comparison.todayStoredCents)
        assertEquals(40_000L, comparison.todayDifferenceCents)

        assertEquals(210_000L, comparison.lifetimeIncomeCents)
        assertEquals(150_000L, comparison.lifetimeStoredCents)
        assertEquals(120_000L, comparison.reserveBeforeLentCents) // 150k stored - 30k disbursed
        assertEquals(50_000L, comparison.currentCashHeldCents)   // 120k reserve - 70k pending lent
        assertEquals(50_000L, vaultSummary.currentBalanceCents)
        assertEquals(60_000L, comparison.lifetimeIncomeVsStoredDiffCents)
        assertEquals(160_000L, comparison.lifetimeIncomeVsCashDiffCents) // 210k - 50k
        assertEquals(70_000L, comparison.pendingLentCents)
        assertEquals(120_000L, comparison.effectiveCashWithLentCents) // 50k + 70k
    }

    @Test
    fun `computeVaultSummary minuses pending lent and traces reserve before and after disbursed time`() {
        val base = 1_765_000_000_000L
        val transactions = listOf(
            VaultTransaction(
                id = "d1",
                type = VaultTransaction.TYPE_DEPOSIT,
                amountCents = 100_000L,
                grossAmountCents = 120_000L,
                expenseAmountCents = 20_000L,
                expenseSummary = "Fuel ৳200",
                settledForDayKey = "2026-12-09",
                occurredAtMillis = base + 1_000L
            ),
            VaultTransaction(
                id = "d2",
                type = VaultTransaction.TYPE_DEPOSIT,
                amountCents = 80_000L,
                occurredAtMillis = base + 2_000L
            ),
            VaultTransaction(
                id = "w1",
                type = VaultTransaction.TYPE_DISBURSEMENT,
                amountCents = 70_000L,
                occurredAtMillis = base + 3_000L
            ),
            VaultTransaction(
                id = "d3",
                type = VaultTransaction.TYPE_DEPOSIT,
                amountCents = 50_000L,
                occurredAtMillis = base + 4_000L
            )
        )
        val lentRecords = listOf(
            LentRecord(
                id = "l1",
                borrowerName = "Sakib",
                amountCents = 30_000L,
                returnedAmountCents = 10_000L,
                lentAtMillis = base + 2_500L,
                dueBackAtMillis = base + 100_000L,
                status = LentRecord.STATUS_OUTSTANDING
            )
        )

        val summary = MetricsCalculator.computeVaultSummary(
            transactions = transactions,
            filter = DateTimeFilter(preset = TimeFilterPreset.ALL),
            nowMillis = base + 5_000L,
            lentRecords = lentRecords
        )

        assertEquals(230_000L, summary.totalStoredCents)
        assertEquals(20_000L, summary.totalExpensesDeductedCents)
        assertEquals(250_000L, summary.totalGrossCashSettledCents)
        assertEquals(70_000L, summary.totalDisbursedCents)
        assertEquals(160_000L, summary.reserveBeforeLentCents) // 230k - 70k
        assertEquals(20_000L, summary.pendingLentCents)
        assertEquals(140_000L, summary.currentBalanceCents) // 160k - 20k pending lent

        // Disbursed at base+3000: only d1 (100k) + d2 (80k) existed BEFORE disbursement time
        assertEquals(180_000L, summary.reserveBeforeLastDisbursementCents)
        assertEquals(110_000L, summary.reserveRemainingFromBeforeDisbursementCents) // 180k - 70k
        assertEquals(50_000L, summary.storedAfterLastDisbursementCents) // d3 added after w1

        val w1Meta = summary.ledgerMetaByTxId["w1"]
        assertNotNull(w1Meta)
        assertEquals(180_000L, w1Meta!!.reserveBeforeCents)
        assertEquals(110_000L, w1Meta.reserveAfterCents)
        assertEquals(20_000L, w1Meta.pendingLentAtTimeCents)
        assertEquals(90_000L, w1Meta.cashAvailableAfterCents)

        // Check chronological snapshot before d2 (at base+1500): only d1 (100k) available, no lent yet
        val beforeD2 = MetricsCalculator.computeReserveAvailableAt(
            transactions = transactions,
            lentRecords = lentRecords,
            targetTimeMillis = base + 1_500L
        )
        assertEquals(100_000L, beforeD2.reserveBeforeLoansCents)
        assertEquals(0L, beforeD2.pendingLentAtTimeCents)
        assertEquals(100_000L, beforeD2.availableCashCents)
    }

    @Test
    fun `computeSettlementCandidates includes 4 to 8 AM work cycle and sums expenses`() {
        val cal = Calendar.getInstance()
        cal.set(2026, Calendar.DECEMBER, 10, 6, 30, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val morningNow = cal.timeInMillis // 6:30 AM Dec 10

        cal.set(2026, Calendar.DECEMBER, 9, 14, 0, 0)
        val yesterdayDayOrderMs = cal.timeInMillis
        cal.set(2026, Calendar.DECEMBER, 10, 2, 30, 0)
        val lateNightOrderMs = cal.timeInMillis // 2:30 AM Dec 10 belongs to Dec 9 work cycle
        cal.set(2026, Calendar.DECEMBER, 10, 6, 0, 0)
        val morningSettleMs = cal.timeInMillis

        assertTrue(MetricsCalculator.isMorningSettlementHours(morningNow))

        val orders = listOf(
            DeliveryOrder(id = "o1", basePayCents = 80_000L, tipCents = 5_000L, completedAtMillis = yesterdayDayOrderMs),
            DeliveryOrder(id = "o2", basePayCents = 30_000L, tipCents = 5_000L, completedAtMillis = lateNightOrderMs)
        )
        val quests = listOf(
            QuestBonus(
                id = "q1",
                bonusAmountCents = 10_000L,
                status = QuestBonus.STATUS_CLAIMED,
                earnedAtMillis = yesterdayDayOrderMs
            )
        )
        val yesterdayKey = FoodiDailyQuestSpec.dayKeyForMillis(yesterdayDayOrderMs)
        val vaultTx = listOf(
            VaultTransaction(
                id = "vs1",
                type = VaultTransaction.TYPE_DEPOSIT,
                amountCents = 95_000L,
                grossAmountCents = 115_000L,
                expenseAmountCents = 20_000L,
                expenseSummary = "Fuel ৳150, Food ৳50",
                settledForDayKey = yesterdayKey,
                occurredAtMillis = morningSettleMs
            )
        )

        val candidates = MetricsCalculator.computeSettlementCandidates(
            orders = orders,
            quests = quests,
            vaultTransactions = vaultTx,
            nowMillis = morningNow
        )

        val cycleCandidate = candidates.first { it.id == "yesterday_cycle" }
        assertEquals(yesterdayKey, cycleCandidate.dayKey)
        assertEquals(2, cycleCandidate.orderCount)
        assertEquals(130_000L, cycleCandidate.appEarningsCents) // 85k + 35k + 10k quest
        assertEquals(95_000L, cycleCandidate.alreadyStoredNetCents)
        assertEquals(20_000L, cycleCandidate.alreadyDeductedExpensesCents)

        val yesterdayCal = candidates.first { it.id == "yesterday_cal" }
        assertEquals(1, yesterdayCal.orderCount) // excludes 2:30 AM next-day drop
        assertEquals(95_000L, yesterdayCal.appEarningsCents)
    }

    @Test
    fun `findLastEndedShiftSummary picks most recently ended completed shift and ignores active shifts`() {
        val olderCompleted = com.example.model.ShiftSummary(
            shift = ShiftRecord(
                id = "s_old",
                platform = "Foodi",
                startedAtMillis = 1_000L,
                endedAtMillis = 5_000L,
                status = ShiftRecord.STATUS_COMPLETED
            ),
            orders = emptyList(),
            totalBasePayCents = 5000L,
            totalTipCents = 0L
        )
        val latestCompleted = com.example.model.ShiftSummary(
            shift = ShiftRecord(
                id = "s_latest",
                platform = "Foodi",
                startedAtMillis = 2_000L,
                endedAtMillis = 9_000L,
                status = ShiftRecord.STATUS_COMPLETED
            ),
            orders = emptyList(),
            totalBasePayCents = 8000L,
            totalTipCents = 1000L
        )
        val activeShift = com.example.model.ShiftSummary(
            shift = ShiftRecord(
                id = "s_active",
                platform = "Foodi",
                startedAtMillis = 12_000L,
                endedAtMillis = null,
                status = ShiftRecord.STATUS_ACTIVE
            ),
            orders = emptyList(),
            totalBasePayCents = 0L,
            totalTipCents = 0L
        )

        assertNull(MetricsCalculator.findLastEndedShiftSummary(emptyList()))
        assertNull(MetricsCalculator.findLastEndedShiftSummary(listOf(activeShift)))

        val found = MetricsCalculator.findLastEndedShiftSummary(
            listOf(olderCompleted, activeShift, latestCompleted)
        )
        assertNotNull(found)
        assertEquals("s_latest", found?.shift?.id)
    }

    @Test
    fun `formatTakaInt and formatSignedTakaInt produce clean integer Taka strings without decimals`() {
        assertEquals("৳0", Formatters.formatTakaInt(0L))
        assertEquals("৳450", Formatters.formatTakaInt(45000L))
        assertEquals("৳1,251", Formatters.formatTakaInt(125075L))
        assertEquals("-৳200", Formatters.formatTakaInt(-20000L))

        assertEquals("৳0", Formatters.formatSignedTakaInt(0L))
        assertEquals("+৳150", Formatters.formatSignedTakaInt(15000L))
        assertEquals("-৳75", Formatters.formatSignedTakaInt(-7500L))
        assertEquals("500", Formatters.formatInputInt(50000L))
        assertEquals("0", Formatters.formatInputInt(0L))
    }

    @Test
    fun `computeShiftReconciliation calculates expected cash, COD liability, net take-home profit, and variance statuses`() {
        val now = 1_765_500_000_000L
        val shift = ShiftRecord(
            id = "s_recon",
            userId = "u1",
            platform = "Foodi",
            startedAtMillis = now - 3 * 3_600_000L,
            status = ShiftRecord.STATUS_ACTIVE,
            openingCashCents = 50_000L,     // ৳500
            codCollectedCents = 180_000L,   // ৳1,800
            instantCashCents = 20_000L,     // ৳200
            codDepositedCents = 100_000L,   // ৳1,000
            totalExpensesCents = 15_000L    // ৳150
        )
        val orders = listOf(
            DeliveryOrder(
                id = "o1",
                shiftId = "s_recon",
                platform = "Foodi",
                basePayCents = 60_000L,
                tipCents = 10_000L,
                completedAtMillis = now - 2 * 3_600_000L
            ),
            DeliveryOrder(
                id = "o2",
                shiftId = "s_recon",
                platform = "Foodi",
                basePayCents = 40_000L,
                tipCents = 0L,
                completedAtMillis = now - 3_600_000L
            )
        )
        val summary = com.example.model.ShiftSummary(
            shift = shift,
            orders = orders,
            totalBasePayCents = 100_000L,
            totalTipCents = 10_000L,
            questBonusCents = 20_000L
        )
        // Expected cash = (500 + 1800 + 200) - (150 + 1000) = 2500 - 1150 = ৳1,350 (135_000)
        // COD liability = 1800 - 1000 = ৳800 (80_000)
        // App earnings = 600 + 100 + 400 + 200 quest = ৳1,300 (130_000)
        // Net take-home = 1300 - 150 = ৳1,150 (115_000)

        val balanced = MetricsCalculator.computeShiftReconciliation(
            summary = summary,
            expenses = emptyList(),
            cashLogs = emptyList(),
            totalSpentTodayCents = 15_000L,
            actualCashInHandCents = 135_000L
        )
        assertEquals(135_000L, balanced.expectedCashInHandCents)
        assertEquals(80_000L, balanced.codLiabilityCents)
        assertEquals(130_000L, balanced.appEarningsCents)
        assertEquals(115_000L, balanced.netTakeHomeProfitCents)
        assertEquals(0L, balanced.varianceCents)
        assertEquals(ShiftRecord.VARIANCE_BALANCED, balanced.varianceStatus)

        val surplus = MetricsCalculator.computeShiftReconciliation(
            summary = summary,
            expenses = emptyList(),
            cashLogs = emptyList(),
            totalSpentTodayCents = 15_000L,
            actualCashInHandCents = 140_000L
        )
        assertEquals(5_000L, surplus.varianceCents)
        assertEquals(ShiftRecord.VARIANCE_SURPLUS, surplus.varianceStatus)

        val short = MetricsCalculator.computeShiftReconciliation(
            summary = summary,
            expenses = emptyList(),
            cashLogs = emptyList(),
            totalSpentTodayCents = 15_000L,
            actualCashInHandCents = 125_000L
        )
        assertEquals(-10_000L, short.varianceCents)
        assertEquals(ShiftRecord.VARIANCE_SHORT, short.varianceStatus)
    }

    @Test
    fun `computeTotalSpentTodayCents sums today shifts and active expenses without yesterday leakage`() {
        val cal = Calendar.getInstance()
        cal.set(2026, Calendar.DECEMBER, 15, 22, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val todayMs = cal.timeInMillis
        val yesterdayMs = todayMs - 86_400_000L

        val shiftToday = ShiftRecord(
            id = "s_today",
            startedAtMillis = todayMs - 3_600_000L,
            status = ShiftRecord.STATUS_ACTIVE,
            totalExpensesCents = 5_000L
        )
        val earlierShiftToday = ShiftRecord(
            id = "s_earlier_today",
            startedAtMillis = todayMs - 6 * 3_600_000L,
            endedAtMillis = todayMs - 4 * 3_600_000L,
            status = ShiftRecord.STATUS_COMPLETED,
            totalExpensesCents = 4_000L
        )
        val shiftYesterday = ShiftRecord(
            id = "s_yest",
            startedAtMillis = yesterdayMs - 3_600_000L,
            endedAtMillis = yesterdayMs,
            status = ShiftRecord.STATUS_COMPLETED,
            totalExpensesCents = 25_000L
        )
        val expenses = listOf(
            com.example.model.ShiftExpense(id = "e1", shiftId = "s_today", amountCents = 2_000L, category = "Tea", occurredAtMillis = todayMs - 1_200_000L),
            com.example.model.ShiftExpense(id = "e2", shiftId = "s_today", amountCents = 5_000L, category = "Snack", occurredAtMillis = todayMs - 600_000L)
        )

        val total = MetricsCalculator.computeTotalSpentTodayCents(
            shifts = listOf(shiftToday, earlierShiftToday, shiftYesterday),
            activeShiftId = "s_today",
            activeShiftExpenses = expenses,
            nowMillis = todayMs
        )
        // earlierShiftToday (4000) + max(activeList 7000, shiftToday.totalExpensesCents 5000) = 11000; yesterday (25000) excluded
        assertEquals(11_000L, total)
    }
}
