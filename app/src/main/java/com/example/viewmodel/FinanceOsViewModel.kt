package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiConnectionException
import com.example.data.FinanceFirestoreRepository
import com.example.data.GeminiAiRepository
import com.example.data.UserAiKeyStore
import com.example.data.UserAiModelOption
import com.example.domain.FinanceCalculator
import com.example.model.AdvisoryProfileConfig
import com.example.model.AllocationBucket
import com.example.model.BudgetExpense
import com.example.model.CashFlowGroup
import com.example.model.CashFlowItem
import com.example.model.DashboardInsights
import com.example.model.DebtVsInvestComparison
import com.example.model.ExplainableAdvisoryReport
import com.example.model.FinanceDashboardMetrics
import com.example.model.FuturePurchaseItem
import com.example.model.FuturePurchaseStatus
import com.example.model.GoalType
import com.example.model.GuruBadge
import com.example.model.GuruLevel
import com.example.model.PurchaseAdviceResult
import com.example.model.PurchaseCheckRecord
import com.example.model.PurchaseClassification
import com.example.model.PurchaseOutcome
import com.example.model.PurchasePriority
import com.example.model.SurplusAllocationPlan
import com.example.model.UserFinanceProfile
import com.example.model.WealthGoal
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.max
import kotlin.math.roundToLong

private const val TAG = "FinanceOsVM"

sealed interface FinanceOsUiState {
    data object Loading : FinanceOsUiState
    data class Ready(
        val profile: UserFinanceProfile,
        val cashFlows: List<CashFlowItem>,
        val expenses: List<BudgetExpense>,
        val futurePurchases: List<FuturePurchaseItem>,
        val goals: List<WealthGoal>,
        val purchaseChecks: List<PurchaseCheckRecord>,
        val metrics: FinanceDashboardMetrics
    ) : FinanceOsUiState
    data class Error(val message: String) : FinanceOsUiState
}

sealed interface InsightsState {
    data object Idle : InsightsState
    data object Loading : InsightsState
    data class Success(val insights: DashboardInsights) : InsightsState
    data class Error(val message: String) : InsightsState
}

sealed interface SafetyPlanState {
    data object Idle : SafetyPlanState
    data object Loading : SafetyPlanState
    data class Success(val plan: String) : SafetyPlanState
    data class Error(val message: String) : SafetyPlanState
}

sealed interface PurchaseAdvisorState {
    data object Idle : PurchaseAdvisorState
    data object Evaluating : PurchaseAdvisorState
    data class ResultReady(
        val itemName: String,
        val cost: Double,
        val classification: PurchaseClassification,
        val advice: PurchaseAdviceResult,
        val checkRecordId: String?
    ) : PurchaseAdvisorState
    data class Error(val message: String) : PurchaseAdvisorState
}

data class PurchaseDraftState(
    val itemName: String = "",
    val costText: String = "",
    val classification: PurchaseClassification = PurchaseClassification.WANT,
    val improvesIncome: Boolean = false,
    val improvesProductivity: Boolean = false,
    val alignsWithGoals: Boolean = false,
    val canWait30Days: Boolean = true,
    val contextNote: String = ""
)

data class WealthDebtDraftState(
    val initialized: Boolean = false,
    val surplusInput: String = "",
    val assumedDebtAprInput: String = "18",
    val loanBalanceInput: String = "200000",
    val loanAprInput: String = "18",
    val monthlyEmiInput: String = "6000",
    val extraSurplusInput: String = "4000",
    val expectedReturnInput: String = "9"
) {
    fun signature(): String = listOf(
        surplusInput,
        assumedDebtAprInput,
        loanBalanceInput,
        loanAprInput,
        monthlyEmiInput,
        extraSurplusInput,
        expectedReturnInput
    ).joinToString("|")
}

sealed interface AdvisoryReportState {
    data object Idle : AdvisoryReportState
    data class Loading(val sourceTag: String) : AdvisoryReportState
    data class Success(
        val report: ExplainableAdvisoryReport,
        val sourceTag: String,
        val inputSignature: String = ""
    ) : AdvisoryReportState
    data class Error(val message: String) : AdvisoryReportState
}

data class GuruChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String
)

data class GuruChatUiState(
    val messages: List<GuruChatMessage> = listOf(
        GuruChatMessage(
            id = "welcome",
            isUser = false,
            text = "Namaste! I am your Budget Guru. Ask me before any purchase, share a financial goal, or tap a defense prompt below to build unstoppable money discipline."
        )
    ),
    val streamingReply: String? = null,
    val isStreaming: Boolean = false,
    val error: String? = null
)

data class AchievementEvent(
    val title: String,
    val subtitle: String,
    val xpGained: Long
)

sealed interface AiConnectionState {
    data object NotConfigured : AiConnectionState
    data class Connected(
        val modelOption: UserAiModelOption,
        val maskedKey: String,
        val latencyMs: Long
    ) : AiConnectionState
    data class Broken(
        val title: String,
        val guidance: String,
        val technicalDetail: String,
        val modelOption: UserAiModelOption,
        val maskedKey: String?
    ) : AiConnectionState
}

sealed interface AiVerificationUiState {
    data object Idle : AiVerificationUiState
    data object Verifying : AiVerificationUiState
    data class Verified(val modelOption: UserAiModelOption, val latencyMs: Long) : AiVerificationUiState
    data class Failed(val title: String, val guidance: String, val detail: String) : AiVerificationUiState
}

