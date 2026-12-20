package com.example.viewmodel

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ShiftPulseRepository
import com.example.model.DailyQuestTier
import com.example.model.DashboardMetrics
import com.example.model.DateTimeFilter
import com.example.model.DeliveryOrder
import com.example.model.FoodiDailyQuestSpec
import com.example.model.Formatters
import com.example.model.IncomeVsStoredComparison
import com.example.model.LentRecord
import com.example.model.LentSummary
import com.example.model.MetricsCalculator
import com.example.model.QuestBonus
import com.example.model.SettlementWindowCandidate
import com.example.model.ShiftCashLog
import com.example.model.ShiftExpense
import com.example.model.ShiftReconciliationSummary
import com.example.model.ShiftRecord
import com.example.model.ShiftSummary
import com.example.model.TimeFilterPreset
import com.example.model.TopPerformanceSummary
import com.example.model.TrendRange
import com.example.model.UiState
import com.example.model.VaultSummary
import com.example.model.VaultTransaction
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class ShiftPulseDashboardData(
    val shifts: List<ShiftRecord>,
    val orders: List<DeliveryOrder>,
    val quests: List<QuestBonus>,
    val dailyQuestTiers: List<DailyQuestTier>,
    val dailyQuestsByDayKey: Map<String, QuestBonus>,
    val activeShift: ShiftRecord?,
    val shiftSummaries: List<ShiftSummary>,
    val filteredShiftSummaries: List<ShiftSummary>,
    val filteredOrders: List<DeliveryOrder>,
    val filteredClaimedQuests: List<QuestBonus>,
    val merchantSuggestions: List<String>,
    val dateTimeFilter: DateTimeFilter,
    val metrics: DashboardMetrics,
    val filteredMetrics: DashboardMetrics,
    val topPerformance: TopPerformanceSummary,
    val vaultSummary: VaultSummary,
    val lentSummary: LentSummary,
    val incomeVsStored: IncomeVsStoredComparison,
    val settlementCandidates: List<SettlementWindowCandidate>,
    val isMorningSettlementWindow: Boolean,
    val todayEarnedCents: Long,
    val lastEndedShiftSummary: ShiftSummary?,
    val activeShiftExpenses: List<ShiftExpense> = emptyList(),
    val activeShiftCashLogs: List<ShiftCashLog> = emptyList(),
    val activeShiftReconciliation: ShiftReconciliationSummary? = null,
    val totalSpentTodayCents: Long = 0L,
    val actualCashDraftCents: Long? = null
)

private data class CoreWorkData(
    val shifts: List<ShiftRecord>,
    val orders: List<DeliveryOrder>,
    val quests: List<QuestBonus>,
    val dailyQuestTiers: List<DailyQuestTier>,
    val dailyQuestsByDayKey: Map<String, QuestBonus>,
    val activeShift: ShiftRecord?,
    val lastEndedShiftSummary: ShiftSummary?,
    val shiftSummaries: List<ShiftSummary>,
    val merchantSuggestions: List<String>,
    val sevenDayMetrics: DashboardMetrics,
    val todayEarnedCents: Long
)

