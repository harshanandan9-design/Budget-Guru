package com.example.model

enum class RiskTolerance(
    val label: String,
    val summary: String,
    val equityGuidance: String
) {
    CONSERVATIVE(
        label = "Conservative",
        summary = "Capital preservation first; minimal volatility tolerance.",
        equityGuidance = "Favor liquid reserves, high-grade fixed income, and debt reduction before equity risk."
    ),
    MODERATE(
        label = "Moderate",
        summary = "Balanced safety cushion with steady, measured growth.",
        equityGuidance = "Keep strong emergency reserves and diversify gradually across broad low-cost assets."
    ),
    BALANCED(
        label = "Balanced",
        summary = "Equal focus on stability and long-term compounding.",
        equityGuidance = "Pair multi-year diversified growth assets with a solid debt-free & cash buffer."
    ),
    GROWTH_ORIENTED(
        label = "Growth-Oriented",
        summary = "Long time horizon; comfortable riding market cycles.",
        equityGuidance = "Prioritize broad diversification across time horizons; avoid single-asset concentration."
    ),
    AGGRESSIVE(
        label = "Aggressive",
        summary = "Maximum long-term growth focus while keeping downside guardrails.",
        equityGuidance = "Even with high risk capacity, maintain emergency reserves, zero borrowed investing, and diversification."
    )
}

enum class IncomeStability(val label: String, val extraEmergencyMonths: Long) {
    STABLE("Stable Salaried", 0L),
    MODERATE("Mixed / Commission", 2L),
    VARIABLE("Freelance / Business", 4L)
}

data class AdvisoryProfileConfig(
    val riskTolerance: RiskTolerance = RiskTolerance.BALANCED,
    val incomeStability: IncomeStability = IncomeStability.STABLE,
    val dependentsCount: Int = 0,
    val hasHighJobSecurity: Boolean = true,
    val understoodAssetPurpose: Boolean = false,
    val understoodReturnSource: Boolean = false,
    val understoodDownsideRisk: Boolean = false,
    val understoodWorstCase: Boolean = false
) {
    val understandingChecksCount: Int
        get() = listOf(
            understoodAssetPurpose,
            understoodReturnSource,
            understoodDownsideRisk,
            understoodWorstCase
        ).count { it }
}

data class HierarchyPriorityStatus(
    val priorityNumber: Int,
    val title: String,
    val subtitle: String,
    val statusLabel: String,
    val isHealthy: Boolean,
    val progressFraction: Float,
    val actionHint: String
)

data class SurplusAllocationPlan(
    val surplusAmount: Double,
    val debtReductionPct: Int,
    val emergencyFundPct: Int,
    val goalSavingsPct: Int,
    val investmentsPct: Int,
    val debtReductionAmount: Double,
    val emergencyFundAmount: Double,
    val goalSavingsAmount: Double,
    val investmentsAmount: Double,
    val primaryFocusReason: String
)

data class DebtVsInvestComparison(
    val loanBalance: Double,
    val loanAprPct: Double,
    val monthlyEmi: Double,
    val extraMonthlySurplus: Double,
    val expectedAnnualReturnPct: Double,
    val baselineMonthsToPayoff: Int,
    val acceleratedMonthsToPayoff: Int,
    val monthsSaved: Int,
    val baselineTotalInterest: Double,
    val acceleratedTotalInterest: Double,
    val guaranteedInterestSaved: Double,
    val projectedInvestmentValue: Double,
    val projectedInvestmentGain: Double,
    val netOptionABenefitOverB: Double,
    val emiCoversMonthlyInterest: Boolean,
    val recommendedLean: String,
    val disclaimer: String = "This is a comparison scenario only. Actual returns and risks may vary."
)

data class InvestmentReadinessBreakdown(
    val overallScore: Int,
    val emergencyFundScore: Int,
    val debtLevelScore: Int,
    val cashFlowScore: Int,
    val goalClarityScore: Int,
    val riskUnderstandingScore: Int,
    val verdictLabel: String,
    val nextBestStep: String
)

data class ExplainableAdvisoryReport(
    val headline: String,
    val whyGenerated: String,
    val benefits: String,
    val risks: String,
    val assumptions: String,
    val alternatives: String,
    val longTermGoalImpact: String,
    val educationalTakeaway: String
)

data class EducationLesson(
    val id: String,
    val title: String,
    val tag: String,
    val corePrinciple: String,
    val actionableRule: String,
    val commonMistake: String,
    val guruPrompt: String
)