@OptIn(FlowPreview::class)
class FinanceOsViewModel(
    private val firestoreRepo: FinanceFirestoreRepository,
    private val aiRepo: GeminiAiRepository,
    private val keyStore: UserAiKeyStore,
    private val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private var lastAutoInsightHash: String? = null
    private var insightsJob: Job? = null
    private var pendingRetryAction: (() -> Unit)? = null
    private val gamificationMutex = Mutex()
    @Volatile
    private var profileInitialized = false
    private var highestKnownXp = 0L
    private var highestKnownStreak = 1L
    private var highestKnownResisted = 0L
    private var knownBadges: Set<String> = emptySet()
    private val rewardedReconsideredPurchaseIds = mutableSetOf<String>()

    val uiState: StateFlow<FinanceOsUiState> = combine(
        firestoreRepo.observeProfile(currentUserId),
        firestoreRepo.observeCashFlows(currentUserId),
        firestoreRepo.observeExpenses(currentUserId),
        firestoreRepo.observeFuturePurchases(currentUserId),
        firestoreRepo.observeGoals(currentUserId),
        firestoreRepo.observePurchaseChecks(currentUserId)
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val rawProfile = values[0] as? UserFinanceProfile
        if (rawProfile != null && rawProfile.id.isNotBlank()) {
            profileInitialized = true
        }
        val profile = rawProfile ?: UserFinanceProfile(
            userId = currentUserId,
            displayName = initialDisplayName
        )
        @Suppress("UNCHECKED_CAST")
        val cashFlows = values[1] as List<CashFlowItem>
        @Suppress("UNCHECKED_CAST")
        val expenses = values[2] as List<BudgetExpense>
        @Suppress("UNCHECKED_CAST")
        val futurePurchases = values[3] as List<FuturePurchaseItem>
        @Suppress("UNCHECKED_CAST")
        val goals = values[4] as List<WealthGoal>
        @Suppress("UNCHECKED_CAST")
        val checks = values[5] as List<PurchaseCheckRecord>

        val metrics = FinanceCalculator.computeMetrics(
            profile = profile,
            cashFlows = cashFlows,
            expenses = expenses,
            futurePurchases = futurePurchases,
            goals = goals,
            purchaseChecks = checks
        )

        FinanceOsUiState.Ready(
            profile = profile,
            cashFlows = cashFlows,
            expenses = expenses,
            futurePurchases = futurePurchases,
            goals = goals,
            purchaseChecks = checks,
            metrics = metrics
        ) as FinanceOsUiState
    }
        .flowOn(Dispatchers.Default)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.e(TAG, "Error observing finance OS streams", rootError)
            emit(FinanceOsUiState.Error(rootError.localizedMessage ?: "Failed to load your financial data."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Lazily,
            initialValue = FinanceOsUiState.Loading
        )

    private val _insightsState = MutableStateFlow<InsightsState>(InsightsState.Idle)
    val insightsState: StateFlow<InsightsState> = _insightsState.asStateFlow()

    private val _safetyPlanState = MutableStateFlow<SafetyPlanState>(SafetyPlanState.Idle)
    val safetyPlanState: StateFlow<SafetyPlanState> = _safetyPlanState.asStateFlow()

    private val _advisorState = MutableStateFlow<PurchaseAdvisorState>(PurchaseAdvisorState.Idle)
    val advisorState: StateFlow<PurchaseAdvisorState> = _advisorState.asStateFlow()

    private val _purchaseDraft = MutableStateFlow(PurchaseDraftState())
    val purchaseDraft: StateFlow<PurchaseDraftState> = _purchaseDraft.asStateFlow()

    private val _wealthDebtDraft = MutableStateFlow(WealthDebtDraftState())
    val wealthDebtDraft: StateFlow<WealthDebtDraftState> = _wealthDebtDraft.asStateFlow()

    private val _advisoryConfig = MutableStateFlow(AdvisoryProfileConfig())
    val advisoryConfig: StateFlow<AdvisoryProfileConfig> = _advisoryConfig.asStateFlow()

    private val _advisoryReportState = MutableStateFlow<AdvisoryReportState>(AdvisoryReportState.Idle)
    val advisoryReportState: StateFlow<AdvisoryReportState> = _advisoryReportState.asStateFlow()

    private val _guruChatState = MutableStateFlow(GuruChatUiState())
    val guruChatState: StateFlow<GuruChatUiState> = _guruChatState.asStateFlow()

    private val _guruChatInput = MutableStateFlow("")
    val guruChatInput: StateFlow<String> = _guruChatInput.asStateFlow()

    private val _achievement = MutableStateFlow<AchievementEvent?>(null)
    val achievement: StateFlow<AchievementEvent?> = _achievement.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _aiConnectionState = MutableStateFlow<AiConnectionState>(loadInitialAiConnectionState())
    val aiConnectionState: StateFlow<AiConnectionState> = _aiConnectionState.asStateFlow()

    private val _showAiSetupDialog = MutableStateFlow(!keyStore.hasApiKey(currentUserId))
    val showAiSetupDialog: StateFlow<Boolean> = _showAiSetupDialog.asStateFlow()

    private val _aiVerificationState = MutableStateFlow<AiVerificationUiState>(AiVerificationUiState.Idle)
    val aiVerificationState: StateFlow<AiVerificationUiState> = _aiVerificationState.asStateFlow()

    private fun loadInitialAiConnectionState(): AiConnectionState {
        val masked = keyStore.getMaskedApiKey(currentUserId)
        val model = keyStore.getModelOption(currentUserId)
        val latency = keyStore.getLastVerifiedLatencyMs(currentUserId)
        return if (!masked.isNullOrBlank()) {
            AiConnectionState.Connected(model, masked, latency)
        } else {
            AiConnectionState.NotConfigured
        }
    }

    init {
        viewModelScope.launch {
            val initResult = firestoreRepo.ensureProfileInitialized(initialDisplayName)
            if (initResult.isSuccess) {
                profileInitialized = true
            } else {
                Log.w(TAG, "Profile init returned failure: ${initResult.exceptionOrNull()?.message}")
            }
        }
        viewModelScope.launch {
            uiState
                .filterIsInstance<FinanceOsUiState.Ready>()
                .debounce(1800L)
                .collect { ready ->
                    seedWealthDebtDraftIfNeeded(ready.metrics)
                    syncInsightsAndSafetyFromCache(ready.profile, ready.metrics, ready.goals)
                }
        }
    }

    fun retryProfileInitialization() {
        viewModelScope.launch {
            val res = firestoreRepo.ensureProfileInitialized(initialDisplayName)
            res.onSuccess {
                profileInitialized = true
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Still unable to reach cloud profile."
            }
        }
    }

    private fun seedWealthDebtDraftIfNeeded(metrics: FinanceDashboardMetrics) {
        if (_wealthDebtDraft.value.initialized) return
        _wealthDebtDraft.value = buildDraftFromMetrics(metrics)
    }

    fun syncWealthDebtDraftFromMetrics() {
        val ready = uiState.value as? FinanceOsUiState.Ready ?: return
        _wealthDebtDraft.value = buildDraftFromMetrics(ready.metrics)
    }

    private fun buildDraftFromMetrics(metrics: FinanceDashboardMetrics): WealthDebtDraftState {
        val defaultSurplus = max(0.0, metrics.disposableIncome).roundToLong().toString()
        val defaultBal = if (metrics.totalLiabilities > 0.0) metrics.totalLiabilities.roundToLong() else 200000L
        val defaultEmi = if (metrics.totalDebtCommitments > 0.0) metrics.totalDebtCommitments.roundToLong() else 6000L
        val defaultExtra = if (metrics.disposableIncome > 0.0) {
            (metrics.disposableIncome * 0.4).roundToLong().coerceAtLeast(1000L)
        } else {
            4000L
        }
        return WealthDebtDraftState(
            initialized = true,
            surplusInput = defaultSurplus,
            assumedDebtAprInput = _wealthDebtDraft.value.assumedDebtAprInput,
            loanBalanceInput = defaultBal.toString(),
            loanAprInput = _wealthDebtDraft.value.loanAprInput,
            monthlyEmiInput = defaultEmi.toString(),
            extraSurplusInput = defaultExtra.toString(),
            expectedReturnInput = _wealthDebtDraft.value.expectedReturnInput
        )
    }

    fun updateWealthDebtDraft(transform: (WealthDebtDraftState) -> WealthDebtDraftState) {
        _wealthDebtDraft.value = transform(_wealthDebtDraft.value).copy(initialized = true)
    }

    fun updatePurchaseDraft(transform: (PurchaseDraftState) -> PurchaseDraftState) {
        _purchaseDraft.value = transform(_purchaseDraft.value)
    }

    fun updateGuruChatInput(text: String) {
        _guruChatInput.value = text
    }

    fun dismissAchievement() {
        _achievement.value = null
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun openAiSetupDialog() {
        _aiVerificationState.value = AiVerificationUiState.Idle
        _showAiSetupDialog.value = true
    }

    fun dismissAiSetupDialog() {
        _showAiSetupDialog.value = false
        _aiVerificationState.value = AiVerificationUiState.Idle
    }

    fun verifyAndAttachUserAiKey(rawKey: String, modelOption: UserAiModelOption) {
        if (_aiVerificationState.value is AiVerificationUiState.Verifying) return
        viewModelScope.launch {
            _aiVerificationState.value = AiVerificationUiState.Verifying
            val result = aiRepo.verifyAndAttachKey(rawKey, modelOption)
            result.onSuccess { verified ->
                val masked = keyStore.getMaskedApiKey(currentUserId).orEmpty()
                _aiConnectionState.value = AiConnectionState.Connected(
                    modelOption = verified.modelOption,
                    maskedKey = masked,
                    latencyMs = verified.latencyMs
                )
                _aiVerificationState.value = AiVerificationUiState.Verified(
                    modelOption = verified.modelOption,
                    latencyMs = verified.latencyMs
                )
                _showAiSetupDialog.value = false
                _snackbarMessage.value = "Personal AI attached (${verified.modelOption.displayName}, ${verified.latencyMs}ms)!"

                val toRetry = pendingRetryAction
                pendingRetryAction = null
                if (toRetry != null) {
                    toRetry()
                } else {
                    val ready = uiState.value as? FinanceOsUiState.Ready
                    if (ready != null &&
                        ready.profile.cachedInsightObservation.isBlank() &&
                        ready.metrics.totalIncome > 0.0 &&
                        _insightsState.value !is InsightsState.Success
                    ) {
                        refreshDashboardInsightsInternal(ready.profile, ready.metrics, ready.goals)
                    }
                }
            }.onFailure { err ->
                val aiErr = err as? AiConnectionException
                val title = aiErr?.userTitle ?: "Could Not Attach AI Key"
                val guidance = aiErr?.userGuidance ?: "Double-check your key from Google AI Studio and try again."
                val detail = err.localizedMessage ?: "Verification failed."
                _aiVerificationState.value = AiVerificationUiState.Failed(
                    title = title,
                    guidance = guidance,
                    detail = detail
                )
            }
        }
    }

    fun verifyAndAttachSavedKey(modelOption: UserAiModelOption) {
        val savedKey = keyStore.getApiKey(currentUserId)?.takeIf { it.isNotBlank() }
        if (savedKey == null) {
            _aiVerificationState.value = AiVerificationUiState.Failed(
                title = "No Saved Key Found",
                guidance = "Paste your personal API key from Google AI Studio in Step 3.",
                detail = "Device storage has no saved API key for this account."
            )
            return
        }
        verifyAndAttachUserAiKey(savedKey, modelOption)
    }

    fun switchAiModel(modelOption: UserAiModelOption) {
        if (!keyStore.hasApiKey(currentUserId)) {
            openAiSetupDialog()
            return
        }
        keyStore.updateModelOnly(currentUserId, modelOption)
        val masked = keyStore.getMaskedApiKey(currentUserId).orEmpty()
        _aiConnectionState.value = AiConnectionState.Connected(
            modelOption = modelOption,
            maskedKey = masked,
            latencyMs = keyStore.getLastVerifiedLatencyMs(currentUserId)
        )
        _snackbarMessage.value = "Switched AI model to ${modelOption.displayName}"
    }

    fun disconnectUserAiKey() {
        keyStore.clearCredentials(currentUserId)
        pendingRetryAction = null
        _aiConnectionState.value = AiConnectionState.NotConfigured
        _aiVerificationState.value = AiVerificationUiState.Idle
        _snackbarMessage.value = "Personal AI key removed from this device."
    }

    private fun handleAiFailure(err: Throwable, retryAction: () -> Unit): String {
        val aiErr = err as? AiConnectionException
        if (aiErr != null && aiErr.requiresReattachSetup) {
            pendingRetryAction = retryAction
            _aiConnectionState.value = AiConnectionState.Broken(
                title = aiErr.userTitle,
                guidance = aiErr.userGuidance,
                technicalDetail = aiErr.localizedMessage ?: "AI connection interrupted.",
                modelOption = keyStore.getModelOption(currentUserId),
                maskedKey = keyStore.getMaskedApiKey(currentUserId)
            )
            _aiVerificationState.value = AiVerificationUiState.Idle
            _showAiSetupDialog.value = true
            return "${aiErr.userTitle}: ${aiErr.userGuidance}"
        }
        return err.localizedMessage ?: "Unable to reach Google AI right now."
    }

    private fun syncInsightsAndSafetyFromCache(
        profile: UserFinanceProfile,
        metrics: FinanceDashboardMetrics,
        goals: List<WealthGoal>
    ) {
        if (profile.cachedSafetyPlan.isNotBlank() && _safetyPlanState.value is SafetyPlanState.Idle) {
            _safetyPlanState.value = SafetyPlanState.Success(profile.cachedSafetyPlan)
        }

        val hasCachedInsights = profile.cachedInsightObservation.isNotBlank()
        if (hasCachedInsights && _insightsState.value is InsightsState.Idle) {
            _insightsState.value = InsightsState.Success(
                DashboardInsights(
                    observation = profile.cachedInsightObservation,
                    riskAlert = profile.cachedInsightRisk,
                    opportunity = profile.cachedInsightOpportunity,
                    disciplineReminder = profile.cachedInsightReminder,
                    motivationMessage = profile.cachedInsightMotivation
                )
            )
            lastAutoInsightHash = metrics.stateHash
        } else if (
            !hasCachedInsights &&
            metrics.totalIncome > 0.0 &&
            _insightsState.value is InsightsState.Idle &&
            keyStore.hasApiKey(currentUserId) &&
            _aiConnectionState.value is AiConnectionState.Connected
        ) {
            val coreCashFlowKey = "${metrics.totalIncome.toLong()}_${metrics.totalCommitments.toLong()}_${metrics.totalMonthlySavings.toLong()}_${metrics.totalMonthlyInvestments.toLong()}"
            if (lastAutoInsightHash != coreCashFlowKey) {
                lastAutoInsightHash = coreCashFlowKey
                refreshDashboardInsightsInternal(profile, metrics, goals)
            }
        }
    }

    private suspend fun ensureProfileExists() {
        if (profileInitialized) return
        val ready = uiState.value as? FinanceOsUiState.Ready
        if (ready != null && ready.profile.id.isNotBlank()) {
            profileInitialized = true
            return
        }
        firestoreRepo.ensureProfileInitialized(initialDisplayName).onSuccess {
            profileInitialized = true
        }
    }

    fun refreshDashboardInsights() {
        if (_insightsState.value is InsightsState.Loading) return
        val ready = uiState.value as? FinanceOsUiState.Ready ?: return
        refreshDashboardInsightsInternal(ready.profile, ready.metrics, ready.goals)
    }

    private fun refreshDashboardInsightsInternal(
        profile: UserFinanceProfile,
        metrics: FinanceDashboardMetrics,
        goals: List<WealthGoal>
    ) {
        insightsJob?.cancel()
        insightsJob = viewModelScope.launch {
            _insightsState.value = InsightsState.Loading
            val res = aiRepo.generateDashboardInsights(profile, metrics, goals)
            res.onSuccess { insights ->
                _insightsState.value = InsightsState.Success(insights)
                ensureProfileExists()
                firestoreRepo.saveCachedInsights(insights, metrics.stateHash)
            }.onFailure { err ->
                val message = handleAiFailure(err) { refreshDashboardInsights() }
                _insightsState.value = InsightsState.Error(message)
            }
        }
    }

    fun generateSafetyPlan() {
        if (_safetyPlanState.value is SafetyPlanState.Loading) return
        val ready = uiState.value as? FinanceOsUiState.Ready ?: return
        viewModelScope.launch {
            _safetyPlanState.value = SafetyPlanState.Loading
            ensureProfileExists()
            val res = aiRepo.generateSafetyActionPlan(ready.profile, ready.metrics)
            res.onSuccess { plan ->
                _safetyPlanState.value = SafetyPlanState.Success(plan)
                firestoreRepo.saveCachedSafetyPlan(plan)
                awardXpAndEvaluateBadges(xpDelta = 15L, reason = "Safety plan generated")
            }.onFailure { err ->
                val message = handleAiFailure(err) { generateSafetyPlan() }
                _safetyPlanState.value = SafetyPlanState.Error(message)
            }
        }
    }

    fun completeGuidedSetup(
        salaryMonthly: Double,
        otherIncomeMonthly: Double,
        fixedExpensesMonthly: Double,
        debtEmiMonthly: Double,
        debtBalance: Double,
        monthlySavings: Double,
        emergencyFundBalance: Double,
        monthlyInvestments: Double,
        investmentPortfolioBalance: Double,
        workHoursPerMonth: Long,
        currencyCode: String
    ) {
        val ready = uiState.value as? FinanceOsUiState.Ready
        val existingCashFlows = ready?.cashFlows.orEmpty()
        val preservedDisplayName = ready?.profile?.displayName
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: initialDisplayName

        // Optimistically update Wealth & Debt simulator immediately
        val projectedDisposable = (salaryMonthly + otherIncomeMonthly) -
            (fixedExpensesMonthly + debtEmiMonthly + monthlySavings + monthlyInvestments)
        _wealthDebtDraft.value = _wealthDebtDraft.value.copy(
            initialized = true,
            surplusInput = max(0.0, projectedDisposable).roundToLong().toString(),
            loanBalanceInput = (if (debtBalance > 0.0) debtBalance.roundToLong() else 200000L).toString(),
            monthlyEmiInput = (if (debtEmiMonthly > 0.0) debtEmiMonthly.roundToLong() else 6000L).toString(),
            extraSurplusInput = (if (projectedDisposable > 0.0) (projectedDisposable * 0.4).roundToLong().coerceAtLeast(1000L) else 4000L).toString()
        )

        val newItems = buildList {
            if (salaryMonthly > 0.0) {
                add(FinanceFirestoreRepository.NewCashFlowPayload("Monthly Salary", CashFlowGroup.INCOME, "Salary", salaryMonthly, 0.0))
            }
            if (otherIncomeMonthly > 0.0) {
                add(FinanceFirestoreRepository.NewCashFlowPayload("Side / Freelance Income", CashFlowGroup.INCOME, "Freelance", otherIncomeMonthly, 0.0))
            }
            if (fixedExpensesMonthly > 0.0) {
                add(FinanceFirestoreRepository.NewCashFlowPayload("Core Fixed Commitments", CashFlowGroup.COMMITMENT_FIXED, "Rent & Bills", fixedExpensesMonthly, 0.0))
            }
            if (debtEmiMonthly > 0.0 || debtBalance > 0.0) {
                add(FinanceFirestoreRepository.NewCashFlowPayload("Loans & Credit EMIs", CashFlowGroup.COMMITMENT_DEBT, "Loans", debtEmiMonthly, debtBalance))
            }
            if (monthlySavings > 0.0 || emergencyFundBalance > 0.0) {
                add(FinanceFirestoreRepository.NewCashFlowPayload("Emergency Fund", CashFlowGroup.SAVINGS, "Emergency Fund", monthlySavings, emergencyFundBalance))
            }
            if (monthlyInvestments > 0.0 || investmentPortfolioBalance > 0.0) {
                add(FinanceFirestoreRepository.NewCashFlowPayload("Wealth Portfolio (MF / Equity)", CashFlowGroup.INVESTMENT, "Mutual Funds", monthlyInvestments, investmentPortfolioBalance))
            }
        }

        val isFirstOnboarding = ready?.profile?.onboardingCompleted != true
        viewModelScope.launch {
            ensureProfileExists()
            if (isFirstOnboarding) {
                awardXpAndEvaluateBadges(xpDelta = 60L, reason = "5-Step Money OS Setup Complete!")
            } else {
                _snackbarMessage.value = "Money OS cash flows updated!"
            }
            val batchRes = firestoreRepo.replaceAllCashFlowsAndUpdateProfile(
                existingIds = existingCashFlows.map { it.id },
                newItems = newItems,
                displayName = preservedDisplayName,
                monthlyWorkHours = workHoursPerMonth,
                currencyCode = currencyCode,
                onboardingCompleted = true
            )
            batchRes.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Could not save setup changes. Please check your connection."
            }
        }
    }

    fun addCashFlowItem(
        title: String,
        group: CashFlowGroup,
        category: String,
        monthlyAmount: Double,
        balanceAmount: Double
    ) {
        viewModelScope.launch {
            awardXpAndEvaluateBadges(xpDelta = 15L, reason = "${group.label} updated")
            firestoreRepo.addCashFlowItem(title, group, category, monthlyAmount, balanceAmount).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to save item."
            }
        }
    }

    fun deleteCashFlowItem(itemId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteCashFlowItem(itemId).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to remove item."
            }
        }
    }

    fun addExpense(title: String, bucket: AllocationBucket, amount: Double, note: String) {
        viewModelScope.launch {
            awardXpAndEvaluateBadges(xpDelta = 10L, reason = "Expense tracked mindfully")
            firestoreRepo.addExpense(title, bucket, amount, note).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to log expense."
            }
        }
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteExpense(expenseId).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to delete expense."
            }
        }
    }

    fun updateAllocations(
        necessitiesPct: Long,
        usefulPct: Long,
        wantsPct: Long,
        luxuryPct: Long,
        futurePct: Long
    ) {
        val current = (uiState.value as? FinanceOsUiState.Ready)?.profile
        val changed = current == null ||
            current.allocationNecessitiesPct != necessitiesPct ||
            current.allocationUsefulPct != usefulPct ||
            current.allocationWantsPct != wantsPct ||
            current.allocationLuxuryPct != luxuryPct ||
            current.allocationFuturePct != futurePct
        viewModelScope.launch {
            ensureProfileExists()
            if (changed) {
                awardXpAndEvaluateBadges(xpDelta = 15L, reason = "Allocation percentages saved")
            } else {
                _snackbarMessage.value = "Allocation percentages confirmed."
            }
            firestoreRepo.updateAllocations(
                necessitiesPct, usefulPct, wantsPct, luxuryPct, futurePct
            ).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to update allocations."
            }
        }
    }

    fun addFuturePurchase(
        title: String,
        cost: Double,
        savedAmount: Double,
        priority: PurchasePriority,
        targetDate: String,
        notes: String
    ) {
        viewModelScope.launch {
            awardXpAndEvaluateBadges(xpDelta = 15L, reason = "Planned future purchase")
            firestoreRepo.addFuturePurchase(
                title = title,
                cost = cost,
                savedAmount = savedAmount,
                priority = priority,
                targetDate = targetDate,
                status = FuturePurchaseStatus.SAVING,
                notes = notes
            ).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to add future purchase."
            }
        }
    }

    fun fundFuturePurchase(item: FuturePurchaseItem, addAmount: Double) {
        if (addAmount <= 0.0) return
        val newSaved = (item.savedAmount + addAmount).coerceAtMost(item.cost)
        if (newSaved <= item.savedAmount + 0.001) {
            _snackbarMessage.value = "${item.title} is already 100% funded!"
            return
        }
        viewModelScope.launch {
            val updated = item.copy(savedAmount = newSaved)
            awardXpAndEvaluateBadges(xpDelta = 20L, reason = "Saved toward ${item.title}")
            firestoreRepo.updateFuturePurchase(updated).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to add savings."
            }
        }
    }

    fun updateFuturePurchaseStatus(item: FuturePurchaseItem, newStatus: FuturePurchaseStatus) {
        if (item.statusEnum() == newStatus) return
        viewModelScope.launch {
            val updated = item.copy(status = newStatus.name)
            when (newStatus) {
                FuturePurchaseStatus.RECONSIDERED -> {
                    val firstTimeForItem = item.id.isNotBlank() && rewardedReconsideredPurchaseIds.add(item.id)
                    if (firstTimeForItem) {
                        awardXpAndEvaluateBadges(
                            xpDelta = 35L,
                            resistedDelta = 1L,
                            reason = "Reconsidered ${item.title}!"
                        )
                    } else {
                        _snackbarMessage.value = "${item.title} marked as Reconsidered."
                    }
                }
                FuturePurchaseStatus.COOLING -> {
                    _snackbarMessage.value = "${item.title} moved to 30-day cooling period."
                }
                FuturePurchaseStatus.BOUGHT -> {
                    _snackbarMessage.value = "${item.title} marked as Bought."
                }
                FuturePurchaseStatus.SAVING -> {
                    _snackbarMessage.value = "${item.title} moved back to Saving."
                }
            }
            firestoreRepo.updateFuturePurchase(updated).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to update purchase."
            }
        }
    }

    fun removeFuturePurchase(purchaseId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteFuturePurchase(purchaseId).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to remove item."
            }
        }
    }

    fun addGoal(
        title: String,
        goalType: GoalType,
        targetAmount: Double,
        currentAmount: Double,
        targetYear: Long
    ) {
        viewModelScope.launch {
            awardXpAndEvaluateBadges(xpDelta = 20L, reason = "Wealth goal created")
            firestoreRepo.addGoal(title, goalType, targetAmount, currentAmount, targetYear).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to add goal."
            }
        }
    }

    fun contributeToGoal(goal: WealthGoal, addAmount: Double) {
        if (addAmount <= 0.0) return
        val maxAllowed = (goal.targetAmount * 2.0).coerceAtMost(10_000_000_000.0)
        val newAmount = (goal.currentAmount + addAmount).coerceAtMost(maxAllowed)
        if (newAmount <= goal.currentAmount + 0.001) {
            _snackbarMessage.value = "${goal.title} is already at its tracking cap."
            return
        }
        viewModelScope.launch {
            awardXpAndEvaluateBadges(xpDelta = 25L, reason = "Funded ${goal.title}")
            firestoreRepo.updateGoalProgress(goal, newAmount).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to update goal."
            }
        }
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteGoal(goalId).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to delete goal."
            }
        }
    }

    fun evaluatePurchase(
        itemName: String,
        cost: Double,
        classification: PurchaseClassification,
        improvesIncome: Boolean,
        improvesProductivity: Boolean,
        alignsWithGoals: Boolean,
        canWait30Days: Boolean,
        contextNote: String
    ) {
        if (_advisorState.value is PurchaseAdvisorState.Evaluating) return
        val ready = uiState.value as? FinanceOsUiState.Ready ?: return
        val safeName = itemName.trim().ifBlank { "Planned Item" }
        val hours = FinanceCalculator.hoursOfWorkRequired(cost, ready.metrics.hourlyEarnings)
        viewModelScope.launch {
            _advisorState.value = PurchaseAdvisorState.Evaluating
            val res = aiRepo.evaluatePurchase(
                itemName = safeName,
                cost = cost,
                classification = classification,
                improvesIncome = improvesIncome,
                improvesProductivity = improvesProductivity,
                alignsWithGoals = alignsWithGoals,
                canWait30Days = canWait30Days,
                contextNote = contextNote,
                hoursOfWork = hours,
                profile = ready.profile,
                metrics = ready.metrics
            )
            res.onSuccess { advice ->
                val summary = "${advice.verdict.emoji} ${advice.headline} — ${advice.costVsValue}"
                val checkId = firestoreRepo.createPurchaseCheckId().ifBlank { null }
                _advisorState.value = PurchaseAdvisorState.ResultReady(
                    itemName = safeName,
                    cost = cost,
                    classification = classification,
                    advice = advice,
                    checkRecordId = checkId
                )
                viewModelScope.launch {
                    firestoreRepo.addPurchaseCheck(
                        itemName = safeName,
                        cost = cost,
                        hoursOfWork = hours,
                        classification = classification,
                        verdict = advice.verdict,
                        reasoning = summary,
                        outcome = PurchaseOutcome.PENDING,
                        checkId = checkId
                    ).onFailure { err ->
                        Log.w(TAG, "Background purchase check log failed: ${err.message}")
                    }
                }
            }.onFailure { err ->
                val message = handleAiFailure(err) {
                    evaluatePurchase(
                        itemName = safeName,
                        cost = cost,
                        classification = classification,
                        improvesIncome = improvesIncome,
                        improvesProductivity = improvesProductivity,
                        alignsWithGoals = alignsWithGoals,
                        canWait30Days = canWait30Days,
                        contextNote = contextNote
                    )
                }
                _advisorState.value = PurchaseAdvisorState.Error(message)
            }
        }
    }

    fun resetPurchaseAdvisor() {
        _advisorState.value = PurchaseAdvisorState.Idle
    }

    fun actOnAdvisedPurchase(outcome: PurchaseOutcome) {
        val result = _advisorState.value as? PurchaseAdvisorState.ResultReady ?: return
        val itemName = result.itemName.ifBlank { "Planned Item" }
        val cost = result.cost
        val checkId = result.checkRecordId
        val classification = result.classification

        // Immediately transition UI & award feedback; persist to Firestore in background
        _purchaseDraft.value = PurchaseDraftState()
        _advisorState.value = PurchaseAdvisorState.Idle

        viewModelScope.launch {
            when (outcome) {
                PurchaseOutcome.RESISTED -> {
                    awardXpAndEvaluateBadges(
                        xpDelta = 45L,
                        resistedDelta = 1L,
                        reason = "Resisted impulse: $itemName!"
                    )
                }
                PurchaseOutcome.SAVED_LATER -> {
                    awardXpAndEvaluateBadges(xpDelta = 25L, reason = "Moved $itemName to Future Purchases")
                }
                PurchaseOutcome.BOUGHT -> {
                    _snackbarMessage.value = "Recorded purchase of $itemName in monthly expenses."
                }
                PurchaseOutcome.PENDING -> Unit
            }

            if (!checkId.isNullOrBlank()) {
                firestoreRepo.updatePurchaseCheckOutcome(checkId, outcome).onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Failed to update decision log."
                }
            }
            if (outcome == PurchaseOutcome.SAVED_LATER && cost > 0.0) {
                firestoreRepo.addFuturePurchase(
                    title = itemName,
                    cost = cost,
                    savedAmount = 0.0,
                    priority = PurchasePriority.MEDIUM,
                    targetDate = "2027-06-01",
                    status = FuturePurchaseStatus.COOLING,
                    notes = "Moved from AI Purchase Advisor for 30-day cooling period"
                ).onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Failed to move item to Future Purchases."
                }
            } else if (outcome == PurchaseOutcome.BOUGHT && cost > 0.0) {
                val bucket = when (classification) {
                    PurchaseClassification.NEED -> AllocationBucket.NECESSITIES
                    PurchaseClassification.USEFUL -> AllocationBucket.USEFUL
                    PurchaseClassification.WANT -> AllocationBucket.WANTS
                    PurchaseClassification.LUXURY -> AllocationBucket.LUXURY
                }
                firestoreRepo.addExpense(
                    title = itemName,
                    bucket = bucket,
                    amount = cost,
                    note = "Logged from AI Purchase Advisor"
                ).onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Failed to record expense."
                }
            }
        }
    }

    fun updateUncertaintySettings(
        emergencyTargetMonths: Long,
        hasHealthInsurance: Boolean,
        hasTermLifeInsurance: Boolean,
        hasDisabilityCover: Boolean,
        healthCoverAmount: Double,
        termCoverAmount: Double
    ) {
        val current = (uiState.value as? FinanceOsUiState.Ready)?.profile
        val changed = current == null ||
            current.emergencyTargetMonths != emergencyTargetMonths ||
            current.hasHealthInsurance != hasHealthInsurance ||
            current.hasTermLifeInsurance != hasTermLifeInsurance ||
            current.hasDisabilityCover != hasDisabilityCover ||
            current.healthCoverAmount != healthCoverAmount ||
            current.termCoverAmount != termCoverAmount
        viewModelScope.launch {
            ensureProfileExists()
            if (changed) {
                awardXpAndEvaluateBadges(xpDelta = 20L, reason = "Uncertainty safety profile updated")
            } else {
                _snackbarMessage.value = "Safety profile confirmed."
            }
            firestoreRepo.updateUncertaintySettings(
                emergencyTargetMonths = emergencyTargetMonths,
                hasHealthInsurance = hasHealthInsurance,
                hasTermLifeInsurance = hasTermLifeInsurance,
                hasDisabilityCover = hasDisabilityCover,
                healthCoverAmount = healthCoverAmount,
                termCoverAmount = termCoverAmount
            ).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to update safety profile."
            }
        }
    }

    fun updateCurrencyAndHours(displayName: String, monthlyWorkHours: Long, currencyCode: String) {
        val ready = uiState.value as? FinanceOsUiState.Ready ?: return
        _snackbarMessage.value = "Settings saved."
        viewModelScope.launch {
            ensureProfileExists()
            firestoreRepo.updateProfileSettings(
                displayName = displayName,
                monthlyWorkHours = monthlyWorkHours,
                currencyCode = currencyCode,
                onboardingCompleted = ready.profile.onboardingCompleted
            ).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to update settings."
            }
        }
    }

    fun checkInDailyStreak() {
        viewModelScope.launch {
            awardXpAndEvaluateBadges(
                xpDelta = 15L,
                streakDelta = 1L,
                reason = "Daily financial discipline check-in!"
            )
        }
    }

    fun updateAdvisoryConfig(config: AdvisoryProfileConfig) {
        _advisoryConfig.value = config
    }

    fun clearAdvisoryReport() {
        _advisoryReportState.value = AdvisoryReportState.Idle
    }

    fun explainSurplusPlanWithAi(plan: SurplusAllocationPlan, assumedDebtApr: Double) {
        if (_advisoryReportState.value is AdvisoryReportState.Loading) return
        val ready = uiState.value as? FinanceOsUiState.Ready ?: return
        val snapshotSignature = _wealthDebtDraft.value.signature()
        viewModelScope.launch {
            _advisoryReportState.value = AdvisoryReportState.Loading("surplus")
            val res = aiRepo.explainSurplusAllocationWithAi(
                profile = ready.profile,
                metrics = ready.metrics,
                config = _advisoryConfig.value,
                plan = plan,
                assumedDebtApr = assumedDebtApr
            )
            res.onSuccess { report ->
                _advisoryReportState.value = AdvisoryReportState.Success(report, "surplus", snapshotSignature)
                awardXpAndEvaluateBadges(xpDelta = 15L, reason = "Surplus strategy reviewed")
            }.onFailure { err ->
                val message = handleAiFailure(err) { explainSurplusPlanWithAi(plan, assumedDebtApr) }
                _advisoryReportState.value = AdvisoryReportState.Error(message)
            }
        }
    }

    fun explainDebtVsInvestWithAi(comparison: DebtVsInvestComparison) {
        if (_advisoryReportState.value is AdvisoryReportState.Loading) return
        val ready = uiState.value as? FinanceOsUiState.Ready ?: return
        val snapshotSignature = _wealthDebtDraft.value.signature()
        viewModelScope.launch {
            _advisoryReportState.value = AdvisoryReportState.Loading("debt_vs_invest")
            val res = aiRepo.explainDebtVsInvestmentWithAi(
                profile = ready.profile,
                config = _advisoryConfig.value,
                comparison = comparison
            )
            res.onSuccess { report ->
                _advisoryReportState.value = AdvisoryReportState.Success(report, "debt_vs_invest", snapshotSignature)
                awardXpAndEvaluateBadges(xpDelta = 15L, reason = "Debt vs. Invest trade-offs analyzed")
            }.onFailure { err ->
                val message = handleAiFailure(err) { explainDebtVsInvestWithAi(comparison) }
                _advisoryReportState.value = AdvisoryReportState.Error(message)
            }
        }
    }

    fun sendGuruMessage(prompt: String, appendUserBubble: Boolean = true) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty() || _guruChatState.value.isStreaming) return
        val ready = uiState.value as? FinanceOsUiState.Ready ?: return

        val existingMessages = _guruChatState.value.messages
        val shouldAppendUser = appendUserBubble &&
            !(existingMessages.lastOrNull()?.isUser == true && existingMessages.lastOrNull()?.text == trimmed)
        val updatedMessages = if (shouldAppendUser) {
            existingMessages + GuruChatMessage(id = "u_${System.currentTimeMillis()}", isUser = true, text = trimmed)
        } else {
            existingMessages
        }
        val priorHistory = existingMessages
            .filter { it.id != "welcome" }
            .dropLast(if (!shouldAppendUser && existingMessages.lastOrNull()?.isUser == true) 1 else 0)
            .map { (if (it.isUser) "user" else "model") to it.text }
        _guruChatState.value = _guruChatState.value.copy(
            messages = updatedMessages,
            streamingReply = "",
            isStreaming = true,
            error = null
        )

        viewModelScope.launch {
            var latestReply = ""
            try {
                aiRepo.streamGuruChat(
                    userMessage = trimmed,
                    historyPairs = priorHistory,
                    profile = ready.profile,
                    metrics = ready.metrics
                ).collect { accumulated ->
                    latestReply = accumulated
                    _guruChatState.value = _guruChatState.value.copy(streamingReply = accumulated)
                }
                val modelMsg = GuruChatMessage(
                    id = "m_${System.currentTimeMillis()}",
                    isUser = false,
                    text = latestReply
                )
                _guruChatState.value = _guruChatState.value.copy(
                    messages = _guruChatState.value.messages + modelMsg,
                    streamingReply = null,
                    isStreaming = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Guru chat streaming failed: ${e.message}")
                val message = handleAiFailure(e) { sendGuruMessage(trimmed, appendUserBubble = false) }
                _guruChatState.value = _guruChatState.value.copy(
                    streamingReply = null,
                    isStreaming = false,
                    error = message
                )
            }
        }
    }

    private suspend fun awardXpAndEvaluateBadges(
        xpDelta: Long,
        streakDelta: Long = 0L,
        resistedDelta: Long = 0L,
        reason: String
    ) {
        var targetXp = 0L
        var targetStreak = 1L
        var targetResisted = 0L
        var targetBadges: List<String> = emptyList()

        gamificationMutex.withLock {
            val ready = uiState.value as? FinanceOsUiState.Ready ?: return
            val baseProfile = ready.profile
            val effectiveXp = max(baseProfile.xp, highestKnownXp)
            val effectiveStreak = max(baseProfile.streakDays, highestKnownStreak)
            val effectiveResisted = max(baseProfile.resistedImpulseCount, highestKnownResisted)
            val effectiveBadges = (baseProfile.unlockedBadges + knownBadges).distinct()

            val oldLevel = GuruLevel.forXp(effectiveXp)
            val newXp = (effectiveXp + xpDelta).coerceAtMost(1_000_000L)
            val newStreak = (effectiveStreak + streakDelta).coerceAtMost(36_500L)
            val newResisted = (effectiveResisted + resistedDelta).coerceAtMost(100_000L)

            val updatedProfile = baseProfile.copy(
                xp = newXp,
                streakDays = newStreak,
                resistedImpulseCount = newResisted,
                unlockedBadges = effectiveBadges
            )
            val evaluatedBadges = FinanceCalculator.evaluateUnlockedBadges(
                profile = updatedProfile,
                metrics = ready.metrics,
                goals = ready.goals
            )
            val newlyUnlocked = evaluatedBadges.filterNot { it in effectiveBadges }

            highestKnownXp = newXp
            highestKnownStreak = newStreak
            highestKnownResisted = newResisted
            knownBadges = evaluatedBadges.toSet()

            targetXp = newXp
            targetStreak = newStreak
            targetResisted = newResisted
            targetBadges = evaluatedBadges

            val newLevel = GuruLevel.forXp(newXp)
            when {
                newLevel.levelNumber > oldLevel.levelNumber -> {
                    _achievement.value = AchievementEvent(
                        title = "Level ${newLevel.levelNumber}: ${newLevel.title}!",
                        subtitle = newLevel.description,
                        xpGained = xpDelta
                    )
                }
                newlyUnlocked.isNotEmpty() -> {
                    val badge = GuruBadge.entries.firstOrNull { it.id == newlyUnlocked.first() }
                    if (badge != null) {
                        _achievement.value = AchievementEvent(
                            title = "Badge Unlocked: ${badge.title}",
                            subtitle = badge.subtitle,
                            xpGained = xpDelta
                        )
                    } else {
                        _snackbarMessage.value = "$reason (+$xpDelta XP)"
                    }
                }
                else -> {
                    _snackbarMessage.value = "$reason (+$xpDelta XP)"
                }
            }
        }

        // Persist gamification updates asynchronously without stalling UI transitions
        viewModelScope.launch {
            ensureProfileExists()
            firestoreRepo.updateGamification(
                xp = targetXp,
                streakDays = targetStreak,
                resistedImpulseCount = targetResisted,
                unlockedBadges = targetBadges
            ).onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Failed to save XP progress."
            }
        }
    }
}