class ShiftPulseViewModel(
    private val repository: ShiftPulseRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _dateTimeFilter = MutableStateFlow(DateTimeFilter(preset = TimeFilterPreset.SEVEN_DAYS))
    val dateTimeFilter: StateFlow<DateTimeFilter> = _dateTimeFilter.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _actualCashDraftByShiftId = MutableStateFlow<Map<String, Long?>>(emptyMap())

    private data class CashAndFilterBundle(
        val vaultTransactions: List<VaultTransaction>,
        val lentRecords: List<LentRecord>,
        val filter: DateTimeFilter
    )

    private val cashAndFilterFlow = combine(
        repository.observeVaultTransactions(currentUserId),
        repository.observeLentRecords(currentUserId),
        _dateTimeFilter
    ) { vault, lent, filter ->
        CashAndFilterBundle(vault, lent, filter)
    }

    private val coreWorkFlow = combine(
        repository.observeShifts(currentUserId),
        repository.observeOrders(currentUserId),
        repository.observeQuests(currentUserId),
        repository.observeDailyQuestTiers(currentUserId)
    ) { shifts, orders, quests, dailyQuestTiers ->
        val now = System.currentTimeMillis()
        val ordersByShift = orders.groupBy { it.shiftId }
        val shiftSummaries = shifts.map { shift ->
            val shiftOrders = ordersByShift[shift.id].orEmpty()
            val shiftQuestBonus = MetricsCalculator.computeQuestBonusForShift(shift, quests, now)
            ShiftSummary(
                shift = shift,
                orders = shiftOrders,
                totalBasePayCents = shiftOrders.sumOf { it.basePayCents },
                totalTipCents = shiftOrders.sumOf { it.tipCents },
                questBonusCents = shiftQuestBonus
            )
        }
        val activeShift = shifts.firstOrNull { it.status == ShiftRecord.STATUS_ACTIVE }
        val lastEndedShiftSummary = MetricsCalculator.findLastEndedShiftSummary(shiftSummaries)
        val sevenDayMetrics = MetricsCalculator.computeDashboardMetrics(
            shifts = shifts,
            orders = orders,
            quests = quests,
            range = TrendRange.SEVEN_DAYS,
            nowMillis = now
        )
        val merchantSuggestions = MetricsCalculator.computeMerchantSuggestions(orders)
        val dailyQuestsByDayKey = quests
            .filter { it.isDailyLadder && it.dayKey.isNotBlank() }
            .associateBy { it.dayKey }
        val todayEarnedCents = MetricsCalculator.computeTodayEarningsCents(
            orders = orders,
            quests = quests,
            nowMillis = now
        )
        CoreWorkData(
            shifts = shifts,
            orders = orders,
            quests = quests,
            dailyQuestTiers = dailyQuestTiers,
            dailyQuestsByDayKey = dailyQuestsByDayKey,
            activeShift = activeShift,
            lastEndedShiftSummary = lastEndedShiftSummary,
            shiftSummaries = shiftSummaries,
            merchantSuggestions = merchantSuggestions,
            sevenDayMetrics = sevenDayMetrics,
            todayEarnedCents = todayEarnedCents
        )
    }.flowOn(Dispatchers.Default)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeShiftSubcollectionsFlow = coreWorkFlow
        .map { it.activeShift?.id }
        .distinctUntilChanged()
        .flatMapLatest { activeId ->
            if (activeId.isNullOrBlank()) {
                flowOf(emptyList<ShiftExpense>() to emptyList<ShiftCashLog>())
            } else {
                combine(
                    repository.observeShiftExpenses(currentUserId, activeId),
                    repository.observeShiftCashLogs(currentUserId, activeId)
                ) { expenses, logs -> expenses to logs }
            }
        }

    val uiState: StateFlow<UiState<ShiftPulseDashboardData>> = combine(
        coreWorkFlow,
        cashAndFilterFlow,
        activeShiftSubcollectionsFlow,
        _actualCashDraftByShiftId
    ) { core, bundle, activeSub, draftMap ->
        val vaultTransactions = bundle.vaultTransactions
        val lentRecords = bundle.lentRecords
        val filter = bundle.filter
        val (activeExpenses, activeCashLogs) = activeSub
        val now = System.currentTimeMillis()
        val filteredMetrics = MetricsCalculator.computeFilteredMetrics(
            shifts = core.shifts,
            orders = core.orders,
            quests = core.quests,
            filter = filter,
            nowMillis = now
        )

        val (startBound, endBound) = MetricsCalculator.resolveFilterBounds(filter, now)
        val filteredOrders = if (startBound != null && endBound != null) {
            core.orders.filter { it.completedAtMillis in startBound..endBound }
        } else {
            core.orders
        }

        val filteredShiftSummaries = if (startBound != null && endBound != null) {
            core.shiftSummaries.mapNotNull { summary ->
                val shift = summary.shift
                val shiftEnd = shift.endedAtMillis ?: maxOf(shift.startedAtMillis, now)
                val shiftOverlaps = shift.startedAtMillis <= endBound && shiftEnd >= startBound
                val ordersInWindow = summary.orders.filter { it.completedAtMillis in startBound..endBound }
                if (shiftOverlaps || ordersInWindow.isNotEmpty()) {
                    ShiftSummary(
                        shift = shift,
                        orders = ordersInWindow,
                        totalBasePayCents = ordersInWindow.sumOf { it.basePayCents },
                        totalTipCents = ordersInWindow.sumOf { it.tipCents },
                        questBonusCents = summary.questBonusCents
                    )
                } else {
                    null
                }
            }
        } else {
            core.shiftSummaries
        }

        val filteredClaimedQuests = core.quests.filter { quest ->
            quest.status == QuestBonus.STATUS_CLAIMED &&
                quest.bonusAmountCents > 0L &&
                (startBound == null || endBound == null ||
                    (quest.earnedAtMillis != null && quest.earnedAtMillis in startBound..endBound))
        }

        val vaultSummary = MetricsCalculator.computeVaultSummary(
            transactions = vaultTransactions,
            filter = filter,
            nowMillis = now,
            lentRecords = lentRecords
        )

        val lentSummary = MetricsCalculator.computeLentSummary(
            records = lentRecords,
            nowMillis = now
        )

        val incomeVsStored = MetricsCalculator.computeIncomeVsStored(
            orders = core.orders,
            quests = core.quests,
            vaultSummary = vaultSummary,
            lentSummary = lentSummary,
            filter = filter,
            nowMillis = now
        )

        val settlementCandidates = MetricsCalculator.computeSettlementCandidates(
            orders = core.orders,
            quests = core.quests,
            vaultTransactions = vaultTransactions,
            nowMillis = now
        )

        val topPerformance = MetricsCalculator.computeTopPerformance(
            shifts = core.shifts,
            orders = core.orders,
            quests = core.quests,
            filter = filter,
            nowMillis = now
        )

        val activeSummary = core.activeShift?.let { active ->
            core.shiftSummaries.firstOrNull { it.shift.id == active.id }
        }
        val totalSpentToday = MetricsCalculator.computeTotalSpentTodayCents(
            shifts = core.shifts,
            activeShiftId = core.activeShift?.id,
            activeShiftExpenses = activeExpenses,
            nowMillis = now
        )
        val draftCash = core.activeShift?.id?.let { draftMap[it] }
        val activeReconciliation = activeSummary?.let {
            MetricsCalculator.computeShiftReconciliation(
                summary = it,
                expenses = activeExpenses,
                cashLogs = activeCashLogs,
                totalSpentTodayCents = totalSpentToday,
                actualCashInHandCents = draftCash
            )
        }

        UiState.Success(
            ShiftPulseDashboardData(
                shifts = core.shifts,
                orders = core.orders,
                quests = core.quests,
                dailyQuestTiers = core.dailyQuestTiers,
                dailyQuestsByDayKey = core.dailyQuestsByDayKey,
                activeShift = core.activeShift,
                shiftSummaries = core.shiftSummaries,
                filteredShiftSummaries = filteredShiftSummaries,
                filteredOrders = filteredOrders,
                filteredClaimedQuests = filteredClaimedQuests,
                merchantSuggestions = core.merchantSuggestions,
                dateTimeFilter = filter,
                metrics = core.sevenDayMetrics,
                filteredMetrics = filteredMetrics,
                topPerformance = topPerformance,
                vaultSummary = vaultSummary,
                lentSummary = lentSummary,
                incomeVsStored = incomeVsStored,
                settlementCandidates = settlementCandidates,
                isMorningSettlementWindow = MetricsCalculator.isMorningSettlementHours(now),
                todayEarnedCents = core.todayEarnedCents,
                lastEndedShiftSummary = core.lastEndedShiftSummary,
                activeShiftExpenses = activeExpenses,
                activeShiftCashLogs = activeCashLogs,
                activeShiftReconciliation = activeReconciliation,
                totalSpentTodayCents = totalSpentToday,
                actualCashDraftCents = draftCash ?: core.activeShift?.actualCashInHandCents
            )
        ) as UiState<ShiftPulseDashboardData>
    }
        .flowOn(Dispatchers.Default)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing cloud data", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync with cloud storage"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun setFilterPreset(preset: TimeFilterPreset) {
        val current = _dateTimeFilter.value
        _dateTimeFilter.value = current.copy(preset = preset)
    }

    fun setCustomFilterRange(startMillis: Long, endMillis: Long) {
        val safeStart = minOf(startMillis, endMillis)
        val safeEnd = maxOf(startMillis, endMillis)
        _dateTimeFilter.value = DateTimeFilter(
            preset = TimeFilterPreset.CUSTOM,
            customStartMillis = safeStart,
            customEndMillis = safeEnd
        )
    }

    fun resetFilter() {
        _dateTimeFilter.value = DateTimeFilter(preset = TimeFilterPreset.ALL)
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun startShift(
        platform: String,
        startedAtMillis: Long,
        notes: String,
        openingCashCents: Long = 0L
    ) {
        val msg = if (openingCashCents > 0L) {
            "Shift started • Opening ${Formatters.formatTakaInt(openingCashCents)}"
        } else {
            "Shift started & synced"
        }
        runMutation(successMsg = msg) {
            repository.startShift(platform, startedAtMillis, notes, openingCashCents).map { }
        }
    }

    fun logPastShift(
        platform: String,
        startedAtMillis: Long,
        endedAtMillis: Long,
        notes: String,
        openingCashCents: Long = 0L
    ) {
        runMutation(successMsg = "Missed shift saved to cloud") {
            repository.logCompletedShift(platform, startedAtMillis, endedAtMillis, notes, openingCashCents).map { }
        }
    }

    fun updateShift(
        shiftId: String,
        platform: String,
        startedAtMillis: Long,
        endedAtMillis: Long?,
        status: String,
        notes: String,
        openingCashCents: Long? = null
    ) {
        runMutation(successMsg = "Shift updated") {
            repository.updateShift(shiftId, platform, startedAtMillis, endedAtMillis, status, notes, openingCashCents)
        }
    }

    fun endShift(
        shift: ShiftRecord,
        endedAtMillis: Long,
        notes: String,
        totalExpensesCents: Long = shift.totalExpensesCents,
        codDepositedCents: Long = shift.codDepositedCents,
        netTakeHomeProfitCents: Long = 0L,
        actualCashInHandCents: Long? = null,
        cashVarianceCents: Long? = null,
        cashVarianceStatus: String = ""
    ) {
        runMutation(successMsg = "Shift completed & receipt synced") {
            repository.endShift(
                shiftId = shift.id,
                startedAtMillis = shift.startedAtMillis,
                endedAtMillis = endedAtMillis,
                notes = notes,
                totalExpensesCents = totalExpensesCents,
                codDepositedCents = codDepositedCents,
                netTakeHomeProfitCents = netTakeHomeProfitCents,
                actualCashInHandCents = actualCashInHandCents,
                cashVarianceCents = cashVarianceCents,
                cashVarianceStatus = cashVarianceStatus
            )
        }
    }

    fun updateActualCashDraft(shiftId: String, amountCents: Long?) {
        _actualCashDraftByShiftId.value = _actualCashDraftByShiftId.value.toMutableMap().apply {
            put(shiftId, amountCents)
        }
    }

    fun savePocketCheck(
        shiftId: String,
        actualCashInHandCents: Long,
        expectedCashInHandCents: Long,
        netTakeHomeProfitCents: Long
    ) {
        updateActualCashDraft(shiftId, actualCashInHandCents)
        val variance = actualCashInHandCents - expectedCashInHandCents
        val label = when {
            variance == 0L -> "Pocket balanced (৳0)"
            variance > 0L -> "Surplus saved (${Formatters.formatSignedTakaInt(variance)})"
            else -> "Shortfall logged (${Formatters.formatSignedTakaInt(variance)})"
        }
        runMutation(successMsg = label) {
            repository.saveShiftPocketCheck(
                shiftId = shiftId,
                actualCashInHandCents = actualCashInHandCents,
                expectedCashInHandCents = expectedCashInHandCents,
                netTakeHomeProfitCents = netTakeHomeProfitCents
            )
        }
    }

    fun addShiftExpense(
        shiftId: String,
        category: String,
        amountCents: Long,
        note: String
    ) {
        runMutation(successMsg = "−${Formatters.formatTakaInt(amountCents)} $category logged") {
            repository.addShiftExpense(
                shiftId = shiftId,
                category = category,
                amountCents = amountCents,
                note = note
            )
        }
    }

    fun deleteShiftExpense(shiftId: String, expense: ShiftExpense) {
        runMutation(successMsg = "Removed ${expense.category} (${Formatters.formatTakaInt(expense.amountCents)})") {
            repository.deleteShiftExpense(shiftId, expense)
        }
    }

    fun addShiftCashLog(
        shiftId: String,
        type: String,
        channel: String,
        amountCents: Long,
        note: String
    ) {
        val msg = when (type) {
            ShiftCashLog.TYPE_COD_DEPOSIT -> "Deposited ${Formatters.formatTakaInt(amountCents)} via $channel"
            ShiftCashLog.TYPE_COD_COLLECTED -> "COD collected ${Formatters.formatTakaInt(amountCents)}"
            else -> "Instant cash +${Formatters.formatTakaInt(amountCents)}"
        }
        runMutation(successMsg = msg) {
            repository.addShiftCashLog(
                shiftId = shiftId,
                type = type,
                channel = channel,
                amountCents = amountCents,
                note = note
            )
        }
    }

    fun deleteShiftCashLog(shiftId: String, log: ShiftCashLog) {
        runMutation(successMsg = "Cash entry removed (${Formatters.formatTakaInt(log.amountCents)})") {
            repository.deleteShiftCashLog(shiftId, log)
        }
    }

    fun recallShiftLive(shift: ShiftRecord, activeShiftToEnd: ShiftRecord? = null) {
        val msg = if (activeShiftToEnd != null && activeShiftToEnd.id != shift.id) {
            "Switched live shift to ${shift.platform} (${Formatters.formatTime(shift.startedAtMillis)})"
        } else {
            "Recalled ${shift.platform} shift live"
        }
        runMutation(successMsg = msg) {
            repository.recallShiftLive(
                shiftId = shift.id,
                activeShiftToEndFirst = activeShiftToEnd
            )
        }
    }

    fun deleteShift(summary: ShiftSummary) {
        runMutation(successMsg = "Shift deleted") {
            repository.deleteShiftWithOrders(
                shiftId = summary.shift.id,
                orderIds = summary.orders.map { it.id }
            )
        }
    }

    fun addOrder(
        shiftId: String,
        platform: String,
        merchantName: String,
        basePayCents: Long,
        tipCents: Long,
        completedAtMillis: Long,
        countTowardDailyQuest: Boolean,
        dailyQuestTiers: List<DailyQuestTier>,
        customQuestToIncrement: QuestBonus?
    ) {
        runMutation(
            successMsg = if (countTowardDailyQuest) {
                "Order logged & counted toward daily quest"
            } else {
                "Order & tip logged"
            }
        ) {
            repository.addOrder(
                shiftId = shiftId,
                platform = platform,
                merchantName = merchantName,
                basePayCents = basePayCents,
                tipCents = tipCents,
                completedAtMillis = completedAtMillis,
                countTowardDailyQuest = countTowardDailyQuest,
                dailyQuestTiers = dailyQuestTiers,
                customQuestToIncrement = customQuestToIncrement
            )
        }
    }

    fun updateOrder(
        orderId: String,
        shiftId: String,
        platform: String,
        merchantName: String,
        basePayCents: Long,
        tipCents: Long,
        completedAtMillis: Long
    ) {
        runMutation(successMsg = "Order updated") {
            repository.updateOrder(
                orderId = orderId,
                shiftId = shiftId,
                platform = platform,
                merchantName = merchantName,
                basePayCents = basePayCents,
                tipCents = tipCents,
                completedAtMillis = completedAtMillis
            )
        }
    }

    fun deleteOrder(orderId: String) {
        runMutation(successMsg = "Order removed") {
            repository.deleteOrder(orderId)
        }
    }

    fun saveDailyQuestTiers(tiers: List<DailyQuestTier>) {
        runMutation(successMsg = "Foodi daily quest goals saved") {
            repository.saveDailyQuestTiers(tiers)
        }
    }

    fun resetDailyQuestTiers() {
        runMutation(successMsg = "Reset to Foodi 12 default quest goals") {
            repository.saveDailyQuestTiers(FoodiDailyQuestSpec.DEFAULT_TIERS)
        }
    }

    fun setDailyQuestDrops(
        dayMillis: Long,
        drops: Int,
        tiers: List<DailyQuestTier>
    ) {
        runMutation(successMsg = "Daily quest drops updated") {
            repository.setDailyQuestDrops(dayMillis, drops, tiers)
        }
    }

    fun adjustDailyQuestDrops(
        dayMillis: Long,
        currentDrops: Int,
        delta: Int,
        tiers: List<DailyQuestTier>
    ) {
        val nextDrops = (currentDrops + delta).coerceIn(0, 1000)
        runMutation(
            successMsg = if (delta > 0) "Daily quest +1 drop ($nextDrops total)" else "Daily quest drops: $nextDrops"
        ) {
            repository.setDailyQuestDrops(dayMillis, nextDrops, tiers)
        }
    }

    fun syncDailyQuestFromDayOrders(
        dayMillis: Long,
        orders: List<DeliveryOrder>,
        tiers: List<DailyQuestTier>
    ) {
        val dayStart = FoodiDailyQuestSpec.dayStartMillis(dayMillis)
        val dayEnd = FoodiDailyQuestSpec.dayEndMillis(dayStart)
        val count = orders.count { it.completedAtMillis in dayStart..dayEnd }
        runMutation(successMsg = "Synced $count drops from day's orders (12:00 AM – 11:59 PM)") {
            repository.setDailyQuestDrops(dayStart, count, tiers)
        }
    }

    fun addQuest(
        title: String,
        platform: String,
        targetDeliveries: Long,
        completedDeliveries: Long,
        bonusAmountCents: Long,
        earnedAtMillisIfClaimed: Long
    ) {
        runMutation(successMsg = "Quest bonus added") {
            repository.addQuest(
                title = title,
                platform = platform,
                targetDeliveries = targetDeliveries,
                completedDeliveries = completedDeliveries,
                bonusAmountCents = bonusAmountCents,
                earnedAtMillisIfClaimed = earnedAtMillisIfClaimed
            )
        }
    }

    fun updateQuest(
        questId: String,
        title: String,
        platform: String,
        targetDeliveries: Long,
        completedDeliveries: Long,
        bonusAmountCents: Long,
        earnedAtMillis: Long
    ) {
        runMutation(successMsg = "Quest updated") {
            repository.updateQuest(
                questId = questId,
                title = title,
                platform = platform,
                targetDeliveries = targetDeliveries,
                completedDeliveries = completedDeliveries,
                bonusAmountCents = bonusAmountCents,
                earnedAtMillis = earnedAtMillis
            )
        }
    }

    fun incrementQuest(quest: QuestBonus) {
        val willClaim = quest.completedDeliveries + 1L >= quest.targetDeliveries
        runMutation(
            successMsg = if (willClaim) "Quest completed & bonus claimed!" else "Quest progress +1"
        ) {
            repository.incrementQuestDelivery(quest, System.currentTimeMillis())
        }
    }

    fun claimQuest(quest: QuestBonus) {
        runMutation(successMsg = "Quest bonus claimed!") {
            repository.claimQuest(quest, System.currentTimeMillis())
        }
    }

    fun deleteQuest(questId: String) {
        runMutation(successMsg = "Quest deleted") {
            repository.deleteQuest(questId)
        }
    }

    fun storeVaultAmount(
        amountCents: Long,
        occurredAtMillis: Long,
        note: String,
        grossAmountCents: Long = 0L,
        expenseAmountCents: Long = 0L,
        expenseSummary: String = "",
        settledForDayKey: String = ""
    ) {
        val cleanNote = note.trim().ifEmpty {
            if (expenseAmountCents > 0L) "Daily cash settlement" else "End of day savings"
        }
        val msg = if (expenseAmountCents > 0L) {
            "Stored ${Formatters.formatTk(amountCents)} (after ${Formatters.formatTk(expenseAmountCents)} expenses)"
        } else {
            "Stored ${Formatters.formatTk(amountCents)} in reserve"
        }
        runMutation(successMsg = msg) {
            repository.addVaultTransaction(
                type = VaultTransaction.TYPE_DEPOSIT,
                amountCents = amountCents,
                occurredAtMillis = occurredAtMillis,
                note = cleanNote,
                grossAmountCents = grossAmountCents,
                expenseAmountCents = expenseAmountCents,
                expenseSummary = expenseSummary,
                settledForDayKey = settledForDayKey
            )
        }
    }

    fun disburseVaultAmount(
        amountCents: Long,
        occurredAtMillis: Long,
        note: String
    ) {
        val cleanNote = note.trim().ifEmpty { "Reserve disbursement" }
        runMutation(successMsg = "Disbursed ${Formatters.formatTk(amountCents)} from reserve") {
            repository.addVaultTransaction(
                type = VaultTransaction.TYPE_DISBURSEMENT,
                amountCents = amountCents,
                occurredAtMillis = occurredAtMillis,
                note = cleanNote
            )
        }
    }

    fun updateVaultTransaction(
        transactionId: String,
        type: String,
        amountCents: Long,
        occurredAtMillis: Long,
        note: String,
        grossAmountCents: Long = 0L,
        expenseAmountCents: Long = 0L,
        expenseSummary: String = "",
        settledForDayKey: String = ""
    ) {
        val label = if (type == VaultTransaction.TYPE_DEPOSIT) "Stored entry" else "Disbursement"
        runMutation(successMsg = "$label updated") {
            repository.updateVaultTransaction(
                transactionId = transactionId,
                type = type,
                amountCents = amountCents,
                occurredAtMillis = occurredAtMillis,
                note = note,
                grossAmountCents = grossAmountCents,
                expenseAmountCents = expenseAmountCents,
                expenseSummary = expenseSummary,
                settledForDayKey = settledForDayKey
            )
        }
    }

    fun deleteVaultTransaction(transactionId: String) {
        runMutation(successMsg = "Reserve entry deleted") {
            repository.deleteVaultTransaction(transactionId)
        }
    }

    fun addLentRecord(
        borrowerName: String,
        borrowerPhone: String,
        amountCents: Long,
        returnedAmountCents: Long,
        lentAtMillis: Long,
        dueBackAtMillis: Long,
        note: String
    ) {
        runMutation(successMsg = "Recorded ${Formatters.formatTk(amountCents)} lent to ${borrowerName.trim()}") {
            repository.addLentRecord(
                borrowerName = borrowerName,
                borrowerPhone = borrowerPhone,
                amountCents = amountCents,
                returnedAmountCents = returnedAmountCents,
                lentAtMillis = lentAtMillis,
                dueBackAtMillis = dueBackAtMillis,
                note = note
            )
        }
    }

    fun updateLentRecord(
        lentId: String,
        borrowerName: String,
        borrowerPhone: String,
        amountCents: Long,
        returnedAmountCents: Long,
        lentAtMillis: Long,
        dueBackAtMillis: Long,
        returnedAtMillisIfReturned: Long,
        note: String
    ) {
        runMutation(successMsg = "Lent record updated") {
            repository.updateLentRecord(
                lentId = lentId,
                borrowerName = borrowerName,
                borrowerPhone = borrowerPhone,
                amountCents = amountCents,
                returnedAmountCents = returnedAmountCents,
                lentAtMillis = lentAtMillis,
                dueBackAtMillis = dueBackAtMillis,
                returnedAtMillisIfReturned = returnedAtMillisIfReturned,
                note = note
            )
        }
    }

    fun recordLentRepayment(
        record: LentRecord,
        additionalRepaidCents: Long,
        occurredAtMillis: Long
    ) {
        val willComplete = (record.returnedAmountCents + additionalRepaidCents) >= record.amountCents
        val msg = if (willComplete) {
            "Marked ${record.borrowerName}'s loan returned!"
        } else {
            "Recorded ${Formatters.formatTk(additionalRepaidCents)} repaid by ${record.borrowerName}"
        }
        runMutation(successMsg = msg) {
            repository.recordLentRepayment(record, additionalRepaidCents, occurredAtMillis)
        }
    }

    fun markLentReturned(record: LentRecord) {
        val remaining = (record.amountCents - record.returnedAmountCents).coerceAtLeast(1L)
        recordLentRepayment(record, remaining, System.currentTimeMillis())
    }

    fun deleteLentRecord(lentId: String) {
        runMutation(successMsg = "Lent record removed") {
            repository.deleteLentRecord(lentId)
        }
    }

    private fun runMutation(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                val result = block()
                result.fold(
                    onSuccess = { _statusMessage.value = successMsg },
                    onFailure = { error ->
                        _statusMessage.value = error.localizedMessage ?: "Cloud sync failed"
                    }
                )
            } finally {
                _isMutating.value = false
            }
        }
    }

    private companion object {
        const val TAG = "ShiftPulseVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
