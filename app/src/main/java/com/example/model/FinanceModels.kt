package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

val DECIMAL_INPUT_REGEX = Regex("^\\d*\\.?\\d*$")
val INTEGER_INPUT_REGEX = Regex("^\\d*$")

enum class CashFlowGroup(val label: String) {
    INCOME("Income"),
    COMMITMENT_FIXED("Fixed Expense"),
    COMMITMENT_DEBT("Debt"),
    SAVINGS("Savings"),
    INVESTMENT("Investments");

    companion object {
        fun fromRaw(raw: String): CashFlowGroup =
            entries.firstOrNull { it.name == raw } ?: INCOME
    }
}

enum class AllocationBucket(val label: String, val examples: String) {
    NECESSITIES("Necessities", "Groceries, Transport, Medical, Repairs"),
    USEFUL("Useful", "Courses, Books, Productivity, Skills"),
    WANTS("Wants", "Entertainment, Dining Out, Hobbies"),
    LUXURY("Luxury", "Premium Gadgets, Vacations, Luxury");

    companion object {
        fun fromRaw(raw: String): AllocationBucket =
            entries.firstOrNull { it.name == raw } ?: NECESSITIES
    }
}

enum class PurchasePriority(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low");

    companion object {
        fun fromRaw(raw: String): PurchasePriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class FuturePurchaseStatus(val label: String) {
    SAVING("Saving"),
    COOLING("Cooling Off"),
    BOUGHT("Bought"),
    RECONSIDERED("Reconsidered");

    companion object {
        fun fromRaw(raw: String): FuturePurchaseStatus =
            entries.firstOrNull { it.name == raw } ?: SAVING
    }
}

enum class GoalType(val label: String) {
    HOUSE("House"),
    CAR("Car"),
    TRAVEL("Travel"),
    STARTUP("Startup"),
    RETIREMENT("Retirement"),
    CUSTOM("Custom");

    companion object {
        fun fromRaw(raw: String): GoalType =
            entries.firstOrNull { it.name == raw } ?: CUSTOM
    }
}

enum class PurchaseClassification(val label: String) {
    NEED("Need"),
    USEFUL("Useful"),
    WANT("Want"),
    LUXURY("Luxury");

    companion object {
        fun fromRaw(raw: String): PurchaseClassification =
            entries.firstOrNull { it.name == raw } ?: WANT
    }
}

enum class PurchaseVerdict(val label: String, val emoji: String) {
    BUY_NOW("Buy Now", "✅"),
    DELAY("Delay 30 Days", "⏳"),
    SAVE_FIRST("Save First", "💰"),
    AVOID("Avoid Impulse", "❌");

    companion object {
        fun fromRaw(raw: String): PurchaseVerdict =
            entries.firstOrNull { it.name == raw } ?: DELAY
    }
}

enum class PurchaseOutcome(val label: String) {
    PENDING("Deciding"),
    RESISTED("Resisted"),
    SAVED_LATER("Saved for Later"),
    BOUGHT("Bought");

    companion object {
        fun fromRaw(raw: String): PurchaseOutcome =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class UserFinanceProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Guru Explorer",
    val monthlyWorkHours: Long = 160L,
    val currencyCode: String = "INR",
    val emergencyTargetMonths: Long = 6L,
    val hasHealthInsurance: Boolean = false,
    val hasTermLifeInsurance: Boolean = false,
    val hasDisabilityCover: Boolean = false,
    val healthCoverAmount: Double = 0.0,
    val termCoverAmount: Double = 0.0,
    val xp: Long = 0L,
    val streakDays: Long = 1L,
    val resistedImpulseCount: Long = 0L,
    val unlockedBadges: List<String> = emptyList(),
    val onboardingCompleted: Boolean = false,
    val allocationNecessitiesPct: Long = 40L,
    val allocationUsefulPct: Long = 20L,
    val allocationWantsPct: Long = 15L,
    val allocationLuxuryPct: Long = 10L,
    val allocationFuturePct: Long = 15L,
    val cachedInsightObservation: String = "",
    val cachedInsightRisk: String = "",
    val cachedInsightOpportunity: String = "",
    val cachedInsightReminder: String = "",
    val cachedInsightMotivation: String = "",
    val cachedInsightHash: String = "",
    val cachedSafetyPlan: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CashFlowItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val groupType: String = CashFlowGroup.INCOME.name,
    val category: String = "Salary",
    val monthlyAmount: Double = 0.0,
    val balanceAmount: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun group(): CashFlowGroup = CashFlowGroup.fromRaw(groupType)
}

@Keep
@IgnoreExtraProperties
data class BudgetExpense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val bucket: String = AllocationBucket.NECESSITIES.name,
    val amount: Double = 0.0,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun bucketEnum(): AllocationBucket = AllocationBucket.fromRaw(bucket)
}

@Keep
@IgnoreExtraProperties
data class FuturePurchaseItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val cost: Double = 0.0,
    val savedAmount: Double = 0.0,
    val priority: String = PurchasePriority.MEDIUM.name,
    val targetDate: String = "2027-06-01",
    val status: String = FuturePurchaseStatus.SAVING.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun priorityEnum(): PurchasePriority = PurchasePriority.fromRaw(priority)
    fun statusEnum(): FuturePurchaseStatus = FuturePurchaseStatus.fromRaw(status)
    val progressFraction: Float
        get() = if (cost <= 0.0) 0f else (savedAmount / cost).toFloat().coerceIn(0f, 1f)
}

@Keep
@IgnoreExtraProperties
data class WealthGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val goalType: String = GoalType.HOUSE.name,
    val targetAmount: Double = 0.0,
    val currentAmount: Double = 0.0,
    val targetYear: Long = 2030L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun goalTypeEnum(): GoalType = GoalType.fromRaw(goalType)
    val progressFraction: Float
        get() = if (targetAmount <= 0.0) 0f else (currentAmount / targetAmount).toFloat().coerceIn(0f, 1f)
}

