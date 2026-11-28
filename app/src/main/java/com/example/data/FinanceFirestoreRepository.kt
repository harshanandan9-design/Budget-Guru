package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AllocationBucket
import com.example.model.BudgetExpense
import com.example.model.CashFlowGroup
import com.example.model.CashFlowItem
import com.example.model.DashboardInsights
import com.example.model.FuturePurchaseItem
import com.example.model.FuturePurchaseStatus
import com.example.model.GoalType
import com.example.model.PurchaseCheckRecord
import com.example.model.PurchaseClassification
import com.example.model.PurchaseOutcome
import com.example.model.PurchasePriority
import com.example.model.PurchaseVerdict
import com.example.model.UserFinanceProfile
import com.example.model.WealthGoal
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FinanceFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeProfile(userId: String): Flow<UserFinanceProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserFinanceProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeCashFlows(userId: String): Flow<List<CashFlowItem>> = flow {
        val path = "users/$userId/cash_flows"
        emitAll(
            userDoc(userId).collection("cash_flows").snapshots()
                .map { snap ->
                    snap.toObjects(
                        CashFlowItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeExpenses(userId: String): Flow<List<BudgetExpense>> = flow {
        val path = "users/$userId/expenses"
        emitAll(
            userDoc(userId).collection("expenses").snapshots()
                .map { snap ->
                    snap.toObjects(
                        BudgetExpense::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeFuturePurchases(userId: String): Flow<List<FuturePurchaseItem>> = flow {
        val path = "users/$userId/future_purchases"
        emitAll(
            userDoc(userId).collection("future_purchases").snapshots()
                .map { snap ->
                    snap.toObjects(
                        FuturePurchaseItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeGoals(userId: String): Flow<List<WealthGoal>> = flow {
        val path = "users/$userId/goals"
        emitAll(
            userDoc(userId).collection("goals").snapshots()
                .map { snap ->
                    snap.toObjects(
                        WealthGoal::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observePurchaseChecks(userId: String): Flow<List<PurchaseCheckRecord>> = flow {
        val path = "users/$userId/purchase_checks"
        emitAll(
            userDoc(userId).collection("purchase_checks").snapshots()
                .map { snap ->
                    snap.toObjects(
                        PurchaseCheckRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun handleFlowError(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    suspend fun ensureProfileInitialized(displayName: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                val safeName = displayName.trim().ifBlank { "Guru Explorer" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "monthlyWorkHours" to 160L,
                    "currencyCode" to "INR",
                    "emergencyTargetMonths" to 6L,
                    "hasHealthInsurance" to false,
                    "hasTermLifeInsurance" to false,
                    "hasDisabilityCover" to false,
                    "healthCoverAmount" to 0.0,
                    "termCoverAmount" to 0.0,
                    "xp" to 25L,
                    "streakDays" to 1L,
                    "resistedImpulseCount" to 0L,
                    "unlockedBadges" to emptyList<String>(),
                    "onboardingCompleted" to false,
                    "allocationNecessitiesPct" to 40L,
                    "allocationUsefulPct" to 20L,
                    "allocationWantsPct" to 15L,
                    "allocationLuxuryPct" to 10L,
                    "allocationFuturePct" to 15L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun getProfileOnce(userId: String): Result<UserFinanceProfile?> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            require(uid == userId) { "Authenticated user mismatch." }
            val snap = userDoc(uid).get().await()
            val profile = snap.toObject(
                UserFinanceProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    data class NewCashFlowPayload(
        val title: String,
        val group: CashFlowGroup,
        val category: String,
        val monthlyAmount: Double,
        val balanceAmount: Double
    )

    suspend fun replaceAllCashFlowsAndUpdateProfile(
        existingIds: List<String>,
        newItems: List<NewCashFlowPayload>,
        displayName: String,
        monthlyWorkHours: Long,
        currencyCode: String,
        onboardingCompleted: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = userDoc(uid)
            docPath = userRef.path
            val cashFlowsCol = userRef.collection("cash_flows")

            val deleteIds = existingIds.filter { it.isNotBlank() }.distinct()
            val maxOpsPerBatch = 450
            val reservedForInsertsAndProfile = newItems.size + 1
            val firstDeleteChunkSize = (maxOpsPerBatch - reservedForInsertsAndProfile).coerceAtLeast(0)

            // If user had unusually many existing rows, delete overflow chunks first
            if (deleteIds.size > firstDeleteChunkSize) {
                val overflowDeletes = deleteIds.dropLast(firstDeleteChunkSize)
                overflowDeletes.chunked(maxOpsPerBatch).forEach { chunk ->
                    val deleteBatch = db.batch()
                    chunk.forEach { id -> deleteBatch.delete(cashFlowsCol.document(id)) }
                    deleteBatch.commit().await()
                }
            }

            val finalDeletes = if (deleteIds.size > firstDeleteChunkSize) {
                deleteIds.takeLast(firstDeleteChunkSize)
            } else {
                deleteIds
            }

            val batch = db.batch()
            finalDeletes.forEach { id ->
                batch.delete(cashFlowsCol.document(id))
            }
            newItems.forEach { item ->
                val docRef = cashFlowsCol.document()
                val safeCategory = item.category.trim().ifBlank { "Other" }.take(40)
                val safeTitle = item.title.trim().ifBlank { safeCategory }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "groupType" to item.group.name,
                    "category" to safeCategory,
                    "monthlyAmount" to item.monthlyAmount.coerceIn(0.0, 1_000_000_000.0),
                    "balanceAmount" to item.balanceAmount.coerceIn(0.0, 10_000_000_000.0),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload)
            }

            val safeName = displayName.trim().ifBlank { "Guru Explorer" }.take(80)
            val safeHours = monthlyWorkHours.coerceIn(1L, 744L)
            val safeCurrency = if (currencyCode in listOf("INR", "USD", "EUR")) currencyCode else "INR"
            batch.update(
                userRef,
                mapOf(
                    "displayName" to safeName,
                    "monthlyWorkHours" to safeHours,
                    "currencyCode" to safeCurrency,
                    "onboardingCompleted" to onboardingCompleted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileSettings(
        displayName: String,
        monthlyWorkHours: Long,
        currencyCode: String,
        onboardingCompleted: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            val safeName = displayName.trim().ifBlank { "Guru Explorer" }.take(80)
            val safeHours = monthlyWorkHours.coerceIn(1L, 744L)
            val safeCurrency = if (currencyCode in listOf("INR", "USD", "EUR")) currencyCode else "INR"
            ref.update(
                mapOf(
                    "displayName" to safeName,
                    "monthlyWorkHours" to safeHours,
                    "currencyCode" to safeCurrency,
                    "onboardingCompleted" to onboardingCompleted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAllocations(
        necessitiesPct: Long,
        usefulPct: Long,
        wantsPct: Long,
        luxuryPct: Long,
        futurePct: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "allocationNecessitiesPct" to necessitiesPct.coerceIn(0L, 100L),
                    "allocationUsefulPct" to usefulPct.coerceIn(0L, 100L),
                    "allocationWantsPct" to wantsPct.coerceIn(0L, 100L),
                    "allocationLuxuryPct" to luxuryPct.coerceIn(0L, 100L),
                    "allocationFuturePct" to futurePct.coerceIn(0L, 100L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUncertaintySettings(
        emergencyTargetMonths: Long,
        hasHealthInsurance: Boolean,
        hasTermLifeInsurance: Boolean,
        hasDisabilityCover: Boolean,
        healthCoverAmount: Double,
        termCoverAmount: Double
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "emergencyTargetMonths" to emergencyTargetMonths.coerceIn(1L, 36L),
                    "hasHealthInsurance" to hasHealthInsurance,
                    "hasTermLifeInsurance" to hasTermLifeInsurance,
                    "hasDisabilityCover" to hasDisabilityCover,
                    "healthCoverAmount" to healthCoverAmount.coerceIn(0.0, 1_000_000_000.0),
                    "termCoverAmount" to termCoverAmount.coerceIn(0.0, 1_000_000_000.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateGamification(
        xp: Long,
        streakDays: Long,
        resistedImpulseCount: Long,
        unlockedBadges: List<String>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "xp" to xp.coerceIn(0L, 1_000_000L),
                    "streakDays" to streakDays.coerceIn(0L, 36_500L),
                    "resistedImpulseCount" to resistedImpulseCount.coerceIn(0L, 100_000L),
                    "unlockedBadges" to unlockedBadges.take(20),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCachedInsights(insights: DashboardInsights, stateHash: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "cachedInsightObservation" to insights.observation.take(600),
                    "cachedInsightRisk" to insights.riskAlert.take(600),
                    "cachedInsightOpportunity" to insights.opportunity.take(600),
                    "cachedInsightReminder" to insights.disciplineReminder.take(600),
                    "cachedInsightMotivation" to insights.motivationMessage.take(600),
                    "cachedInsightHash" to stateHash.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCachedSafetyPlan(plan: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "cachedSafetyPlan" to plan.take(1500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addCashFlowItem(
        title: String,
        group: CashFlowGroup,
        category: String,
        monthlyAmount: Double,
        balanceAmount: Double
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cash_flows"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("cash_flows").document()
            docPath = docRef.path
            val safeCategory = category.trim().ifBlank { "Other" }.take(40)
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { safeCategory }.take(80),
                "groupType" to group.name,
                "category" to safeCategory,
                "monthlyAmount" to monthlyAmount.coerceIn(0.0, 1_000_000_000.0),
                "balanceAmount" to balanceAmount.coerceIn(0.0, 10_000_000_000.0),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCashFlowItem(itemId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cash_flows/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Cash flow item ID must not be blank." }
            val docRef = userDoc(uid).collection("cash_flows").document(itemId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addExpense(
        title: String,
        bucket: AllocationBucket,
        amount: Double,
        note: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses"
        return try {
            val uid = requireUserId()
            require(amount > 0.0) { "Amount must be greater than zero." }
            val docRef = userDoc(uid).collection("expenses").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { bucket.label }.take(80),
                "bucket" to bucket.name,
                "amount" to amount.coerceIn(0.01, 1_000_000_000.0),
                "note" to note.trim().take(200),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(expenseId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            require(expenseId.isNotBlank()) { "Expense ID must not be blank." }
            val docRef = userDoc(uid).collection("expenses").document(expenseId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addFuturePurchase(
        title: String,
        cost: Double,
        savedAmount: Double,
        priority: PurchasePriority,
        targetDate: String,
        status: FuturePurchaseStatus,
        notes: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/future_purchases"
        return try {
            val uid = requireUserId()
            require(cost > 0.0) { "Cost must be greater than zero." }
            val docRef = userDoc(uid).collection("future_purchases").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "Planned Item" }.take(80),
                "cost" to cost.coerceIn(0.01, 1_000_000_000.0),
                "savedAmount" to savedAmount.coerceIn(0.0, 1_000_000_000.0),
                "priority" to priority.name,
                "targetDate" to targetDate.trim().ifBlank { "2027-06-01" }.take(30),
                "status" to status.name,
                "notes" to notes.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateFuturePurchase(item: FuturePurchaseItem): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/future_purchases/${item.id}"
        return try {
            val uid = requireUserId()
            require(item.id.isNotBlank()) { "Purchase ID must not be blank." }
            val docRef = userDoc(uid).collection("future_purchases").document(item.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to item.title.trim().ifBlank { "Planned Item" }.take(80),
                    "cost" to item.cost.coerceIn(0.01, 1_000_000_000.0),
                    "savedAmount" to item.savedAmount.coerceIn(0.0, 1_000_000_000.0),
                    "priority" to item.priority,
                    "targetDate" to item.targetDate.trim().ifBlank { "2027-06-01" }.take(30),
                    "status" to item.status,
                    "notes" to item.notes.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteFuturePurchase(purchaseId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/future_purchases/$purchaseId"
        return try {
            val uid = requireUserId()
            require(purchaseId.isNotBlank()) { "Purchase ID must not be blank." }
            val docRef = userDoc(uid).collection("future_purchases").document(purchaseId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addGoal(
        title: String,
        goalType: GoalType,
        targetAmount: Double,
        currentAmount: Double,
        targetYear: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/goals"
        return try {
            val uid = requireUserId()
            require(targetAmount > 0.0) { "Target amount must be greater than zero." }
            val docRef = userDoc(uid).collection("goals").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { goalType.label }.take(80),
                "goalType" to goalType.name,
                "targetAmount" to targetAmount.coerceIn(0.01, 10_000_000_000.0),
                "currentAmount" to currentAmount.coerceIn(0.0, 10_000_000_000.0),
                "targetYear" to targetYear.coerceIn(2025L, 2100L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateGoalProgress(goal: WealthGoal, newCurrentAmount: Double): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/goals/${goal.id}"
        return try {
            val uid = requireUserId()
            require(goal.id.isNotBlank()) { "Goal ID must not be blank." }
            val docRef = userDoc(uid).collection("goals").document(goal.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to goal.title.trim().ifBlank { "Wealth Goal" }.take(80),
                    "goalType" to goal.goalType,
                    "targetAmount" to goal.targetAmount.coerceIn(0.01, 10_000_000_000.0),
                    "currentAmount" to newCurrentAmount.coerceIn(0.0, 10_000_000_000.0),
                    "targetYear" to goal.targetYear.coerceIn(2025L, 2100L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteGoal(goalId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/goals/$goalId"
        return try {
            val uid = requireUserId()
            require(goalId.isNotBlank()) { "Goal ID must not be blank." }
            val docRef = userDoc(uid).collection("goals").document(goalId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun createPurchaseCheckId(): String {
        val uid = auth.currentUser?.uid ?: return ""
        return userDoc(uid).collection("purchase_checks").document().id
    }

    suspend fun addPurchaseCheck(
        itemName: String,
        cost: Double,
        hoursOfWork: Double,
        classification: PurchaseClassification,
        verdict: PurchaseVerdict,
        reasoning: String,
        outcome: PurchaseOutcome,
        checkId: String? = null
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/purchase_checks"
        return try {
            val uid = requireUserId()
            require(cost > 0.0) { "Cost must be greater than zero." }
            val collection = userDoc(uid).collection("purchase_checks")
            val docRef = if (!checkId.isNullOrBlank()) collection.document(checkId) else collection.document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "itemName" to itemName.trim().ifBlank { "Purchase" }.take(80),
                "cost" to cost.coerceIn(0.01, 1_000_000_000.0),
                "hoursOfWork" to hoursOfWork.coerceIn(0.0, 1_000_000.0),
                "classification" to classification.name,
                "verdict" to verdict.name,
                "reasoning" to reasoning.trim().ifBlank { "Evaluated by Budget Guru." }.take(1000),
                "outcome" to outcome.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePurchaseCheckOutcome(checkId: String, outcome: PurchaseOutcome): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/purchase_checks/$checkId"
        return try {
            val uid = requireUserId()
            require(checkId.isNotBlank()) { "Purchase check ID must not be blank." }
            val docRef = userDoc(uid).collection("purchase_checks").document(checkId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "outcome" to outcome.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
