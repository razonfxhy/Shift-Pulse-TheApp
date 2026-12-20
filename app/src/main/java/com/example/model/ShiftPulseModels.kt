package com.example.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.DecimalFormat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

@Immutable
@Keep
@IgnoreExtraProperties
data class ShiftRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val platform: String = DeliveryPlatform.FOODI.displayName,
    val startedAtMillis: Long = 0L,
    val endedAtMillis: Long? = null,
    val status: String = STATUS_ACTIVE,
    val notes: String = "",
    val openingCashCents: Long = 0L,
    val codCollectedCents: Long = 0L,
    val instantCashCents: Long = 0L,
    val codDepositedCents: Long = 0L,
    val totalExpensesCents: Long = 0L,
    val actualCashInHandCents: Long? = null,
    val netTakeHomeProfitCents: Long = 0L,
    val cashVarianceCents: Long? = null,
    val cashVarianceStatus: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val expectedCashInHandCents: Long
        get() = (openingCashCents + codCollectedCents + instantCashCents) - (totalExpensesCents + codDepositedCents)

    val codLiabilityCents: Long
        get() = codCollectedCents - codDepositedCents

    fun hasCashActivity(): Boolean {
        return openingCashCents > 0L ||
            codCollectedCents > 0L ||
            instantCashCents > 0L ||
            codDepositedCents > 0L ||
            totalExpensesCents > 0L ||
            actualCashInHandCents != null ||
            cashVarianceStatus.isNotEmpty()
    }

    fun durationMillis(nowMillis: Long): Long {
        val end = endedAtMillis ?: nowMillis
        return (end - startedAtMillis).coerceAtLeast(0L)
    }

    companion object {
        const val STATUS_ACTIVE = "active"
        const val STATUS_COMPLETED = "completed"
        const val VARIANCE_BALANCED = "balanced"
        const val VARIANCE_SURPLUS = "surplus"
        const val VARIANCE_SHORT = "short"

        fun varianceStatusFor(varianceCents: Long): String = when {
            varianceCents == 0L -> VARIANCE_BALANCED
            varianceCents > 0L -> VARIANCE_SURPLUS
            else -> VARIANCE_SHORT
        }
    }
}

@Immutable
@Keep
@IgnoreExtraProperties
data class ShiftExpense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val shiftId: String = "",
    val category: String = "",
    val amountCents: Long = 0L,
    val note: String = "",
    val occurredAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class ShiftCashLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val shiftId: String = "",
    val type: String = TYPE_COD_DEPOSIT,
    val channel: String = CHANNEL_BKASH,
    val amountCents: Long = 0L,
    val note: String = "",
    val occurredAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isCodDeposit(): Boolean = type == TYPE_COD_DEPOSIT
    fun isCodCollected(): Boolean = type == TYPE_COD_COLLECTED
    fun isInstantCash(): Boolean = type == TYPE_INSTANT_CASH

    companion object {
        const val TYPE_COD_COLLECTED = "cod_collected"
        const val TYPE_INSTANT_CASH = "instant_cash"
        const val TYPE_COD_DEPOSIT = "cod_deposit"

        const val CHANNEL_BKASH = "bKash"
        const val CHANNEL_NAGAD = "Nagad"
        const val CHANNEL_CASH_HUB = "Cash/Hub"
        const val CHANNEL_CUSTOMER = "Customer"
    }
}

@Immutable
data class ExpensePreset(
    val category: String,
    val defaultAmountCents: Long?
)

object ShiftExpensePresets {
    val ALL: List<ExpensePreset> = listOf(
        ExpensePreset("Tea", 20_00L),
        ExpensePreset("Snack", 50_00L),
        ExpensePreset("Drink", 35_00L),
        ExpensePreset("Smoke", 20_00L),
        ExpensePreset("Charging/Data", null),
        ExpensePreset("Misc", null)
    )
}

@Immutable
data class ShiftReconciliationSummary(
    val openingCashCents: Long = 0L,
    val codCollectedCents: Long = 0L,
    val instantCashCents: Long = 0L,
    val codDepositedCents: Long = 0L,
    val totalExpensesCents: Long = 0L,
    val totalSpentTodayCents: Long = 0L,
    val deliveryFareCents: Long = 0L,
    val tipsCents: Long = 0L,
    val questBonusCents: Long = 0L,
    val actualCashInHandCents: Long? = null
) {
    val appEarningsCents: Long
        get() = deliveryFareCents + tipsCents + questBonusCents

    val codLiabilityCents: Long
        get() = codCollectedCents - codDepositedCents

    val expectedCashInHandCents: Long
        get() = (openingCashCents + codCollectedCents + instantCashCents) - (totalExpensesCents + codDepositedCents)

    val netTakeHomeProfitCents: Long
        get() = appEarningsCents - totalExpensesCents

    val varianceCents: Long?
        get() = actualCashInHandCents?.let { it - expectedCashInHandCents }

    val varianceStatus: String
        get() = varianceCents?.let { ShiftRecord.varianceStatusFor(it) } ?: ""
}

@Immutable
@Keep
@IgnoreExtraProperties
data class DeliveryOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val shiftId: String = "",
    val platform: String = DeliveryPlatform.FOODI.displayName,
    val merchantName: String = "",
    val basePayCents: Long = 0L,
    val tipCents: Long = 0L,
    val completedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalCents: Long
        get() = basePayCents + tipCents
}

@Immutable
@Keep
@IgnoreExtraProperties
data class QuestBonus(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val platform: String = DeliveryPlatform.FOODI.displayName,
    val targetDeliveries: Long = 1L,
    val completedDeliveries: Long = 0L,
    val bonusAmountCents: Long = 0L,
    val status: String = STATUS_IN_PROGRESS,
    val earnedAtMillis: Long? = null,
    val questType: String = TYPE_CUSTOM,
    val dayKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val progressFraction: Float
        get() = if (targetDeliveries <= 0L) 0f
        else (completedDeliveries.toFloat() / targetDeliveries.toFloat()).coerceIn(0f, 1f)

    val isDailyLadder: Boolean
        get() = questType == TYPE_DAILY_LADDER

    companion object {
        const val STATUS_IN_PROGRESS = "in_progress"
        const val STATUS_CLAIMED = "claimed"
        const val TYPE_CUSTOM = "custom"
        const val TYPE_DAILY_LADDER = "daily_ladder"
    }
}

@Immutable
@Keep
@IgnoreExtraProperties
data class VaultTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TYPE_DEPOSIT,
    val amountCents: Long = 0L,
    val occurredAtMillis: Long = 0L,
    val note: String = "",
    val grossAmountCents: Long = 0L,
    val expenseAmountCents: Long = 0L,
    val expenseSummary: String = "",
    val settledForDayKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isDepositEntry(): Boolean = type == TYPE_DEPOSIT

    fun isDisbursementEntry(): Boolean = type == TYPE_DISBURSEMENT

    fun hasExpenseBreakdown(): Boolean = isDepositEntry() && expenseAmountCents > 0L

    companion object {
        const val TYPE_DEPOSIT = "deposit"
        const val TYPE_DISBURSEMENT = "disbursement"
    }
}

@Immutable
data class VaultLedgerEntryMeta(
    val reserveBeforeCents: Long,
    val reserveAfterCents: Long,
    val pendingLentAtTimeCents: Long,
    val cashAvailableAfterCents: Long
)

@Immutable
data class ReserveSnapshotAtTime(
    val targetTimeMillis: Long,
    val storedUpToTimeCents: Long,
    val disbursedUpToTimeCents: Long,
    val reserveBeforeLoansCents: Long,
    val pendingLentAtTimeCents: Long,
    val availableCashCents: Long
)

@Immutable
data class SettlementWindowCandidate(
    val id: String,
    val label: String,
    val rangeDescription: String,
    val dayKey: String,
    val appEarningsCents: Long,
    val orderCount: Int,
    val alreadyStoredNetCents: Long,
    val alreadyDeductedExpensesCents: Long
)

@Immutable
data class VaultSummary(
    val currentBalanceCents: Long = 0L,
    val reserveBeforeLentCents: Long = 0L,
    val pendingLentCents: Long = 0L,
    val totalStoredCents: Long = 0L,
    val totalGrossCashSettledCents: Long = 0L,
    val totalExpensesDeductedCents: Long = 0L,
    val totalDisbursedCents: Long = 0L,
    val todayStoredCents: Long = 0L,
    val todayExpensesDeductedCents: Long = 0L,
    val storedInFilterCents: Long = 0L,
    val expensesInFilterCents: Long = 0L,
    val disbursedInFilterCents: Long = 0L,
    val depositCount: Int = 0,
    val disbursementCount: Int = 0,
    val lastDisbursementMillis: Long? = null,
    val lastDisbursementAmountCents: Long = 0L,
    val reserveBeforeLastDisbursementCents: Long = 0L,
    val reserveRemainingFromBeforeDisbursementCents: Long = 0L,
    val storedAfterLastDisbursementCents: Long = 0L,
    val ledgerMetaByTxId: Map<String, VaultLedgerEntryMeta> = emptyMap(),
    val transactions: List<VaultTransaction> = emptyList()
)