@Keep
@IgnoreExtraProperties
data class PurchaseCheckRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemName: String = "",
    val cost: Double = 0.0,
    val hoursOfWork: Double = 0.0,
    val classification: String = PurchaseClassification.WANT.name,
    val verdict: String = PurchaseVerdict.DELAY.name,
    val reasoning: String = "",
    val outcome: String = PurchaseOutcome.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun verdictEnum(): PurchaseVerdict = PurchaseVerdict.fromRaw(verdict)
    fun outcomeEnum(): PurchaseOutcome = PurchaseOutcome.fromRaw(outcome)
}

enum class GuruLevel(
    val levelNumber: Int,
    val title: String,
    val minXp: Long,
    val description: String
) {
    BEGINNER(1, "Beginner", 0L, "Mapping income & commitments"),
    SAVER(2, "Saver", 100L, "Building an emergency cushion"),
    PLANNER(3, "Planner", 250L, "Allocating every rupee with purpose"),
    INVESTOR(4, "Investor", 450L, "Compounding monthly investments"),
    WEALTH_BUILDER(5, "Wealth Builder", 700L, "Resisting impulse & growing assets"),
    FINANCIAL_ARCHITECT(6, "Financial Architect", 1000L, "Fortified against uncertainty"),
    FINANCIAL_FREEDOM(7, "Financial Freedom", 1400L, "Master of wealth & discipline");

    companion object {
        fun forXp(xp: Long): GuruLevel =
            entries.lastOrNull { xp >= it.minXp } ?: BEGINNER
    }
}

