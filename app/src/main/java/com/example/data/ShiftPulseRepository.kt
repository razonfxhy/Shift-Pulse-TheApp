package com.example.data

import android.content.Context
import com.example.R
import com.example.model.DailyQuestTier
import com.example.model.DeliveryOrder
import com.example.model.DeliveryPlatform
import com.example.model.FoodiDailyQuestSpec
import com.example.model.LentRecord
import com.example.model.QuestBonus
import com.example.model.ShiftRecord
import com.example.model.VaultTransaction
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class ShiftPulseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        createConfiguredFirestore(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val streamFromCache = ConcurrentHashMap<String, Boolean>()
    private val streamPendingWrites = ConcurrentHashMap<String, Boolean>()
    private val activeUploadsCounter = AtomicInteger(0)
    private val slowUploadsCounter = AtomicInteger(0)

    private val _syncStatus = MutableStateFlow(SyncStatus())
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private fun refreshSyncStatus(lastError: String? = _syncStatus.value.lastError) {
        val fromCache = streamFromCache.values.any { it }
        val pendingWrites = streamPendingWrites.values.any { it }
        val uploads = activeUploadsCounter.get().coerceAtLeast(0)
        val slowUploads = slowUploadsCounter.get().coerceAtLeast(0)
        _syncStatus.update { current ->
            val next = current.copy(
                isFromCache = fromCache,
                hasPendingWrites = pendingWrites,
                activeUploads = uploads,
                isSlowUpload = slowUploads > 0,
                lastError = lastError
            )
            if (next == current) current else next
        }
    }

    private fun updateStreamMetadata(key: String, fromCache: Boolean, pendingWrites: Boolean) {
        streamFromCache[key] = fromCache
        streamPendingWrites[key] = pendingWrites
        refreshSyncStatus(lastError = if (!fromCache && !pendingWrites) null else _syncStatus.value.lastError)
    }

    /**
     * Executes a Firestore write task so the UI never freezes on slow/offline networks.
     * Local persistence updates snapshot listeners immediately; if the server has not ACKed
     * within [SLOW_WRITE_THRESHOLD_MS], this returns [WriteOutcome.QUEUED_SLOW_NETWORK] while
     * keeping upload tracking active until the server confirms or fails.
     */
    private suspend fun awaitWriteResilient(
        task: Task<*>,
        operationType: OperationType,
        path: String
    ): WriteOutcome {
        activeUploadsCounter.incrementAndGet()
        refreshSyncStatus(lastError = null)

        var countedSlow = false
        task.addOnCompleteListener { completed ->
            activeUploadsCounter.decrementAndGet()
            if (countedSlow) {
                slowUploadsCounter.decrementAndGet()
                countedSlow = false
            }
            if (completed.isSuccessful) {
                refreshSyncStatus(lastError = null)
            } else {
                val err = completed.exception
                if (err != null) {
                    handleFirestoreError(err, operationType, path)
                }
                refreshSyncStatus(
                    lastError = err?.localizedMessage ?: "Upload failed — check internet"
                )
            }
        }

        val completedQuickly = withTimeoutOrNull(SLOW_WRITE_THRESHOLD_MS) {
            task.await()
            true
        }

        return if (completedQuickly == true) {
            WriteOutcome.SYNCED
        } else {
            if (!task.isComplete) {
                countedSlow = true
                slowUploadsCounter.incrementAndGet()
                refreshSyncStatus(lastError = null)
            }
            WriteOutcome.QUEUED_SLOW_NETWORK
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing cloud data.")
    }

    fun observeShifts(userId: String): Flow<List<ShiftRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/shifts"
        var lastParsed: List<ShiftRecord>? = null
        emitAll(
            db.collection("users").document(uid).collection("shifts")
                .snapshots(MetadataChanges.INCLUDE)
                .mapNotNull { snapshot ->
                    updateStreamMetadata(
                        key = "shifts",
                        fromCache = snapshot.metadata.isFromCache,
                        pendingWrites = snapshot.metadata.hasPendingWrites()
                    )
                    if (lastParsed != null && snapshot.documentChanges.isEmpty()) {
                        return@mapNotNull null
                    }
                    val parsed = snapshot.toObjects(
                        ShiftRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.startedAtMillis }
                    lastParsed = parsed
                    parsed
                }
                .distinctUntilChanged()
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    fun observeOrders(userId: String): Flow<List<DeliveryOrder>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/orders"
        var lastParsed: List<DeliveryOrder>? = null
        emitAll(
            db.collection("users").document(uid).collection("orders")
                .snapshots(MetadataChanges.INCLUDE)
                .mapNotNull { snapshot ->
                    updateStreamMetadata(
                        key = "orders",
                        fromCache = snapshot.metadata.isFromCache,
                        pendingWrites = snapshot.metadata.hasPendingWrites()
                    )
                    if (lastParsed != null && snapshot.documentChanges.isEmpty()) {
                        return@mapNotNull null
                    }
                    val parsed = snapshot.toObjects(
                        DeliveryOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.completedAtMillis }
                    lastParsed = parsed
                    parsed
                }
                .distinctUntilChanged()
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    fun observeQuests(userId: String): Flow<List<QuestBonus>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/quests"
        var lastParsed: List<QuestBonus>? = null
        emitAll(
            db.collection("users").document(uid).collection("quests")
                .snapshots(MetadataChanges.INCLUDE)
                .mapNotNull { snapshot ->
                    updateStreamMetadata(
                        key = "quests",
                        fromCache = snapshot.metadata.isFromCache,
                        pendingWrites = snapshot.metadata.hasPendingWrites()
                    )
                    if (lastParsed != null && snapshot.documentChanges.isEmpty()) {
                        return@mapNotNull null
                    }
                    val parsed = snapshot.toObjects(
                        QuestBonus::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<QuestBonus> { it.status == QuestBonus.STATUS_CLAIMED }
                            .thenByDescending { it.earnedAtMillis ?: it.createdAt?.toDate()?.time ?: 0L }
                    )
                    lastParsed = parsed
                    parsed
                }
                .distinctUntilChanged()
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    fun observeDailyQuestTiers(userId: String): Flow<List<DailyQuestTier>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/questSettings/foodi_daily"
        emitAll(
            db.collection("users").document(uid).collection("questSettings")
                .document("foodi_daily")
                .snapshots(MetadataChanges.INCLUDE)
                .mapNotNull { doc ->
                    updateStreamMetadata(
                        key = "questSettings",
                        fromCache = doc.metadata.isFromCache,
                        pendingWrites = doc.metadata.hasPendingWrites()
                    )
                    if (!doc.exists()) {
                        FoodiDailyQuestSpec.DEFAULT_TIERS
                    } else {
                        val rawList = doc.get("tiers") as? List<*>
                        val parsed = rawList?.mapNotNull { item ->
                            val map = item as? Map<*, *> ?: return@mapNotNull null
                            val target = (map["targetDrops"] as? Number)?.toInt() ?: return@mapNotNull null
                            val bonus = (map["bonusCents"] as? Number)?.toLong() ?: return@mapNotNull null
                            DailyQuestTier(targetDrops = target, bonusCents = bonus)
                        }.orEmpty()
                        FoodiDailyQuestSpec.normalizeTiers(parsed)
                    }
                }
                .distinctUntilChanged()
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    private fun logStreamErrorIfActive(error: Throwable, uid: String, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
            refreshSyncStatus(lastError = exceptionToLog.localizedMessage ?: "Sync error")
        }
    }

    suspend fun saveDailyQuestTiers(tiers: List<DailyQuestTier>): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/questSettings/foodi_daily"
        return try {
            val uid = requireUserId()
            val normalized = FoodiDailyQuestSpec.normalizeTiers(tiers).take(30)
            val docRef = db.collection("users").document(uid)
                .collection("questSettings").document("foodi_daily")
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "tiers" to normalized.map { tier ->
                    mapOf(
                        "targetDrops" to tier.targetDrops,
                        "bonusCents" to tier.bonusCents
                    )
                },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val outcome = awaitWriteResilient(docRef.set(payload), OperationType.WRITE, docPath)
            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setDailyQuestDrops(
        dayMillis: Long,
        drops: Int,
        tiers: List<DailyQuestTier>,
        existingQuest: QuestBonus? = null
    ): Result<WriteOutcome> {
        val dayKey = FoodiDailyQuestSpec.dayKeyForMillis(dayMillis)
        val docId = FoodiDailyQuestSpec.dailyDocId(dayKey)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/quests/$docId"
        return try {
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid)
            val questRef = userDoc.collection("quests").document(docId)
            docPath = questRef.path

            val safeDrops = drops.coerceIn(0, 1000)
            val eval = FoodiDailyQuestSpec.evaluate(tiers, safeDrops)
            val isUnlocked = eval.unlockedTier != null && eval.unlockedBonusCents > 0L
            val dayStart = FoodiDailyQuestSpec.dayStartMillis(dayMillis)
            val earnedMillis = FoodiDailyQuestSpec.clampTimestampToDay(System.currentTimeMillis(), dayStart)

            val task = if (existingQuest != null) {
                val updates = mutableMapOf<String, Any>(
                    "title" to FoodiDailyQuestSpec.dailyQuestTitle(dayStart),
                    "platform" to DeliveryPlatform.FOODI.displayName,
                    "questType" to QuestBonus.TYPE_DAILY_LADDER,
                    "dayKey" to dayKey,
                    "targetDeliveries" to eval.nextTargetDrops.toLong(),
                    "completedDeliveries" to safeDrops.toLong(),
                    "bonusAmountCents" to eval.unlockedBonusCents,
                    "status" to if (isUnlocked) QuestBonus.STATUS_CLAIMED else QuestBonus.STATUS_IN_PROGRESS,
                    "earnedAtMillis" to if (isUnlocked) earnedMillis else FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                questRef.update(updates)
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "title" to FoodiDailyQuestSpec.dailyQuestTitle(dayStart),
                    "platform" to DeliveryPlatform.FOODI.displayName,
                    "questType" to QuestBonus.TYPE_DAILY_LADDER,
                    "dayKey" to dayKey,
                    "targetDeliveries" to eval.nextTargetDrops.toLong(),
                    "completedDeliveries" to safeDrops.toLong(),
                    "bonusAmountCents" to eval.unlockedBonusCents,
                    "status" to if (isUnlocked) QuestBonus.STATUS_CLAIMED else QuestBonus.STATUS_IN_PROGRESS,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (isUnlocked) {
                    payload["earnedAtMillis"] = earnedMillis
                }
                questRef.set(payload)
            }
            Result.success(awaitWriteResilient(task, OperationType.WRITE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun startShift(
        platform: String,
        startedAtMillis: Long,
        notes: String
    ): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/shifts"
        return try {
            val uid = requireUserId()
            val cleanPlatform = platform.trim().take(40).ifEmpty { DeliveryPlatform.FOODI.displayName }
            val cleanNotes = notes.trim().take(200)
            require(startedAtMillis in 1L..4102444800000L) { "Invalid shift start time" }

            val docRef = db.collection("users").document(uid).collection("shifts").document()
            docPath = docRef.path
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "platform" to cleanPlatform,
                "startedAtMillis" to startedAtMillis,
                "status" to ShiftRecord.STATUS_ACTIVE,
                "notes" to cleanNotes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            Result.success(awaitWriteResilient(docRef.set(payload), OperationType.CREATE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun logCompletedShift(
        platform: String,
        startedAtMillis: Long,
        endedAtMillis: Long,
        notes: String
    ): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/shifts"
        return try {
            val uid = requireUserId()
            val cleanPlatform = platform.trim().take(40).ifEmpty { DeliveryPlatform.FOODI.displayName }
            val cleanNotes = notes.trim().take(200)
            require(startedAtMillis in 1L..4102444800000L) { "Invalid shift start time" }
            require(endedAtMillis in startedAtMillis..4102444800000L) { "End time must be after start time" }

            val docRef = db.collection("users").document(uid).collection("shifts").document()
            docPath = docRef.path
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "platform" to cleanPlatform,
                "startedAtMillis" to startedAtMillis,
                "endedAtMillis" to endedAtMillis,
                "status" to ShiftRecord.STATUS_COMPLETED,
                "notes" to cleanNotes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            Result.success(awaitWriteResilient(docRef.set(payload), OperationType.CREATE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateShift(
        shiftId: String,
        platform: String,
        startedAtMillis: Long,
        endedAtMillis: Long?,
        status: String,
        notes: String
    ): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/shifts/$shiftId"
        return try {
            val uid = requireUserId()
            require(shiftId.isNotBlank()) { "Shift ID required" }
            val cleanPlatform = platform.trim().take(40).ifEmpty { DeliveryPlatform.FOODI.displayName }
            val cleanNotes = notes.trim().take(200)
            require(startedAtMillis in 1L..4102444800000L) { "Invalid shift start time" }

            val updates = mutableMapOf<String, Any>(
                "platform" to cleanPlatform,
                "startedAtMillis" to startedAtMillis,
                "notes" to cleanNotes,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (status == ShiftRecord.STATUS_COMPLETED) {
                val safeEnd = (endedAtMillis ?: startedAtMillis).coerceAtLeast(startedAtMillis)
                updates["status"] = ShiftRecord.STATUS_COMPLETED
                updates["endedAtMillis"] = safeEnd
            }

            val docRef = db.collection("users").document(uid).collection("shifts").document(shiftId)
            docPath = docRef.path
            Result.success(awaitWriteResilient(docRef.update(updates), OperationType.UPDATE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun endShift(
        shiftId: String,
        startedAtMillis: Long,
        endedAtMillis: Long,
        notes: String
    ): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/shifts/$shiftId"
        return try {
            val uid = requireUserId()
            require(shiftId.isNotBlank()) { "Shift ID required" }
            val safeEnd = endedAtMillis.coerceAtLeast(startedAtMillis)
            val cleanNotes = notes.trim().take(200)
            val docRef = db.collection("users").document(uid).collection("shifts").document(shiftId)
            docPath = docRef.path
            val updates = mapOf<String, Any>(
                "endedAtMillis" to safeEnd,
                "status" to ShiftRecord.STATUS_COMPLETED,
                "notes" to cleanNotes,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            Result.success(awaitWriteResilient(docRef.update(updates), OperationType.UPDATE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recallShiftLive(
        shiftId: String,
        activeShiftToEndFirst: ShiftRecord? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/shifts/$shiftId"
        return try {
            val uid = requireUserId()
            require(shiftId.isNotBlank()) { "Shift ID required" }
            val safeNow = nowMillis.coerceIn(1L, 4102444800000L)
            val shiftsCol = db.collection("users").document(uid).collection("shifts")
            val targetRef = shiftsCol.document(shiftId)
            docPath = targetRef.path

            val batch = db.batch()
            if (activeShiftToEndFirst != null &&
                activeShiftToEndFirst.id.isNotBlank() &&
                activeShiftToEndFirst.id != shiftId
            ) {
                val activeRef = shiftsCol.document(activeShiftToEndFirst.id)
                batch.update(
                    activeRef,
                    mapOf(
                        "status" to ShiftRecord.STATUS_COMPLETED,
                        "endedAtMillis" to safeNow.coerceAtLeast(activeShiftToEndFirst.startedAtMillis),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                targetRef,
                mapOf(
                    "status" to ShiftRecord.STATUS_ACTIVE,
                    "endedAtMillis" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            Result.success(awaitWriteResilient(batch.commit(), OperationType.UPDATE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteShiftWithOrders(shiftId: String, orderIds: List<String>): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/shifts/$shiftId"
        return try {
            val uid = requireUserId()
            require(shiftId.isNotBlank()) { "Shift ID required" }
            val userDoc = db.collection("users").document(uid)
            val shiftRef = userDoc.collection("shifts").document(shiftId)
            docPath = shiftRef.path

            val batch = db.batch()
            orderIds.forEach { orderId ->
                if (orderId.isNotBlank()) {
                    batch.delete(userDoc.collection("orders").document(orderId))
                }
            }
            batch.delete(shiftRef)
            Result.success(awaitWriteResilient(batch.commit(), OperationType.DELETE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addOrder(
        shiftId: String,
        platform: String,
        merchantName: String,
        basePayCents: Long,
        tipCents: Long,
        completedAtMillis: Long,
        countTowardDailyQuest: Boolean,
        dailyQuestTiers: List<DailyQuestTier>,
        existingDailyQuest: QuestBonus? = null,
        customQuestToIncrement: QuestBonus? = null
    ): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders"
        return try {
            val uid = requireUserId()
            require(shiftId.isNotBlank()) { "Shift ID is required" }
            val cleanPlatform = platform.trim().take(40).ifEmpty { DeliveryPlatform.FOODI.displayName }
            val cleanMerchant = merchantName.trim().take(80)
            require(cleanMerchant.isNotEmpty()) { "Merchant name is required" }
            require(basePayCents in 0L..100_000_000L) { "Base pay out of range" }
            require(tipCents in 0L..100_000_000L) { "Tip amount out of range" }
            require(completedAtMillis in 1L..4102444800000L) { "Invalid order timestamp" }

            val userDoc = db.collection("users").document(uid)
            val orderRef = userDoc.collection("orders").document()
            docPath = orderRef.path
            val orderPayload = mapOf(
                "userId" to uid,
                "shiftId" to shiftId,
                "platform" to cleanPlatform,
                "merchantName" to cleanMerchant,
                "basePayCents" to basePayCents,
                "tipCents" to tipCents,
                "completedAtMillis" to completedAtMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            // Use offline-safe WriteBatch instead of runTransaction so orders save instantly on slow internet.
            val batch = db.batch()
            batch.set(orderRef, orderPayload)

            if (countTowardDailyQuest) {
                val dayKey = FoodiDailyQuestSpec.dayKeyForMillis(completedAtMillis)
                val dailyDocId = FoodiDailyQuestSpec.dailyDocId(dayKey)
                val dailyRef = userDoc.collection("quests").document(dailyDocId)
                val dayStart = FoodiDailyQuestSpec.dayStartMillis(completedAtMillis)
                val earnedMillis = FoodiDailyQuestSpec.clampTimestampToDay(completedAtMillis, dayStart)
                val prevDrops = (existingDailyQuest?.completedDeliveries ?: 0L).toInt()
                val nextDrops = (prevDrops + 1).coerceIn(0, 1000)
                val eval = FoodiDailyQuestSpec.evaluate(dailyQuestTiers, nextDrops)
                val isUnlocked = eval.unlockedTier != null && eval.unlockedBonusCents > 0L

                if (existingDailyQuest != null) {
                    val updates = mutableMapOf<String, Any>(
                        "title" to FoodiDailyQuestSpec.dailyQuestTitle(dayStart),
                        "platform" to DeliveryPlatform.FOODI.displayName,
                        "questType" to QuestBonus.TYPE_DAILY_LADDER,
                        "dayKey" to dayKey,
                        "targetDeliveries" to eval.nextTargetDrops.toLong(),
                        "completedDeliveries" to nextDrops.toLong(),
                        "bonusAmountCents" to eval.unlockedBonusCents,
                        "status" to if (isUnlocked) QuestBonus.STATUS_CLAIMED else QuestBonus.STATUS_IN_PROGRESS,
                        "earnedAtMillis" to if (isUnlocked) earnedMillis else FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.update(dailyRef, updates)
                } else {
                    val dailyPayload = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "title" to FoodiDailyQuestSpec.dailyQuestTitle(dayStart),
                        "platform" to DeliveryPlatform.FOODI.displayName,
                        "questType" to QuestBonus.TYPE_DAILY_LADDER,
                        "dayKey" to dayKey,
                        "targetDeliveries" to eval.nextTargetDrops.toLong(),
                        "completedDeliveries" to nextDrops.toLong(),
                        "bonusAmountCents" to eval.unlockedBonusCents,
                        "status" to if (isUnlocked) QuestBonus.STATUS_CLAIMED else QuestBonus.STATUS_IN_PROGRESS,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (isUnlocked) {
                        dailyPayload["earnedAtMillis"] = earnedMillis
                    }
                    batch.set(dailyRef, dailyPayload)
                }
            } else if (customQuestToIncrement != null &&
                customQuestToIncrement.status == QuestBonus.STATUS_IN_PROGRESS &&
                customQuestToIncrement.completedDeliveries < customQuestToIncrement.targetDeliveries
            ) {
                val nextCount = (customQuestToIncrement.completedDeliveries + 1L)
                    .coerceAtMost(customQuestToIncrement.targetDeliveries)
                val questRef = userDoc.collection("quests").document(customQuestToIncrement.id)
                val questUpdates = mutableMapOf<String, Any>(
                    "completedDeliveries" to nextCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (nextCount >= customQuestToIncrement.targetDeliveries) {
                    questUpdates["status"] = QuestBonus.STATUS_CLAIMED
                    questUpdates["earnedAtMillis"] = completedAtMillis
                }
                batch.update(questRef, questUpdates)
            }

            Result.success(awaitWriteResilient(batch.commit(), OperationType.CREATE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOrder(
        orderId: String,
        shiftId: String,
        platform: String,
        merchantName: String,
        basePayCents: Long,
        tipCents: Long,
        completedAtMillis: Long
    ): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders/$orderId"
        return try {
            val uid = requireUserId()
            require(orderId.isNotBlank()) { "Order ID required" }
            require(shiftId.isNotBlank()) { "Shift ID required" }
            val cleanPlatform = platform.trim().take(40).ifEmpty { DeliveryPlatform.FOODI.displayName }
            val cleanMerchant = merchantName.trim().take(80)
            require(cleanMerchant.isNotEmpty()) { "Merchant name is required" }
            require(basePayCents in 0L..100_000_000L) { "Base pay out of range" }
            require(tipCents in 0L..100_000_000L) { "Tip amount out of range" }
            require(completedAtMillis in 1L..4102444800000L) { "Invalid order timestamp" }

            val docRef = db.collection("users").document(uid).collection("orders").document(orderId)
            docPath = docRef.path
            val task = docRef.update(
                mapOf(
                    "shiftId" to shiftId,
                    "platform" to cleanPlatform,
                    "merchantName" to cleanMerchant,
                    "basePayCents" to basePayCents,
                    "tipCents" to tipCents,
                    "completedAtMillis" to completedAtMillis,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            Result.success(awaitWriteResilient(task, OperationType.UPDATE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteOrder(orderId: String): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders/$orderId"
        return try {
            val uid = requireUserId()
            require(orderId.isNotBlank()) { "Order ID required" }
            val docRef = db.collection("users").document(uid).collection("orders").document(orderId)
            docPath = docRef.path
            Result.success(awaitWriteResilient(docRef.delete(), OperationType.DELETE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addQuest(
        title: String,
        platform: String,
        targetDeliveries: Long,
        completedDeliveries: Long,
        bonusAmountCents: Long,
        earnedAtMillisIfClaimed: Long
    ): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/quests"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            val cleanPlatform = platform.trim().take(40).ifEmpty { DeliveryPlatform.FOODI.displayName }
            require(cleanTitle.isNotEmpty()) { "Quest title is required" }
            require(targetDeliveries in 1L..1000L) { "Target deliveries must be between 1 and 1000" }
            val safeCompleted = completedDeliveries.coerceIn(0L, targetDeliveries)
            require(bonusAmountCents in 0L..100_000_000L) { "Bonus amount out of range" }

            val isClaimed = safeCompleted >= targetDeliveries
            val docRef = db.collection("users").document(uid).collection("quests").document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "platform" to cleanPlatform,
                "questType" to QuestBonus.TYPE_CUSTOM,
                "targetDeliveries" to targetDeliveries,
                "completedDeliveries" to safeCompleted,
                "bonusAmountCents" to bonusAmountCents,
                "status" to if (isClaimed) QuestBonus.STATUS_CLAIMED else QuestBonus.STATUS_IN_PROGRESS,
                "earnedAtMillis" to if (isClaimed) earnedAtMillisIfClaimed else null,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            Result.success(awaitWriteResilient(docRef.set(payload), OperationType.CREATE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateQuest(
        questId: String,
        title: String,
        platform: String,
        targetDeliveries: Long,
        completedDeliveries: Long,
        bonusAmountCents: Long,
        earnedAtMillis: Long
    ): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/quests/$questId"
        return try {
            val uid = requireUserId()
            require(questId.isNotBlank()) { "Quest ID required" }
            val cleanTitle = title.trim().take(80)
            val cleanPlatform = platform.trim().take(40).ifEmpty { DeliveryPlatform.FOODI.displayName }
            require(cleanTitle.isNotEmpty()) { "Quest title is required" }
            require(targetDeliveries in 1L..1000L) { "Target deliveries must be between 1 and 1000" }
            val safeCompleted = completedDeliveries.coerceIn(0L, targetDeliveries)
            require(bonusAmountCents in 0L..100_000_000L) { "Bonus amount out of range" }
            require(earnedAtMillis in 1L..4102444800000L) { "Invalid earned timestamp" }

            val isClaimed = safeCompleted >= targetDeliveries
            val docRef = db.collection("users").document(uid).collection("quests").document(questId)
            docPath = docRef.path

            val updates = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "platform" to cleanPlatform,
                "targetDeliveries" to targetDeliveries,
                "completedDeliveries" to safeCompleted,
                "bonusAmountCents" to bonusAmountCents,
                "status" to if (isClaimed) QuestBonus.STATUS_CLAIMED else QuestBonus.STATUS_IN_PROGRESS,
                "earnedAtMillis" to if (isClaimed) earnedAtMillis else FieldValue.delete(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            Result.success(awaitWriteResilient(docRef.update(updates), OperationType.UPDATE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementQuestDelivery(quest: QuestBonus, nowMillis: Long): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/quests/${quest.id}"
        return try {
            val uid = requireUserId()
            require(quest.id.isNotBlank()) { "Quest ID required" }
            if (quest.status == QuestBonus.STATUS_CLAIMED) return Result.success(WriteOutcome.SYNCED)

            val nextCount = (quest.completedDeliveries + 1L).coerceAtMost(quest.targetDeliveries)
            val reachedTarget = nextCount >= quest.targetDeliveries
            val docRef = db.collection("users").document(uid).collection("quests").document(quest.id)
            docPath = docRef.path

            val updates = mutableMapOf<String, Any>(
                "completedDeliveries" to nextCount,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (reachedTarget) {
                updates["status"] = QuestBonus.STATUS_CLAIMED
                updates["earnedAtMillis"] = nowMillis
            }
            Result.success(awaitWriteResilient(docRef.update(updates), OperationType.UPDATE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun claimQuest(quest: QuestBonus, earnedAtMillis: Long): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/quests/${quest.id}"
        return try {
            val uid = requireUserId()
            require(quest.id.isNotBlank()) { "Quest ID required" }
            if (quest.status == QuestBonus.STATUS_CLAIMED) return Result.success(WriteOutcome.SYNCED)

            val docRef = db.collection("users").document(uid).collection("quests").document(quest.id)
            docPath = docRef.path
            val task = docRef.update(
                mapOf(
                    "completedDeliveries" to quest.targetDeliveries,
                    "status" to QuestBonus.STATUS_CLAIMED,
                    "earnedAtMillis" to earnedAtMillis,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            Result.success(awaitWriteResilient(task, OperationType.UPDATE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteQuest(questId: String): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/quests/$questId"
        return try {
            val uid = requireUserId()
            require(questId.isNotBlank()) { "Quest ID required" }
            val docRef = db.collection("users").document(uid).collection("quests").document(questId)
            docPath = docRef.path
            Result.success(awaitWriteResilient(docRef.delete(), OperationType.DELETE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeVaultTransactions(userId: String): Flow<List<VaultTransaction>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/vaultTransactions"
        var lastParsed: List<VaultTransaction>? = null
        emitAll(
            db.collection("users").document(uid).collection("vaultTransactions")
                .snapshots(MetadataChanges.INCLUDE)
                .mapNotNull { snapshot ->
                    updateStreamMetadata(
                        key = "vault",
                        fromCache = snapshot.metadata.isFromCache,
                        pendingWrites = snapshot.metadata.hasPendingWrites()
                    )
                    if (lastParsed != null && snapshot.documentChanges.isEmpty()) {
                        return@mapNotNull null
                    }
                    val parsed = snapshot.toObjects(
                        VaultTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.occurredAtMillis }
                    lastParsed = parsed
                    parsed
                }
                .distinctUntilChanged()
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    suspend fun addVaultTransaction(
        type: String,
        amountCents: Long,
        occurredAtMillis: Long,
        note: String,
        grossAmountCents: Long = 0L,
        expenseAmountCents: Long = 0L,
        expenseSummary: String = "",
        settledForDayKey: String = ""
    ): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/vaultTransactions"
        return try {
            val uid = requireUserId()
            require(type == VaultTransaction.TYPE_DEPOSIT || type == VaultTransaction.TYPE_DISBURSEMENT) {
                "Invalid vault transaction type"
            }
            require(amountCents in 1L..100_000_000L) { "Amount must be greater than ৳0" }
            require(occurredAtMillis in 1L..4102444800000L) { "Invalid transaction timestamp" }
            require(grossAmountCents in 0L..100_000_000L) { "Gross amount out of range" }
            require(expenseAmountCents in 0L..100_000_000L) { "Expense amount out of range" }
            val cleanNote = note.trim().take(200)
            val cleanExpenseSummary = expenseSummary.trim().take(200)
            val cleanDayKey = settledForDayKey.trim().take(20)

            val docRef = db.collection("users").document(uid).collection("vaultTransactions").document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "type" to type,
                "amountCents" to amountCents,
                "occurredAtMillis" to occurredAtMillis,
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (type == VaultTransaction.TYPE_DEPOSIT) {
                if (grossAmountCents > 0L) payload["grossAmountCents"] = grossAmountCents
                if (expenseAmountCents > 0L) payload["expenseAmountCents"] = expenseAmountCents
                if (cleanExpenseSummary.isNotEmpty()) payload["expenseSummary"] = cleanExpenseSummary
                if (cleanDayKey.isNotEmpty()) payload["settledForDayKey"] = cleanDayKey
            }
            Result.success(awaitWriteResilient(docRef.set(payload), OperationType.CREATE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateVaultTransaction(
        transactionId: String,
        type: String,
        amountCents: Long,
        occurredAtMillis: Long,
        note: String,
        grossAmountCents: Long = 0L,
        expenseAmountCents: Long = 0L,
        expenseSummary: String = "",
        settledForDayKey: String = ""
    ): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/vaultTransactions/$transactionId"
        return try {
            val uid = requireUserId()
            require(transactionId.isNotBlank()) { "Transaction ID required" }
            require(type == VaultTransaction.TYPE_DEPOSIT || type == VaultTransaction.TYPE_DISBURSEMENT) {
                "Invalid vault transaction type"
            }
            require(amountCents in 1L..100_000_000L) { "Amount must be greater than ৳0" }
            require(occurredAtMillis in 1L..4102444800000L) { "Invalid transaction timestamp" }
            require(grossAmountCents in 0L..100_000_000L) { "Gross amount out of range" }
            require(expenseAmountCents in 0L..100_000_000L) { "Expense amount out of range" }
            val cleanNote = note.trim().take(200)
            val cleanExpenseSummary = expenseSummary.trim().take(200)
            val cleanDayKey = settledForDayKey.trim().take(20)

            val docRef = db.collection("users").document(uid)
                .collection("vaultTransactions").document(transactionId)
            docPath = docRef.path
            val isDeposit = type == VaultTransaction.TYPE_DEPOSIT
            val updates = mutableMapOf<String, Any>(
                "type" to type,
                "amountCents" to amountCents,
                "occurredAtMillis" to occurredAtMillis,
                "note" to cleanNote,
                "grossAmountCents" to if (isDeposit && grossAmountCents > 0L) grossAmountCents else FieldValue.delete(),
                "expenseAmountCents" to if (isDeposit && expenseAmountCents > 0L) expenseAmountCents else FieldValue.delete(),
                "expenseSummary" to if (isDeposit && cleanExpenseSummary.isNotEmpty()) cleanExpenseSummary else FieldValue.delete(),
                "settledForDayKey" to if (isDeposit && cleanDayKey.isNotEmpty()) cleanDayKey else FieldValue.delete(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            Result.success(awaitWriteResilient(docRef.update(updates), OperationType.UPDATE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVaultTransaction(transactionId: String): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/vaultTransactions/$transactionId"
        return try {
            val uid = requireUserId()
            require(transactionId.isNotBlank()) { "Transaction ID required" }
            val docRef = db.collection("users").document(uid)
                .collection("vaultTransactions").document(transactionId)
            docPath = docRef.path
            Result.success(awaitWriteResilient(docRef.delete(), OperationType.DELETE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeLentRecords(userId: String): Flow<List<LentRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/lentRecords"
        var lastParsed: List<LentRecord>? = null
        emitAll(
            db.collection("users").document(uid).collection("lentRecords")
                .snapshots(MetadataChanges.INCLUDE)
                .mapNotNull { snapshot ->
                    updateStreamMetadata(
                        key = "lent",
                        fromCache = snapshot.metadata.isFromCache,
                        pendingWrites = snapshot.metadata.hasPendingWrites()
                    )
                    if (lastParsed != null && snapshot.documentChanges.isEmpty()) {
                        return@mapNotNull null
                    }
                    val parsed = snapshot.toObjects(
                        LentRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<LentRecord> { it.isReturnedEntry() }
                            .thenBy { if (it.isReturnedEntry()) -(it.returnedAtMillis ?: it.lentAtMillis) else it.dueBackAtMillis }
                            .thenByDescending { it.lentAtMillis }
                    )
                    lastParsed = parsed
                    parsed
                }
                .distinctUntilChanged()
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    suspend fun addLentRecord(
        borrowerName: String,
        borrowerPhone: String,
        amountCents: Long,
        returnedAmountCents: Long,
        lentAtMillis: Long,
        dueBackAtMillis: Long,
        note: String
    ): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lentRecords"
        return try {
            val uid = requireUserId()
            val cleanName = borrowerName.trim().take(80)
            val cleanPhone = borrowerPhone.trim().take(30)
            val cleanNote = note.trim().take(200)
            require(cleanName.isNotEmpty()) { "Person name is required" }
            require(amountCents in 1L..100_000_000L) { "Lent amount must be greater than ৳0" }
            val safeReturned = returnedAmountCents.coerceIn(0L, amountCents)
            require(lentAtMillis in 1L..4102444800000L) { "Invalid given date" }
            require(dueBackAtMillis in lentAtMillis..4102444800000L) { "Return date must be on or after given date" }

            val isReturned = safeReturned >= amountCents
            val docRef = db.collection("users").document(uid).collection("lentRecords").document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "borrowerName" to cleanName,
                "borrowerPhone" to cleanPhone,
                "amountCents" to amountCents,
                "returnedAmountCents" to safeReturned,
                "lentAtMillis" to lentAtMillis,
                "dueBackAtMillis" to dueBackAtMillis,
                "status" to if (isReturned) LentRecord.STATUS_RETURNED else LentRecord.STATUS_OUTSTANDING,
                "returnedAtMillis" to if (isReturned) System.currentTimeMillis().coerceIn(1L, 4102444800000L) else null,
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            Result.success(awaitWriteResilient(docRef.set(payload), OperationType.CREATE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLentRecord(
        lentId: String,
        borrowerName: String,
        borrowerPhone: String,
        amountCents: Long,
        returnedAmountCents: Long,
        lentAtMillis: Long,
        dueBackAtMillis: Long,
        returnedAtMillisIfReturned: Long,
        note: String
    ): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lentRecords/$lentId"
        return try {
            val uid = requireUserId()
            require(lentId.isNotBlank()) { "Lent record ID required" }
            val cleanName = borrowerName.trim().take(80)
            val cleanPhone = borrowerPhone.trim().take(30)
            val cleanNote = note.trim().take(200)
            require(cleanName.isNotEmpty()) { "Person name is required" }
            require(amountCents in 1L..100_000_000L) { "Lent amount must be greater than ৳0" }
            val safeReturned = returnedAmountCents.coerceIn(0L, amountCents)
            require(lentAtMillis in 1L..4102444800000L) { "Invalid given date" }
            require(dueBackAtMillis in lentAtMillis..4102444800000L) { "Return date must be on or after given date" }

            val isReturned = safeReturned >= amountCents
            val safeReturnedAt = returnedAtMillisIfReturned.coerceIn(1L, 4102444800000L)
            val docRef = db.collection("users").document(uid).collection("lentRecords").document(lentId)
            docPath = docRef.path
            val updates = mapOf<String, Any>(
                "borrowerName" to cleanName,
                "borrowerPhone" to cleanPhone,
                "amountCents" to amountCents,
                "returnedAmountCents" to safeReturned,
                "lentAtMillis" to lentAtMillis,
                "dueBackAtMillis" to dueBackAtMillis,
                "status" to if (isReturned) LentRecord.STATUS_RETURNED else LentRecord.STATUS_OUTSTANDING,
                "returnedAtMillis" to if (isReturned) safeReturnedAt else FieldValue.delete(),
                "note" to cleanNote,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            Result.success(awaitWriteResilient(docRef.update(updates), OperationType.UPDATE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordLentRepayment(
        record: LentRecord,
        additionalRepaidCents: Long,
        occurredAtMillis: Long
    ): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lentRecords/${record.id}"
        return try {
            val uid = requireUserId()
            require(record.id.isNotBlank()) { "Lent record ID required" }
            require(additionalRepaidCents > 0L) { "Repayment amount must be greater than ৳0" }
            val nextRepaid = (record.returnedAmountCents + additionalRepaidCents).coerceIn(0L, record.amountCents)
            val isReturned = nextRepaid >= record.amountCents
            val safeReturnedAt = occurredAtMillis.coerceIn(1L, 4102444800000L)

            val docRef = db.collection("users").document(uid).collection("lentRecords").document(record.id)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>(
                "returnedAmountCents" to nextRepaid,
                "status" to if (isReturned) LentRecord.STATUS_RETURNED else LentRecord.STATUS_OUTSTANDING,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isReturned) {
                updates["returnedAtMillis"] = safeReturnedAt
            } else {
                updates["returnedAtMillis"] = FieldValue.delete()
            }
            Result.success(awaitWriteResilient(docRef.update(updates), OperationType.UPDATE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLentRecord(lentId: String): Result<WriteOutcome> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lentRecords/$lentId"
        return try {
            val uid = requireUserId()
            require(lentId.isNotBlank()) { "Lent record ID required" }
            val docRef = db.collection("users").document(uid).collection("lentRecords").document(lentId)
            docPath = docRef.path
            Result.success(awaitWriteResilient(docRef.delete(), OperationType.DELETE, docPath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        private const val SLOW_WRITE_THRESHOLD_MS = 2_500L
        private const val LOW_RAM_CACHE_SIZE_BYTES = 40L * 1024L * 1024L

        fun createConfiguredFirestore(databaseId: String): FirebaseFirestore {
            val db = FirebaseFirestore.getInstance(databaseId)
            runCatching {
                val settings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder()
                            .setSizeBytes(LOW_RAM_CACHE_SIZE_BYTES)
                            .build()
                    )
                    .build()
                db.firestoreSettings = settings
            }
            return db
        }
    }
}