@Immutable
@Keep
@IgnoreExtraProperties
data class LentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val borrowerName: String = "",
    val borrowerPhone: String = "",
    val amountCents: Long = 0L,
    val returnedAmountCents: Long = 0L,
    val lentAtMillis: Long = 0L,
    val dueBackAtMillis: Long = 0L,
    val returnedAtMillis: Long? = null,
    val status: String = STATUS_OUTSTANDING,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val outstandingCents: Long
        get() = if (isReturnedEntry()) 0L else (amountCents - returnedAmountCents).coerceAtLeast(0L)

    fun isReturnedEntry(): Boolean = status == STATUS_RETURNED || (amountCents > 0L && returnedAmountCents >= amountCents)

    fun isOverdue(nowMillis: Long): Boolean = !isReturnedEntry() && dueBackAtMillis in 1L until nowMillis

    companion object {
        const val STATUS_OUTSTANDING = "outstanding"
        const val STATUS_RETURNED = "returned"
    }
}

@Immutable
data class LentSummary(
    val totalOutstandingCents: Long = 0L,
    val totalLentCents: Long = 0L,
    val totalReturnedCents: Long = 0L,
    val activeLoansCount: Int = 0,
    val overdueLoansCount: Int = 0,
    val returnedLoansCount: Int = 0,
    val records: List<LentRecord> = emptyList(),
    val borrowerSuggestions: List<String> = emptyList()
)

@Immutable
data class IncomeVsStoredComparison(
    val todayIncomeCents: Long = 0L,
    val todayStoredCents: Long = 0L,
    val todayExpensesCents: Long = 0L,
    val todayDifferenceCents: Long = 0L,
    val filterLabel: String = "",
    val filteredIncomeCents: Long = 0L,
    val filteredStoredCents: Long = 0L,
    val filteredExpensesCents: Long = 0L,
    val filteredDisbursedCents: Long = 0L,
    val filteredDifferenceCents: Long = 0L,
    val lifetimeIncomeCents: Long = 0L,
    val lifetimeStoredCents: Long = 0L,
    val lifetimeExpensesCents: Long = 0L,
    val lifetimeDisbursedCents: Long = 0L,
    val reserveBeforeLentCents: Long = 0L,
    val currentCashHeldCents: Long = 0L,
    val pendingLentCents: Long = 0L,
    val lifetimeIncomeVsStoredDiffCents: Long = 0L,
    val lifetimeIncomeVsAccountedDiffCents: Long = 0L,
    val lifetimeIncomeVsCashDiffCents: Long = 0L,
    val effectiveCashWithLentCents: Long = 0L
)

@Immutable
data class DailyQuestTier(
    val targetDrops: Int = 1,
    val bonusCents: Long = 0L
)

@Immutable
data class DailyQuestEvaluation(
    val completedDrops: Int,
    val unlockedTier: DailyQuestTier?,
    val nextTier: DailyQuestTier?,
    val unlockedBonusCents: Long,
    val nextTargetDrops: Int,
    val maxTargetDrops: Int
)

object FoodiDailyQuestSpec {
    val DEFAULT_TIERS: List<DailyQuestTier> = listOf(
        DailyQuestTier(4, 30_00L),
        DailyQuestTier(7, 70_00L),
        DailyQuestTier(9, 100_00L),
        DailyQuestTier(11, 140_00L),
        DailyQuestTier(13, 180_00L),
        DailyQuestTier(15, 220_00L),
        DailyQuestTier(17, 300_00L),
        DailyQuestTier(19, 350_00L),
        DailyQuestTier(22, 450_00L),
        DailyQuestTier(24, 550_00L),
        DailyQuestTier(26, 600_00L),
        DailyQuestTier(30, 650_00L)
    )

    private val dayKeyFormat = ThreadLocal.withInitial { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    private val titleDateFormat = ThreadLocal.withInitial { SimpleDateFormat("MMM d", Locale.US) }

    fun normalizeTiers(raw: List<DailyQuestTier>): List<DailyQuestTier> {
        val cleaned = raw
            .filter { it.targetDrops in 1..1000 && it.bonusCents in 0L..100_000_000L }
            .distinctBy { it.targetDrops }
            .sortedBy { it.targetDrops }
        return cleaned.ifEmpty { DEFAULT_TIERS }
    }

    fun evaluate(tiers: List<DailyQuestTier>, completedDrops: Int): DailyQuestEvaluation {
        val sorted = normalizeTiers(tiers)
        val safeDrops = completedDrops.coerceAtLeast(0)
        val unlocked = sorted.lastOrNull { safeDrops >= it.targetDrops }
        val next = sorted.firstOrNull { safeDrops < it.targetDrops }
        val maxTarget = sorted.last().targetDrops
        return DailyQuestEvaluation(
            completedDrops = safeDrops,
            unlockedTier = unlocked,
            nextTier = next,
            unlockedBonusCents = unlocked?.bonusCents ?: 0L,
            nextTargetDrops = next?.targetDrops ?: maxTarget,
            maxTargetDrops = maxTarget
        )
    }

    fun dayKeyForMillis(millis: Long): String {
        return dayKeyFormat.get()!!.format(Date(millis))
    }

    fun dayMillisFromKey(dayKey: String): Long? {
        if (dayKey.isBlank()) return null
        return runCatching {
            val parsed = dayKeyFormat.get()!!.parse(dayKey) ?: return null
            dayStartMillis(parsed.time)
        }.getOrNull()
    }

    fun dailyDocId(dayKey: String): String {
        return "daily_${dayKey.replace('-', '_')}"
    }

    fun dailyQuestTitle(dayMillis: Long): String {
        return "Foodi Daily Quest • ${titleDateFormat.get()!!.format(Date(dayMillis))}"
    }

    fun dayStartMillis(millis: Long): Long {
        return MetricsCalculator.startOfDayMillis(millis)
    }

    fun dayEndMillis(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        return cal.timeInMillis
    }

    fun clampTimestampToDay(candidateMillis: Long, dayStartMillis: Long): Long {
        val end = dayEndMillis(dayStartMillis)
        return candidateMillis.coerceIn(dayStartMillis, end)
    }
}

enum class DeliveryPlatform(val displayName: String) {
    FOODI("Foodi"),
    FOODPANDA("Foodpanda"),
    PATHAO_FOOD("Pathao Food"),
    SHOHOZ_FOOD("Shohoz Food"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String): DeliveryPlatform {
            return entries.firstOrNull {
                it.displayName.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true)
            } ?: OTHER
        }
    }
}

enum class TrendRange(val label: String, val days: Int?) {
    SEVEN_DAYS("7D", 7),
    FOURTEEN_DAYS("14D", 14),
    THIRTY_DAYS("30D", 30),
    ALL("All", null)
}

enum class TimeFilterPreset(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    SEVEN_DAYS("7D"),
    THIRTY_DAYS("30D"),
    ALL("All"),
    CUSTOM("Custom")
}