enum class GuruBadge(
    val id: String,
    val title: String,
    val subtitle: String
) {
    FIRST_STEP("FIRST_STEP", "Cash Flow Mapper", "Completed the 5-step money OS"),
    POSITIVE_FLOW("POSITIVE_FLOW", "Surplus Creator", "Achieved positive disposable income"),
    EMERGENCY_SHIELD("EMERGENCY_SHIELD", "Safety Shield", "Built 3+ months emergency runway"),
    IMPULSE_SLAYER("IMPULSE_SLAYER", "Impulse Slayer", "Resisted your first impulse buy"),
    DISCIPLINE_PRO("DISCIPLINE_PRO", "Zen Spender", "Reached 75+ Discipline Score"),
    GOAL_GETTER("GOAL_GETTER", "Dream Architect", "Active long-term wealth goal"),
    STREAK_WEEK("STREAK_WEEK", "7-Day Focus", "Maintained a 7-day money streak"),
    INVESTOR_MIND("INVESTOR_MIND", "Compounding Ally", "Allocated 15%+ of income to investments")
}

data class DashboardInsights(
    val observation: String = "",
    val riskAlert: String = "",
    val opportunity: String = "",
    val disciplineReminder: String = "",
    val motivationMessage: String = ""
)

data class PurchaseAdviceResult(
    val verdict: PurchaseVerdict,
    val headline: String,
    val costVsValue: String,
    val fomoTrapAnalysis: String,
    val coolingPeriodAdvice: String,
    val goalImpact: String,
    val hoursOfWork: Double,
    val realityCheck: String = "",
    val opportunityCost: String = ""
)

data class UncertaintyScenarioStatus(
    val title: String,
    val readinessPct: Int,
    val statusLabel: String,
    val detail: String
)

data class FinanceDashboardMetrics(
    val totalIncome: Double = 0.0,
    val totalFixedCommitments: Double = 0.0,
    val totalDebtCommitments: Double = 0.0,
    val totalCommitments: Double = 0.0,
    val totalMonthlySavings: Double = 0.0,
    val totalMonthlyInvestments: Double = 0.0,
    val disposableIncome: Double = 0.0,
    val totalAssets: Double = 0.0,
    val totalLiabilities: Double = 0.0,
    val netWorth: Double = 0.0,
    val hourlyEarnings: Double = 0.0,
    val emergencyFundBalance: Double = 0.0,
    val emergencyCoverageMonths: Double = 0.0,
    val readinessScore: Int = 0,
    val scenarioStatuses: List<UncertaintyScenarioStatus> = emptyList(),
    val disciplineScore: Int = 0,
    val budgetComplianceScore: Int = 0,
    val savingConsistencyScore: Int = 0,
    val investmentConsistencyScore: Int = 0,
    val impulseAvoidanceScore: Int = 0,
    val level: GuruLevel = GuruLevel.BEGINNER,
    val nextLevelXp: Long = 100L,
    val levelProgress: Float = 0f,
    val bucketTargets: Map<AllocationBucket, Double> = emptyMap(),
    val bucketSpent: Map<AllocationBucket, Double> = emptyMap(),
    val futureBucketTarget: Double = 0.0,
    val stateHash: String = ""
)

private val usdNumberFormat = object : ThreadLocal<NumberFormat>() {
    override fun initialValue(): NumberFormat = NumberFormat.getNumberInstance(Locale.US)
}

private val eurNumberFormat = object : ThreadLocal<NumberFormat>() {
    override fun initialValue(): NumberFormat = NumberFormat.getNumberInstance(Locale.GERMANY)
}

private val inrNumberFormat = object : ThreadLocal<NumberFormat>() {
    override fun initialValue(): NumberFormat = NumberFormat.getNumberInstance(Locale("en", "IN"))
}

fun formatCurrency(amount: Double, currencyCode: String = "INR"): String {
    val safeAmount = if (amount.isFinite()) amount else 0.0
    val rounded = abs(safeAmount).roundToLong()
    val negative = safeAmount < 0.0 && rounded > 0L
    val formatter = when (currencyCode) {
        "USD" -> usdNumberFormat.get()!!
        "EUR" -> eurNumberFormat.get()!!
        else -> inrNumberFormat.get()!!
    }
    val prefix = when (currencyCode) {
        "USD" -> "$"
        "EUR" -> "€"
        else -> "₹"
    }
    val formatted = prefix + formatter.format(rounded)
    return if (negative) "-$formatted" else formatted
}