@Immutable
data class DateTimeFilter(
    val preset: TimeFilterPreset = TimeFilterPreset.SEVEN_DAYS,
    val customStartMillis: Long = MetricsCalculator.startOfDayMillis(System.currentTimeMillis()),
    val customEndMillis: Long = FoodiDailyQuestSpec.dayEndMillis(System.currentTimeMillis())
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Immutable
data class ShiftSummary(
    val shift: ShiftRecord,
    val orders: List<DeliveryOrder>,
    val totalBasePayCents: Long,
    val totalTipCents: Long,
    val questBonusCents: Long = 0L
) {
    val totalEarnedCents: Long
        get() = totalBasePayCents + totalTipCents

    val appEarningsCents: Long
        get() = totalBasePayCents + totalTipCents + questBonusCents

    val netTakeHomeProfitCents: Long
        get() = appEarningsCents - shift.totalExpensesCents

    fun hourlyRateCents(nowMillis: Long): Long {
        val durationMs = shift.durationMillis(nowMillis)
        if (durationMs < 60_000L) return 0L
        val hours = durationMs / 3_600_000.0
        return (totalEarnedCents / hours).roundToLong()
    }
}

@Immutable
data class DailyTrendPoint(
    val dayStartMillis: Long,
    val dayLabel: String,
    val fullDateLabel: String,
    val basePayCents: Long,
    val tipCents: Long,
    val questBonusCents: Long,
    val durationMillis: Long,
    val orderCount: Int
) {
    val totalCents: Long
        get() = basePayCents + tipCents + questBonusCents

    val hoursWorked: Float
        get() = (durationMillis / 3_600_000.0).toFloat()

    val hourlyAverageCents: Long
        get() = if (durationMillis < 60_000L) 0L
        else (totalCents / (durationMillis / 3_600_000.0)).roundToLong()
}

@Immutable
data class PlatformBreakdown(
    val platform: String,
    val totalCents: Long,
    val orderCount: Int,
    val hoursWorked: Double
)

@Immutable
data class DashboardMetrics(
    val totalEarningsCents: Long,
    val totalBasePayCents: Long,
    val totalTipsCents: Long,
    val totalQuestBonusCents: Long,
    val totalDurationMillis: Long,
    val totalOrders: Int,
    val totalShifts: Int,
    val hourlyAverageCents: Long,
    val averageTipCents: Long,
    val dailyTrends: List<DailyTrendPoint>,
    val platformBreakdown: List<PlatformBreakdown>
) {
    val totalHoursWorked: Double
        get() = totalDurationMillis / 3_600_000.0
}

@Immutable
data class TopDayPerformance(
    val dayStartMillis: Long,
    val fullDateLabel: String,
    val shortDateLabel: String,
    val totalEarningsCents: Long,
    val basePayCents: Long,
    val tipCents: Long,
    val questBonusCents: Long,
    val orderCount: Int,
    val shiftCount: Int,
    val durationMillis: Long,
    val hourlyAverageCents: Long,
    val averageOrderCents: Long
) {
    val hoursWorked: Double
        get() = durationMillis / 3_600_000.0
}

@Immutable
data class TopRestaurantStats(
    val merchantName: String,
    val orderCount: Int,
    val totalEarnedCents: Long,
    val totalBasePayCents: Long,
    val totalTipCents: Long,
    val averageOrderCents: Long,
    val averageTipCents: Long,
    val tippedOrderCount: Int,
    val lastOrderAtMillis: Long,
    val platforms: List<String>
)

@Immutable
data class TopPerformanceSummary(
    val filterSummary: String = "",
    val totalFilteredOrders: Int = 0,
    val totalFilteredEarningsCents: Long = 0L,
    val uniqueRestaurantsCount: Int = 0,
    val activeDaysCount: Int = 0,
    val topDaysByEarnings: List<TopDayPerformance> = emptyList(),
    val topDaysByOrders: List<TopDayPerformance> = emptyList(),
    val topDaysByHourly: List<TopDayPerformance> = emptyList(),
    val topRestaurantsByOrders: List<TopRestaurantStats> = emptyList(),
    val topRestaurantsByEarnings: List<TopRestaurantStats> = emptyList(),
    val topRestaurantsByTips: List<TopRestaurantStats> = emptyList()
)

object Formatters {
    private val wholeFormat = ThreadLocal.withInitial { NumberFormat.getIntegerInstance(Locale.US) }
    private val decimalFormat = ThreadLocal.withInitial { DecimalFormat("#,##0.00") }
    private val timeFormat = ThreadLocal.withInitial { SimpleDateFormat("h:mm a", Locale.US) }
    private val timeZeroPadFormat = ThreadLocal.withInitial { SimpleDateFormat("hh:mm a", Locale.US) }
    private val dateTimeFormat = ThreadLocal.withInitial { SimpleDateFormat("MMM d, h:mm a", Locale.US) }
    private val dateShortFormat = ThreadLocal.withInitial { SimpleDateFormat("MMM d", Locale.US) }
    private val dayMonthShortFormat = ThreadLocal.withInitial { SimpleDateFormat("dd MMM", Locale.US) }
    private val monthYearFormat = ThreadLocal.withInitial { SimpleDateFormat("MMMM yyyy", Locale.US) }
    private val weekdayShortFormat = ThreadLocal.withInitial { SimpleDateFormat("EEE", Locale.US) }
    private val dayNumFormat = ThreadLocal.withInitial { SimpleDateFormat("d", Locale.US) }
    private val dateFullFormat = ThreadLocal.withInitial { SimpleDateFormat("EEE, MMM d, yyyy", Locale.US) }
    private val questBannerDateFormat = ThreadLocal.withInitial { SimpleDateFormat("EEE, MMM d", Locale.US) }

    fun formatCents(subunits: Long): String {
        return if (subunits % 100L == 0L) {
            "৳${wholeFormat.get()!!.format(subunits / 100L)}"
        } else {
            "৳${decimalFormat.get()!!.format(subunits / 100.0)}"
        }
    }

    fun formatTk(subunits: Long): String {
        val absVal = kotlin.math.abs(subunits)
        val formatted = if (absVal % 100L == 0L) {
            "TK ${wholeFormat.get()!!.format(absVal / 100L)}"
        } else {
            "TK ${decimalFormat.get()!!.format(absVal / 100.0)}"
        }
        return if (subunits < 0L) "-$formatted" else formatted
    }

    fun formatTakaInt(subunits: Long): String {
        val roundedTaka = (kotlin.math.abs(subunits) / 100.0).roundToLong()
        val formatted = wholeFormat.get()!!.format(roundedTaka)
        return if (subunits < 0L && roundedTaka > 0L) "-৳$formatted" else "৳$formatted"
    }

    fun formatSignedTakaInt(subunits: Long): String {
        val roundedTaka = (kotlin.math.abs(subunits) / 100.0).roundToLong()
        val formatted = wholeFormat.get()!!.format(roundedTaka)
        return when {
            roundedTaka == 0L -> "৳0"
            subunits > 0L -> "+৳$formatted"
            else -> "-৳$formatted"
        }
    }

    fun formatHourlyCents(subunitsPerHour: Long): String {
        return "${formatCents(subunitsPerHour)}/hr"
    }

    fun formatHourlyTk(subunitsPerHour: Long): String {
        return "${formatTk(subunitsPerHour)}/hr"
    }

    fun formatInputAmount(subunits: Long): String {
        return if (subunits % 100L == 0L) {
            (subunits / 100L).toString()
        } else {
            String.format(Locale.US, "%.2f", subunits / 100.0)
        }
    }

    fun formatInputInt(subunits: Long): String {
        val roundedTaka = (subunits / 100.0).roundToLong()
        return roundedTaka.toString()
    }

    fun formatDurationCompact(millis: Long): String {
        val totalMinutes = (millis / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
    }

    fun formatTimerHms(millis: Long): String {
        val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatHoursDecimal(hours: Double): String {
        return String.format(Locale.US, "%.1f hrs", hours)
    }

    fun formatTime(millis: Long): String {
        return timeFormat.get()!!.format(Date(millis))
    }

    fun formatTimePadded(millis: Long): String {
        return timeZeroPadFormat.get()!!.format(Date(millis))
    }

    fun formatDateTime(millis: Long): String {
        return dateTimeFormat.get()!!.format(Date(millis))
    }

    fun formatDateShort(millis: Long): String {
        return dateShortFormat.get()!!.format(Date(millis))
    }

    fun formatDayMonthShort(millis: Long): String {
        return dayMonthShortFormat.get()!!.format(Date(millis))
    }

    fun formatMonthYear(millis: Long): String {
        return monthYearFormat.get()!!.format(Date(millis))
    }

    fun formatWeekdayShort(millis: Long): String {
        return weekdayShortFormat.get()!!.format(Date(millis))
    }

    fun formatDayOfMonth(millis: Long): String {
        return dayNumFormat.get()!!.format(Date(millis))
    }

    fun formatQuestBannerDate(millis: Long): String {
        return questBannerDateFormat.get()!!.format(Date(millis))
    }

    fun formatDateFull(millis: Long): String {
        return dateFullFormat.get()!!.format(Date(millis))
    }

    fun formatShiftWindow(shift: ShiftRecord): String {
        val start = formatTime(shift.startedAtMillis)
        val end = if (shift.status == ShiftRecord.STATUS_ACTIVE || shift.endedAtMillis == null) {
            "Live"
        } else {
            formatTime(shift.endedAtMillis)
        }
        return "$start – $end"
    }

    fun parseDollarsToCents(input: String): Long? {
        val cleaned = input.trim().replace("৳", "").replace("$", "").replace(",", "")
        if (cleaned.isEmpty()) return 0L
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value < 0.0 || value > 1_000_000.0) return null
        return (value * 100.0).roundToLong()
    }

    fun extractHourMinute(millis: Long): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        return cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
    }

    fun localMillisToUtcPickerDateMillis(localMillis: Long): Long {
        val localCal = Calendar.getInstance()
        localCal.timeInMillis = localMillis
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utcCal.clear()
        utcCal.set(
            localCal.get(Calendar.YEAR),
            localCal.get(Calendar.MONTH),
            localCal.get(Calendar.DAY_OF_MONTH),
            0, 0, 0
        )
        return utcCal.timeInMillis
    }

    fun mergeUtcDateWithLocalTime(utcDateMillis: Long, hour24: Int, minute: Int): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utcCal.timeInMillis = utcDateMillis
        val localCal = Calendar.getInstance()
        localCal.clear()
        localCal.set(
            utcCal.get(Calendar.YEAR),
            utcCal.get(Calendar.MONTH),
            utcCal.get(Calendar.DAY_OF_MONTH),
            hour24,
            minute,
            0
        )
        localCal.set(Calendar.MILLISECOND, 0)
        return localCal.timeInMillis
    }

    fun updateLocalTimePreservingDate(baseMillis: Long, hour24: Int, minute: Int): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = baseMillis
        cal.set(Calendar.HOUR_OF_DAY, hour24)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun updateLocalDatePreservingTime(baseMillis: Long, utcDateMillis: Long): Long {
        val (hour, minute) = extractHourMinute(baseMillis)
        return mergeUtcDateWithLocalTime(utcDateMillis, hour, minute)
    }
}

object MetricsCalculator {
    private val dayLabelFormat = ThreadLocal.withInitial { SimpleDateFormat("d/M", Locale.US) }
    private val fullDateFormat = ThreadLocal.withInitial { SimpleDateFormat("EEE, MMM d", Locale.US) }

    fun startOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance()
        return startOfDayMillis(cal, millis)
    }

    private fun startOfDayMillis(cal: Calendar, millis: Long): Long {
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun resolveFilterBounds(filter: DateTimeFilter, nowMillis: Long): Pair<Long?, Long?> {
        val cal = Calendar.getInstance()
        val todayStart = startOfDayMillis(cal, nowMillis)
        val todayEnd = FoodiDailyQuestSpec.dayEndMillis(todayStart)
        return when (filter.preset) {
            TimeFilterPreset.TODAY -> todayStart to todayEnd
            TimeFilterPreset.YESTERDAY -> {
                cal.timeInMillis = todayStart
                cal.add(Calendar.DAY_OF_YEAR, -1)
                val yStart = cal.timeInMillis
                yStart to FoodiDailyQuestSpec.dayEndMillis(yStart)
            }
            TimeFilterPreset.SEVEN_DAYS -> {
                cal.timeInMillis = todayStart
                cal.add(Calendar.DAY_OF_YEAR, -6)
                cal.timeInMillis to todayEnd
            }
            TimeFilterPreset.THIRTY_DAYS -> {
                cal.timeInMillis = todayStart
                cal.add(Calendar.DAY_OF_YEAR, -29)
                cal.timeInMillis to todayEnd
            }
            TimeFilterPreset.ALL -> null to null
            TimeFilterPreset.CUSTOM -> {
                val s = minOf(filter.customStartMillis, filter.customEndMillis)
                val e = maxOf(filter.customStartMillis, filter.customEndMillis)
                s to e
            }
        }
    }

    fun formatFilterSummary(filter: DateTimeFilter): String {
        return when (filter.preset) {
            TimeFilterPreset.TODAY -> "Today (12:00 AM – 11:59 PM)"
            TimeFilterPreset.YESTERDAY -> "Yesterday (12:00 AM – 11:59 PM)"
            TimeFilterPreset.SEVEN_DAYS -> "Last 7 Days"
            TimeFilterPreset.THIRTY_DAYS -> "Last 30 Days"
            TimeFilterPreset.ALL -> "All Time"
            TimeFilterPreset.CUSTOM -> "${Formatters.formatDateTime(filter.customStartMillis)} → ${Formatters.formatDateTime(filter.customEndMillis)}"
        }
    }

    fun computeMerchantSuggestions(orders: List<DeliveryOrder>): List<String> {
        if (orders.isEmpty()) return emptyList()
        val stats = HashMap<String, Pair<Int, Long>>()
        orders.forEach { order ->
            val name = order.merchantName.trim()
            if (name.isNotEmpty()) {
                val prev = stats[name]
                if (prev == null) {
                    stats[name] = 1 to order.completedAtMillis
                } else {
                    stats[name] = (prev.first + 1) to maxOf(prev.second, order.completedAtMillis)
                }
            }
        }
        return stats.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Pair<Int, Long>>> { it.value.first }
                    .thenByDescending { it.value.second }
            )
            .map { it.key }
    }

    fun shiftsForLocalDate(shifts: List<ShiftRecord>, targetDateMillis: Long): List<ShiftRecord> {
        val dayStart = startOfDayMillis(targetDateMillis)
        val dayEnd = FoodiDailyQuestSpec.dayEndMillis(dayStart)
        return shifts.filter { shift ->
            val shiftEnd = shift.endedAtMillis ?: maxOf(shift.startedAtMillis, System.currentTimeMillis())
            shift.startedAtMillis <= dayEnd && shiftEnd >= dayStart
        }.sortedByDescending { it.startedAtMillis }
    }

    fun findLastEndedShiftSummary(shiftSummaries: List<ShiftSummary>): ShiftSummary? {
        return shiftSummaries
            .filter { it.shift.status == ShiftRecord.STATUS_COMPLETED }
            .maxByOrNull { it.shift.endedAtMillis ?: it.shift.startedAtMillis }
    }

    fun computeDashboardMetrics(
        shifts: List<ShiftRecord>,
        orders: List<DeliveryOrder>,
        quests: List<QuestBonus>,
        range: TrendRange,
        nowMillis: Long
    ): DashboardMetrics {
        val preset = when (range) {
            TrendRange.SEVEN_DAYS -> TimeFilterPreset.SEVEN_DAYS
            TrendRange.FOURTEEN_DAYS -> TimeFilterPreset.CUSTOM
            TrendRange.THIRTY_DAYS -> TimeFilterPreset.THIRTY_DAYS
            TrendRange.ALL -> TimeFilterPreset.ALL
        }
        val filter = if (range == TrendRange.FOURTEEN_DAYS) {
            val cal = Calendar.getInstance()
            val todayStart = startOfDayMillis(cal, nowMillis)
            cal.timeInMillis = todayStart
            cal.add(Calendar.DAY_OF_YEAR, -13)
            DateTimeFilter(TimeFilterPreset.CUSTOM, cal.timeInMillis, FoodiDailyQuestSpec.dayEndMillis(nowMillis))
        } else {
            DateTimeFilter(preset = preset)
        }
        return computeFilteredMetrics(shifts, orders, quests, filter, nowMillis)
    }

    fun computeFilteredMetrics(
        shifts: List<ShiftRecord>,
        orders: List<DeliveryOrder>,
        quests: List<QuestBonus>,
        filter: DateTimeFilter,
        nowMillis: Long
    ): DashboardMetrics {
        val cal = Calendar.getInstance()
        val (startBound, endBound) = resolveFilterBounds(filter, nowMillis)

        val filteredShifts = if (startBound != null && endBound != null) {
            shifts.filter { it.startedAtMillis in startBound..endBound }
        } else {
            shifts
        }

        val filteredOrders = if (startBound != null && endBound != null) {
            orders.filter { it.completedAtMillis in startBound..endBound }
        } else {
            orders
        }

        val filteredClaimedQuests = quests.filter { quest ->
            quest.status == QuestBonus.STATUS_CLAIMED &&
                quest.earnedAtMillis != null &&
                quest.bonusAmountCents > 0L &&
                (startBound == null || endBound == null || quest.earnedAtMillis in startBound..endBound)
        }

        val basePayCents = filteredOrders.sumOf { it.basePayCents }
        val tipCents = filteredOrders.sumOf { it.tipCents }
        val questBonusCents = filteredClaimedQuests.sumOf { it.bonusAmountCents }
        val totalEarningsCents = basePayCents + tipCents + questBonusCents
        val totalDurationMillis = filteredShifts.sumOf { it.durationMillis(nowMillis) }
        val hourlyAverageCents = if (totalDurationMillis >= 60_000L) {
            (totalEarningsCents / (totalDurationMillis / 3_600_000.0)).roundToLong()
        } else {
            0L
        }
        val averageTipCents = if (filteredOrders.isNotEmpty()) {
            tipCents / filteredOrders.size
        } else {
            0L
        }

        val dayLabelFmt = dayLabelFormat.get()!!
        val fullDateFmt = fullDateFormat.get()!!

        val dayBuckets = linkedMapOf<Long, Int>()
        if (startBound != null && endBound != null) {
            val startDay = startOfDayMillis(cal, startBound)
            val endDay = startOfDayMillis(cal, endBound)
            val spanDays = (((endDay - startDay) / 86_400_000L).toInt() + 1).coerceIn(1, 31)
            if (spanDays <= 31) {
                cal.timeInMillis = startDay
                repeat(spanDays) {
                    dayBuckets[cal.timeInMillis] = 1
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
            }
        }
        if (dayBuckets.isEmpty()) {
            val allDays = linkedSetOf<Long>()
            filteredShifts.forEach { allDays.add(startOfDayMillis(cal, it.startedAtMillis)) }
            filteredOrders.forEach { allDays.add(startOfDayMillis(cal, it.completedAtMillis)) }
            filteredClaimedQuests.forEach { q ->
                q.earnedAtMillis?.let { allDays.add(startOfDayMillis(cal, it)) }
            }
            if (allDays.isEmpty()) {
                val todayStart = startOfDayMillis(cal, nowMillis)
                cal.timeInMillis = todayStart
                cal.add(Calendar.DAY_OF_YEAR, -6)
                repeat(7) {
                    dayBuckets[cal.timeInMillis] = 1
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
            } else {
                allDays.sorted().forEach { dayBuckets[it] = 1 }
            }
        }

        val baseByDay = HashMap<Long, Long>(dayBuckets.size)
        val tipByDay = HashMap<Long, Long>(dayBuckets.size)
        val countByDay = HashMap<Long, Int>(dayBuckets.size)
        filteredOrders.forEach { order ->
            val day = startOfDayMillis(cal, order.completedAtMillis)
            baseByDay[day] = (baseByDay[day] ?: 0L) + order.basePayCents
            tipByDay[day] = (tipByDay[day] ?: 0L) + order.tipCents
            countByDay[day] = (countByDay[day] ?: 0) + 1
            dayBuckets.putIfAbsent(day, 1)
        }

        val questByDay = HashMap<Long, Long>(dayBuckets.size)
        filteredClaimedQuests.forEach { quest ->
            val earned = quest.earnedAtMillis ?: return@forEach
            val day = startOfDayMillis(cal, earned)
            questByDay[day] = (questByDay[day] ?: 0L) + quest.bonusAmountCents
            dayBuckets.putIfAbsent(day, 1)
        }

        val durationByDay = HashMap<Long, Long>(dayBuckets.size)
        filteredShifts.forEach { shift ->
            val day = startOfDayMillis(cal, shift.startedAtMillis)
            durationByDay[day] = (durationByDay[day] ?: 0L) + shift.durationMillis(nowMillis)
            dayBuckets.putIfAbsent(day, 1)
        }

        val dailyTrends = dayBuckets.keys.sorted().map { dayMs ->
            val date = Date(dayMs)
            DailyTrendPoint(
                dayStartMillis = dayMs,
                dayLabel = dayLabelFmt.format(date),
                fullDateLabel = fullDateFmt.format(date),
                basePayCents = baseByDay[dayMs] ?: 0L,
                tipCents = tipByDay[dayMs] ?: 0L,
                questBonusCents = questByDay[dayMs] ?: 0L,
                durationMillis = durationByDay[dayMs] ?: 0L,
                orderCount = countByDay[dayMs] ?: 0
            )
        }

        val platformMap = mutableMapOf<String, Triple<Long, Int, Long>>()
        filteredOrders.forEach { order ->
            val prev = platformMap[order.platform] ?: Triple(0L, 0, 0L)
            platformMap[order.platform] = Triple(prev.first + order.totalCents, prev.second + 1, prev.third)
        }
        filteredClaimedQuests.forEach { quest ->
            val prev = platformMap[quest.platform] ?: Triple(0L, 0, 0L)
            platformMap[quest.platform] = Triple(prev.first + quest.bonusAmountCents, prev.second, prev.third)
        }
        filteredShifts.forEach { shift ->
            val prev = platformMap[shift.platform] ?: Triple(0L, 0, 0L)
            platformMap[shift.platform] = Triple(prev.first, prev.second, prev.third + shift.durationMillis(nowMillis))
        }

        val platformBreakdown = platformMap.entries
            .map { (platform, stats) ->
                PlatformBreakdown(
                    platform = platform,
                    totalCents = stats.first,
                    orderCount = stats.second,
                    hoursWorked = stats.third / 3_600_000.0
                )
            }
            .sortedByDescending { it.totalCents }

        return DashboardMetrics(
            totalEarningsCents = totalEarningsCents,
            totalBasePayCents = basePayCents,
            totalTipsCents = tipCents,
            totalQuestBonusCents = questBonusCents,
            totalDurationMillis = totalDurationMillis,
            totalOrders = filteredOrders.size,
            totalShifts = filteredShifts.size,
            hourlyAverageCents = hourlyAverageCents,
            averageTipCents = averageTipCents,
            dailyTrends = dailyTrends,
            platformBreakdown = platformBreakdown
        )
    }

    fun computeTodayEarningsCents(
        orders: List<DeliveryOrder>,
        quests: List<QuestBonus>,
        nowMillis: Long
    ): Long {
        val dayStart = startOfDayMillis(nowMillis)
        val dayEnd = FoodiDailyQuestSpec.dayEndMillis(dayStart)
        val orderEarnings = orders
            .filter { it.completedAtMillis in dayStart..dayEnd }
            .sumOf { it.totalCents }
        val questEarnings = quests
            .filter { quest ->
                quest.status == QuestBonus.STATUS_CLAIMED &&
                    quest.earnedAtMillis != null &&
                    quest.earnedAtMillis in dayStart..dayEnd
            }
            .sumOf { it.bonusAmountCents }
        return orderEarnings + questEarnings
    }

    fun computePendingLentAt(
        lentRecords: List<LentRecord>,
        targetTimeMillis: Long
    ): Long {
        return lentRecords.sumOf { rec ->
            if (rec.lentAtMillis > targetTimeMillis) {
                0L
            } else if (!rec.isReturnedEntry()) {
                (rec.amountCents - rec.returnedAmountCents).coerceAtLeast(0L)
            } else if (rec.returnedAtMillis != null && rec.returnedAtMillis > targetTimeMillis) {
                rec.amountCents.coerceAtLeast(0L)
            } else {
                0L
            }
        }
    }

    fun computeReserveAvailableAt(
        transactions: List<VaultTransaction>,
        lentRecords: List<LentRecord>,
        targetTimeMillis: Long,
        excludingTransactionId: String? = null
    ): ReserveSnapshotAtTime {
        var storedUpTo = 0L
        var disbursedUpTo = 0L
        transactions.forEach { tx ->
            if (excludingTransactionId != null && tx.id == excludingTransactionId) return@forEach
            if (tx.occurredAtMillis <= targetTimeMillis) {
                val amt = tx.amountCents.coerceAtLeast(0L)
                if (tx.isDepositEntry()) {
                    storedUpTo += amt
                } else if (tx.isDisbursementEntry()) {
                    disbursedUpTo += amt
                }
            }
        }
        val reserveBeforeLoans = storedUpTo - disbursedUpTo
        val pendingLentAtTime = computePendingLentAt(lentRecords, targetTimeMillis)
        return ReserveSnapshotAtTime(
            targetTimeMillis = targetTimeMillis,
            storedUpToTimeCents = storedUpTo,
            disbursedUpToTimeCents = disbursedUpTo,
            reserveBeforeLoansCents = reserveBeforeLoans,
            pendingLentAtTimeCents = pendingLentAtTime,
            availableCashCents = reserveBeforeLoans - pendingLentAtTime
        )
    }

    fun isMorningSettlementHours(nowMillis: Long): Boolean {
        val (hour, _) = Formatters.extractHourMinute(nowMillis)
        return hour in 0..9
    }

    fun computeSettlementCandidates(
        orders: List<DeliveryOrder>,
        quests: List<QuestBonus>,
        vaultTransactions: List<VaultTransaction>,
        nowMillis: Long
    ): List<SettlementWindowCandidate> {
        val cal = Calendar.getInstance()
        val todayStart = startOfDayMillis(cal, nowMillis)
        val todayEnd = FoodiDailyQuestSpec.dayEndMillis(todayStart)
        cal.timeInMillis = todayStart
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterdayStart = cal.timeInMillis
        val yesterdayEnd = FoodiDailyQuestSpec.dayEndMillis(yesterdayStart)

        // Work cycle for riders settling at 4-8 AM: Yesterday 6:00 AM -> Today 7:59:59 AM
        cal.timeInMillis = yesterdayStart
        cal.set(Calendar.HOUR_OF_DAY, 6)
        val yesterdayCycleStart = cal.timeInMillis

        cal.timeInMillis = todayStart
        cal.set(Calendar.HOUR_OF_DAY, 7)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        val yesterdayCycleEnd = cal.timeInMillis

        val yesterdayKey = FoodiDailyQuestSpec.dayKeyForMillis(yesterdayStart)
        val todayKey = FoodiDailyQuestSpec.dayKeyForMillis(todayStart)
        val yesterdayLabel = Formatters.formatDateShort(yesterdayStart)
        val todayLabel = Formatters.formatDateShort(todayStart)

        fun buildCandidate(
            id: String,
            label: String,
            rangeDescription: String,
            dayKey: String,
            startMs: Long,
            endMs: Long
        ): SettlementWindowCandidate {
            val matchingOrders = orders.filter { it.completedAtMillis in startMs..endMs }
            val orderCents = matchingOrders.sumOf { it.totalCents }
            val questCents = quests.sumOf { q ->
                if (q.status == QuestBonus.STATUS_CLAIMED &&
                    q.earnedAtMillis != null &&
                    q.bonusAmountCents > 0L &&
                    q.earnedAtMillis in startMs..endMs
                ) {
                    q.bonusAmountCents
                } else {
                    0L
                }
            }
            val settledForDay = vaultTransactions.filter {
                it.isDepositEntry() && it.settledForDayKey == dayKey
            }
            return SettlementWindowCandidate(
                id = id,
                label = label,
                rangeDescription = rangeDescription,
                dayKey = dayKey,
                appEarningsCents = orderCents + questCents,
                orderCount = matchingOrders.size,
                alreadyStoredNetCents = settledForDay.sumOf { it.amountCents.coerceAtLeast(0L) },
                alreadyDeductedExpensesCents = settledForDay.sumOf { it.expenseAmountCents.coerceAtLeast(0L) }
            )
        }

        return listOf(
            buildCandidate(
                id = "yesterday_cycle",
                label = "$yesterdayLabel + Night",
                rangeDescription = "$yesterdayLabel 6 AM – $todayLabel 8 AM",
                dayKey = yesterdayKey,
                startMs = yesterdayCycleStart,
                endMs = yesterdayCycleEnd
            ),
            buildCandidate(
                id = "yesterday_cal",
                label = "Yesterday ($yesterdayLabel)",
                rangeDescription = "$yesterdayLabel 12 AM – 11:59 PM",
                dayKey = yesterdayKey,
                startMs = yesterdayStart,
                endMs = yesterdayEnd
            ),
            buildCandidate(
                id = "today",
                label = "Today ($todayLabel)",
                rangeDescription = "$todayLabel 12 AM – 11:59 PM",
                dayKey = todayKey,
                startMs = todayStart,
                endMs = todayEnd
            )
        )
    }

    fun computeVaultSummary(
        transactions: List<VaultTransaction>,
        filter: DateTimeFilter,
        nowMillis: Long,
        lentRecords: List<LentRecord> = emptyList()
    ): VaultSummary {
        val sortedDesc = transactions.sortedByDescending { it.occurredAtMillis }
        val sortedAsc = transactions.sortedWith(
            compareBy<VaultTransaction> { it.occurredAtMillis }
                .thenBy { it.isDisbursementEntry() }
        )
        val todayStart = startOfDayMillis(nowMillis)
        val todayEnd = FoodiDailyQuestSpec.dayEndMillis(todayStart)
        val (startBound, endBound) = resolveFilterBounds(filter, nowMillis)

        var totalStored = 0L
        var totalGrossCash = 0L
        var totalExpensesDeducted = 0L
        var totalDisbursed = 0L
        var todayStored = 0L
        var todayExpenses = 0L
        var storedInFilter = 0L
        var expensesInFilter = 0L
        var disbursedInFilter = 0L
        var depositCount = 0
        var disbursementCount = 0

        var runningReserve = 0L
        val ledgerMetaByTxId = HashMap<String, VaultLedgerEntryMeta>(sortedAsc.size)
        var lastDisbTx: VaultTransaction? = null
        var lastDisbIndex = -1

        sortedAsc.forEachIndexed { idx, tx ->
            val amt = tx.amountCents.coerceAtLeast(0L)
            val expAmt = if (tx.isDepositEntry()) tx.expenseAmountCents.coerceAtLeast(0L) else 0L
            val grossAmt = if (tx.isDepositEntry()) {
                if (tx.grossAmountCents > 0L) tx.grossAmountCents else (amt + expAmt)
            } else {
                0L
            }
            val inFilter = startBound == null || endBound == null || tx.occurredAtMillis in startBound..endBound

            val before = runningReserve
            val after = if (tx.isDepositEntry()) before + amt else before - amt
            runningReserve = after
            val pendingAtTx = computePendingLentAt(lentRecords, tx.occurredAtMillis)
            if (tx.id.isNotBlank()) {
                ledgerMetaByTxId[tx.id] = VaultLedgerEntryMeta(
                    reserveBeforeCents = before,
                    reserveAfterCents = after,
                    pendingLentAtTimeCents = pendingAtTx,
                    cashAvailableAfterCents = after - pendingAtTx
                )
            }

            if (tx.isDepositEntry()) {
                totalStored += amt
                totalGrossCash += grossAmt
                totalExpensesDeducted += expAmt
                depositCount += 1
                if (tx.occurredAtMillis in todayStart..todayEnd) {
                    todayStored += amt
                    todayExpenses += expAmt
                }
                if (inFilter) {
                    storedInFilter += amt
                    expensesInFilter += expAmt
                }
            } else if (tx.isDisbursementEntry()) {
                totalDisbursed += amt
                disbursementCount += 1
                if (inFilter) {
                    disbursedInFilter += amt
                }
                lastDisbTx = tx
                lastDisbIndex = idx
            }
        }

        val lastDisbId = lastDisbTx?.id
        val lastDisbMeta = if (!lastDisbId.isNullOrBlank()) ledgerMetaByTxId[lastDisbId] else null
        val storedAfterLastDisb = if (lastDisbIndex >= 0) {
            sortedAsc.drop(lastDisbIndex + 1)
                .filter { it.isDepositEntry() }
                .sumOf { it.amountCents.coerceAtLeast(0L) }
        } else {
            0L
        }

        val reserveBeforeLent = totalStored - totalDisbursed
        val pendingLent = lentRecords.sumOf { rec ->
            if (rec.isReturnedEntry()) 0L
            else (rec.amountCents - rec.returnedAmountCents).coerceAtLeast(0L)
        }
        val currentBalance = reserveBeforeLent - pendingLent

        return VaultSummary(
            currentBalanceCents = currentBalance,
            reserveBeforeLentCents = reserveBeforeLent,
            pendingLentCents = pendingLent,
            totalStoredCents = totalStored,
            totalGrossCashSettledCents = totalGrossCash,
            totalExpensesDeductedCents = totalExpensesDeducted,
            totalDisbursedCents = totalDisbursed,
            todayStoredCents = todayStored,
            todayExpensesDeductedCents = todayExpenses,
            storedInFilterCents = storedInFilter,
            expensesInFilterCents = expensesInFilter,
            disbursedInFilterCents = disbursedInFilter,
            depositCount = depositCount,
            disbursementCount = disbursementCount,
            lastDisbursementMillis = lastDisbTx?.occurredAtMillis,
            lastDisbursementAmountCents = lastDisbTx?.amountCents?.coerceAtLeast(0L) ?: 0L,
            reserveBeforeLastDisbursementCents = lastDisbMeta?.reserveBeforeCents ?: 0L,
            reserveRemainingFromBeforeDisbursementCents = lastDisbMeta?.reserveAfterCents ?: 0L,
            storedAfterLastDisbursementCents = storedAfterLastDisb,
            ledgerMetaByTxId = ledgerMetaByTxId,
            transactions = sortedDesc
        )
    }

    fun computeLentSummary(
        records: List<LentRecord>,
        nowMillis: Long
    ): LentSummary {
        val sorted = records.sortedWith(
            compareBy<LentRecord> { it.isReturnedEntry() }
                .thenBy { if (it.isReturnedEntry()) -(it.returnedAtMillis ?: it.lentAtMillis) else it.dueBackAtMillis }
                .thenByDescending { it.lentAtMillis }
        )

        var totalOutstanding = 0L
        var totalLent = 0L
        var totalReturned = 0L
        var activeCount = 0
        var overdueCount = 0
        var returnedCount = 0
        val borrowerStats = HashMap<String, Pair<Int, Long>>()

        sorted.forEach { rec ->
            val amt = rec.amountCents.coerceAtLeast(0L)
            val repaid = rec.returnedAmountCents.coerceIn(0L, amt)
            totalLent += amt
            totalReturned += repaid
            if (rec.isReturnedEntry()) {
                returnedCount += 1
            } else {
                activeCount += 1
                totalOutstanding += (amt - repaid).coerceAtLeast(0L)
                if (rec.isOverdue(nowMillis)) {
                    overdueCount += 1
                }
            }
            val cleanName = rec.borrowerName.trim()
            if (cleanName.isNotEmpty()) {
                val prev = borrowerStats[cleanName]
                borrowerStats[cleanName] = if (prev == null) {
                    1 to rec.lentAtMillis
                } else {
                    (prev.first + 1) to maxOf(prev.second, rec.lentAtMillis)
                }
            }
        }

        val suggestions = borrowerStats.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Pair<Int, Long>>> { it.value.first }
                    .thenByDescending { it.value.second }
            )
            .map { it.key }

        return LentSummary(
            totalOutstandingCents = totalOutstanding,
            totalLentCents = totalLent,
            totalReturnedCents = totalReturned,
            activeLoansCount = activeCount,
            overdueLoansCount = overdueCount,
            returnedLoansCount = returnedCount,
            records = sorted,
            borrowerSuggestions = suggestions
        )
    }

    fun computeIncomeVsStored(
        orders: List<DeliveryOrder>,
        quests: List<QuestBonus>,
        vaultSummary: VaultSummary,
        lentSummary: LentSummary,
        filter: DateTimeFilter,
        nowMillis: Long
    ): IncomeVsStoredComparison {
        val todayIncome = computeTodayEarningsCents(orders, quests, nowMillis)
        val todayStored = vaultSummary.todayStoredCents
        val todayExpenses = vaultSummary.todayExpensesDeductedCents

        val (startBound, endBound) = resolveFilterBounds(filter, nowMillis)
        val filteredOrderCents = orders.sumOf { order ->
            if (startBound == null || endBound == null || order.completedAtMillis in startBound..endBound) {
                order.totalCents
            } else {
                0L
            }
        }
        val filteredQuestCents = quests.sumOf { quest ->
            if (quest.status == QuestBonus.STATUS_CLAIMED &&
                quest.earnedAtMillis != null &&
                quest.bonusAmountCents > 0L &&
                (startBound == null || endBound == null || quest.earnedAtMillis in startBound..endBound)
            ) {
                quest.bonusAmountCents
            } else {
                0L
            }
        }
        val filteredIncome = filteredOrderCents + filteredQuestCents

        val lifetimeOrderCents = orders.sumOf { it.totalCents }
        val lifetimeQuestCents = quests.sumOf { quest ->
            if (quest.status == QuestBonus.STATUS_CLAIMED &&
                quest.earnedAtMillis != null &&
                quest.bonusAmountCents > 0L
            ) {
                quest.bonusAmountCents
            } else {
                0L
            }
        }
        val lifetimeIncome = lifetimeOrderCents + lifetimeQuestCents
        val reserveBeforeLent = vaultSummary.reserveBeforeLentCents
        val currentCash = vaultSummary.currentBalanceCents
        val pendingLent = lentSummary.totalOutstandingCents
        val lifetimeExpenses = vaultSummary.totalExpensesDeductedCents
        val lifetimeStored = vaultSummary.totalStoredCents

        return IncomeVsStoredComparison(
            todayIncomeCents = todayIncome,
            todayStoredCents = todayStored,
            todayExpensesCents = todayExpenses,
            todayDifferenceCents = todayIncome - todayStored - todayExpenses,
            filterLabel = formatFilterSummary(filter),
            filteredIncomeCents = filteredIncome,
            filteredStoredCents = vaultSummary.storedInFilterCents,
            filteredExpensesCents = vaultSummary.expensesInFilterCents,
            filteredDisbursedCents = vaultSummary.disbursedInFilterCents,
            filteredDifferenceCents = filteredIncome - vaultSummary.storedInFilterCents - vaultSummary.expensesInFilterCents,
            lifetimeIncomeCents = lifetimeIncome,
            lifetimeStoredCents = lifetimeStored,
            lifetimeExpensesCents = lifetimeExpenses,
            lifetimeDisbursedCents = vaultSummary.totalDisbursedCents,
            reserveBeforeLentCents = reserveBeforeLent,
            currentCashHeldCents = currentCash,
            pendingLentCents = pendingLent,
            lifetimeIncomeVsStoredDiffCents = lifetimeIncome - lifetimeStored,
            lifetimeIncomeVsAccountedDiffCents = lifetimeIncome - (lifetimeStored + lifetimeExpenses),
            lifetimeIncomeVsCashDiffCents = lifetimeIncome - currentCash,
            effectiveCashWithLentCents = currentCash + pendingLent
        )
    }

    private data class DayMutableAccumulator(
        var basePayCents: Long = 0L,
        var tipCents: Long = 0L,
        var questBonusCents: Long = 0L,
        var orderCount: Int = 0,
        var shiftCount: Int = 0,
        var durationMillis: Long = 0L
    )

    private data class RestaurantMutableAccumulator(
        val nameVariants: MutableMap<String, Pair<Int, Long>> = mutableMapOf(),
        var orderCount: Int = 0,
        var totalBasePayCents: Long = 0L,
        var totalTipCents: Long = 0L,
        var tippedOrderCount: Int = 0,
        var lastOrderAtMillis: Long = 0L,
        val platformCounts: MutableMap<String, Int> = mutableMapOf()
    )

    fun computeTopPerformance(
        shifts: List<ShiftRecord>,
        orders: List<DeliveryOrder>,
        quests: List<QuestBonus>,
        filter: DateTimeFilter,
        nowMillis: Long
    ): TopPerformanceSummary {
        val cal = Calendar.getInstance()
        val (startBound, endBound) = resolveFilterBounds(filter, nowMillis)

        val filteredShifts = if (startBound != null && endBound != null) {
            shifts.filter { it.startedAtMillis in startBound..endBound }
        } else {
            shifts
        }

        val filteredOrders = if (startBound != null && endBound != null) {
            orders.filter { it.completedAtMillis in startBound..endBound }
        } else {
            orders
        }

        val filteredClaimedQuests = quests.filter { quest ->
            quest.status == QuestBonus.STATUS_CLAIMED &&
                quest.earnedAtMillis != null &&
                quest.bonusAmountCents > 0L &&
                (startBound == null || endBound == null || quest.earnedAtMillis in startBound..endBound)
        }

        val dayAccumulators = linkedMapOf<Long, DayMutableAccumulator>()
        filteredOrders.forEach { order ->
            val day = startOfDayMillis(cal, order.completedAtMillis)
            val acc = dayAccumulators.getOrPut(day) { DayMutableAccumulator() }
            acc.basePayCents += order.basePayCents
            acc.tipCents += order.tipCents
            acc.orderCount += 1
        }
        filteredShifts.forEach { shift ->
            val day = startOfDayMillis(cal, shift.startedAtMillis)
            val acc = dayAccumulators.getOrPut(day) { DayMutableAccumulator() }
            acc.shiftCount += 1
            acc.durationMillis += shift.durationMillis(nowMillis)
        }
        filteredClaimedQuests.forEach { quest ->
            val earnedAt = quest.earnedAtMillis ?: return@forEach
            val day = startOfDayMillis(cal, earnedAt)
            val acc = dayAccumulators.getOrPut(day) { DayMutableAccumulator() }
            acc.questBonusCents += quest.bonusAmountCents
        }

        val fullFmt = fullDateFormat.get()!!
        val shortFmt = dayLabelFormat.get()!!
        val dayPerformances = dayAccumulators.entries.map { (dayStart, acc) ->
            val totalEarned = acc.basePayCents + acc.tipCents + acc.questBonusCents
            val orderRevenue = acc.basePayCents + acc.tipCents
            val hourlyAvg = if (acc.durationMillis >= 60_000L) {
                (totalEarned / (acc.durationMillis / 3_600_000.0)).roundToLong()
            } else {
                0L
            }
            val avgOrder = if (acc.orderCount > 0) {
                orderRevenue / acc.orderCount
            } else {
                0L
            }
            val date = Date(dayStart)
            TopDayPerformance(
                dayStartMillis = dayStart,
                fullDateLabel = fullFmt.format(date),
                shortDateLabel = shortFmt.format(date),
                totalEarningsCents = totalEarned,
                basePayCents = acc.basePayCents,
                tipCents = acc.tipCents,
                questBonusCents = acc.questBonusCents,
                orderCount = acc.orderCount,
                shiftCount = acc.shiftCount,
                durationMillis = acc.durationMillis,
                hourlyAverageCents = hourlyAvg,
                averageOrderCents = avgOrder
            )
        }

        val topDaysByEarnings = dayPerformances.sortedWith(
            compareByDescending<TopDayPerformance> { it.totalEarningsCents }
                .thenByDescending { it.orderCount }
                .thenByDescending { it.dayStartMillis }
        )
        val topDaysByOrders = dayPerformances.sortedWith(
            compareByDescending<TopDayPerformance> { it.orderCount }
                .thenByDescending { it.totalEarningsCents }
                .thenByDescending { it.dayStartMillis }
        )
        val topDaysByHourly = dayPerformances.sortedWith(
            compareByDescending<TopDayPerformance> { it.hourlyAverageCents }
                .thenByDescending { it.totalEarningsCents }
                .thenByDescending { it.dayStartMillis }
        )

        val restaurantAccumulators = linkedMapOf<String, RestaurantMutableAccumulator>()
        filteredOrders.forEach { order ->
            val trimmedName = order.merchantName.trim()
            if (trimmedName.isEmpty()) return@forEach
            val key = trimmedName.lowercase(Locale.US)
            val acc = restaurantAccumulators.getOrPut(key) { RestaurantMutableAccumulator() }
            val prevVariant = acc.nameVariants[trimmedName]
            acc.nameVariants[trimmedName] = if (prevVariant == null) {
                1 to order.completedAtMillis
            } else {
                (prevVariant.first + 1) to maxOf(prevVariant.second, order.completedAtMillis)
            }
            acc.orderCount += 1
            acc.totalBasePayCents += order.basePayCents
            acc.totalTipCents += order.tipCents
            if (order.tipCents > 0L) {
                acc.tippedOrderCount += 1
            }
            if (order.completedAtMillis > acc.lastOrderAtMillis) {
                acc.lastOrderAtMillis = order.completedAtMillis
            }
            val plat = order.platform.trim().ifEmpty { DeliveryPlatform.FOODI.displayName }
            acc.platformCounts[plat] = (acc.platformCounts[plat] ?: 0) + 1
        }

        val restaurantStats = restaurantAccumulators.values.map { acc ->
            val canonicalName = acc.nameVariants.entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, Pair<Int, Long>>> { it.value.first }
                        .thenByDescending { it.value.second }
                )
                .first()
                .key
            val totalEarned = acc.totalBasePayCents + acc.totalTipCents
            val avgOrder = if (acc.orderCount > 0) totalEarned / acc.orderCount else 0L
            val avgTip = if (acc.orderCount > 0) acc.totalTipCents / acc.orderCount else 0L
            val orderedPlatforms = acc.platformCounts.entries
                .sortedByDescending { it.value }
                .map { it.key }
            TopRestaurantStats(
                merchantName = canonicalName,
                orderCount = acc.orderCount,
                totalEarnedCents = totalEarned,
                totalBasePayCents = acc.totalBasePayCents,
                totalTipCents = acc.totalTipCents,
                averageOrderCents = avgOrder,
                averageTipCents = avgTip,
                tippedOrderCount = acc.tippedOrderCount,
                lastOrderAtMillis = acc.lastOrderAtMillis,
                platforms = orderedPlatforms
            )
        }

        val topRestaurantsByOrders = restaurantStats.sortedWith(
            compareByDescending<TopRestaurantStats> { it.orderCount }
                .thenByDescending { it.totalEarnedCents }
                .thenByDescending { it.lastOrderAtMillis }
        )
        val topRestaurantsByEarnings = restaurantStats.sortedWith(
            compareByDescending<TopRestaurantStats> { it.totalEarnedCents }
                .thenByDescending { it.orderCount }
                .thenByDescending { it.lastOrderAtMillis }
        )
        val topRestaurantsByTips = restaurantStats.sortedWith(
            compareByDescending<TopRestaurantStats> { it.totalTipCents }
                .thenByDescending { it.orderCount }
                .thenByDescending { it.totalEarnedCents }
        )

        val totalFilteredEarnings = filteredOrders.sumOf { it.totalCents } +
            filteredClaimedQuests.sumOf { it.bonusAmountCents }

        return TopPerformanceSummary(
            filterSummary = formatFilterSummary(filter),
            totalFilteredOrders = filteredOrders.size,
            totalFilteredEarningsCents = totalFilteredEarnings,
            uniqueRestaurantsCount = restaurantStats.size,
            activeDaysCount = dayPerformances.size,
            topDaysByEarnings = topDaysByEarnings,
            topDaysByOrders = topDaysByOrders,
            topDaysByHourly = topDaysByHourly,
            topRestaurantsByOrders = topRestaurantsByOrders,
            topRestaurantsByEarnings = topRestaurantsByEarnings,
            topRestaurantsByTips = topRestaurantsByTips
        )
    }

    fun computeQuestBonusForShift(
        shift: ShiftRecord,
        quests: List<QuestBonus>,
        nowMillis: Long
    ): Long {
        val shiftStart = shift.startedAtMillis
        val shiftEnd = shift.endedAtMillis ?: nowMillis
        return quests.sumOf { q ->
            val earned = q.earnedAtMillis
            if (q.status == QuestBonus.STATUS_CLAIMED &&
                earned != null &&
                q.bonusAmountCents > 0L &&
                earned in shiftStart..shiftEnd
            ) {
                q.bonusAmountCents
            } else {
                0L
            }
        }
    }

    fun computeTotalSpentTodayCents(
        shifts: List<ShiftRecord>,
        activeShiftId: String?,
        activeShiftExpenses: List<ShiftExpense>,
        nowMillis: Long
    ): Long {
        val dayStart = startOfDayMillis(nowMillis)
        val dayEnd = FoodiDailyQuestSpec.dayEndMillis(dayStart)
        val otherShiftsToday = shifts
            .filter { it.id != activeShiftId && (it.startedAtMillis in dayStart..dayEnd || (it.endedAtMillis ?: 0L) in dayStart..dayEnd) }
            .sumOf { it.totalExpensesCents.coerceAtLeast(0L) }
        val activeToday = if (activeShiftId != null) {
            val activeShift = shifts.firstOrNull { it.id == activeShiftId }
            val activeFromList = activeShiftExpenses.sumOf { it.amountCents.coerceAtLeast(0L) }
            maxOf(activeFromList, activeShift?.totalExpensesCents?.coerceAtLeast(0L) ?: 0L)
        } else {
            0L
        }
        return otherShiftsToday + activeToday
    }

    fun computeShiftReconciliation(
        summary: ShiftSummary,
        expenses: List<ShiftExpense>,
        cashLogs: List<ShiftCashLog>,
        totalSpentTodayCents: Long,
        actualCashInHandCents: Long?
    ): ShiftReconciliationSummary {
        val shift = summary.shift
        val expensesTotal = if (expenses.isNotEmpty()) {
            expenses.sumOf { it.amountCents.coerceAtLeast(0L) }
        } else {
            shift.totalExpensesCents.coerceAtLeast(0L)
        }
        val codCollected = if (cashLogs.isNotEmpty()) {
            cashLogs.filter { it.isCodCollected() }.sumOf { it.amountCents.coerceAtLeast(0L) }
        } else {
            shift.codCollectedCents.coerceAtLeast(0L)
        }
        val instantCash = if (cashLogs.isNotEmpty()) {
            cashLogs.filter { it.isInstantCash() }.sumOf { it.amountCents.coerceAtLeast(0L) }
        } else {
            shift.instantCashCents.coerceAtLeast(0L)
        }
        val codDeposited = if (cashLogs.isNotEmpty()) {
            cashLogs.filter { it.isCodDeposit() }.sumOf { it.amountCents.coerceAtLeast(0L) }
        } else {
            shift.codDepositedCents.coerceAtLeast(0L)
        }
        return ShiftReconciliationSummary(
            openingCashCents = shift.openingCashCents.coerceAtLeast(0L),
            codCollectedCents = codCollected,
            instantCashCents = instantCash,
            codDepositedCents = codDeposited,
            totalExpensesCents = expensesTotal,
            totalSpentTodayCents = maxOf(totalSpentTodayCents, expensesTotal),
            deliveryFareCents = summary.totalBasePayCents,
            tipsCents = summary.totalTipCents,
            questBonusCents = summary.questBonusCents,
            actualCashInHandCents = actualCashInHandCents ?: shift.actualCashInHandCents
        )
    }
}
