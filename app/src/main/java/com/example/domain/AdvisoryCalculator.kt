package com.example.domain

import com.example.model.AdvisoryProfileConfig
import com.example.model.AllocationBucket
import com.example.model.DebtVsInvestComparison
import com.example.model.EducationLesson
import com.example.model.ExplainableAdvisoryReport
import com.example.model.FinanceDashboardMetrics
import com.example.model.HierarchyPriorityStatus
import com.example.model.InvestmentReadinessBreakdown
import com.example.model.RiskTolerance
import com.example.model.SurplusAllocationPlan
import com.example.model.UserFinanceProfile
import com.example.model.WealthGoal
import com.example.model.formatCurrency
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object AdvisoryCalculator {

    fun recommendedEmergencyMonths(
        baseTargetMonths: Long,
        config: AdvisoryProfileConfig
    ): Long {
        val stabilityExtra = config.incomeStability.extraEmergencyMonths
        val dependentsExtra = config.dependentsCount.coerceIn(0, 4).toLong()
        val jobSecurityExtra = if (config.hasHighJobSecurity) 0L else 2L
        val riskAdjustment = when (config.riskTolerance) {
            RiskTolerance.CONSERVATIVE -> 2L
            RiskTolerance.MODERATE -> 1L
            else -> 0L
        }
        return max(baseTargetMonths, 3L + stabilityExtra + dependentsExtra + jobSecurityExtra + riskAdjustment)
            .coerceIn(3L, 24L)
    }

    fun evaluateHierarchy(
        profile: UserFinanceProfile,
        metrics: FinanceDashboardMetrics,
        goals: List<WealthGoal>,
        config: AdvisoryProfileConfig,
        debtAprPct: Double = 14.0
    ): List<HierarchyPriorityStatus> {
        val c = profile.currencyCode
        val recommendedMonths = recommendedEmergencyMonths(profile.emergencyTargetMonths, config)

        // Priority 1: Essential Living Expenses (Fixed commitments + Necessities allocation vs Income)
        val essentialsNeeded = metrics.totalFixedCommitments +
            max(
                metrics.bucketTargets[AllocationBucket.NECESSITIES] ?: 0.0,
                metrics.bucketSpent[AllocationBucket.NECESSITIES] ?: 0.0
            )
        val p1Healthy = metrics.totalIncome > 0.0 && metrics.totalIncome >= (essentialsNeeded + metrics.totalDebtCommitments)
        val p1Progress = if (metrics.totalIncome <= 0.0) 0f
        else min(1f, (metrics.totalIncome / max(1.0, essentialsNeeded + metrics.totalDebtCommitments)).toFloat())

        // Priority 2: Emergency Fund
        val p2Ratio = min(1f, (metrics.emergencyCoverageMonths / recommendedMonths.toDouble()).toFloat())
        val p2Healthy = metrics.emergencyCoverageMonths >= recommendedMonths.toDouble()

        // Priority 3: High-Interest Debt
        val debtToIncome = if (metrics.totalIncome > 0.0) metrics.totalDebtCommitments / metrics.totalIncome else 0.0
        val hasDebt = metrics.totalLiabilities > 0.0 || metrics.totalDebtCommitments > 0.0
        val p3Healthy = !hasDebt || (metrics.totalIncome > 0.0 && debtToIncome <= 0.15 && debtAprPct < 10.0)
        val p3Progress = when {
            !hasDebt -> 1f
            metrics.totalIncome <= 0.0 -> 0.2f
            debtAprPct >= 14.0 -> (1.0 - min(0.85, debtToIncome * 2.0)).toFloat().coerceIn(0.15f, 0.8f)
            else -> (1.0 - min(0.65, debtToIncome * 1.5)).toFloat().coerceIn(0.25f, 0.9f)
        }

        // Priority 4: Goal-Based Savings
        val hasGoals = goals.isNotEmpty()
        val avgGoalProgress = if (goals.isEmpty()) 0f else goals.map { it.progressFraction }.average().toFloat()
        val p4Healthy = hasGoals && (metrics.totalMonthlySavings > 0.0 || avgGoalProgress >= 0.25f)

        // Priority 5: Long-Term Investing
        val investRate = if (metrics.totalIncome > 0.0) metrics.totalMonthlyInvestments / metrics.totalIncome else 0.0
        val foundationSolid = p1Healthy && metrics.emergencyCoverageMonths >= 3.0
        val p5Healthy = foundationSolid && investRate >= 0.10 && config.understandingChecksCount >= 3

        return listOf(
            HierarchyPriorityStatus(
                priorityNumber = 1,
                title = "Essential Living Expenses",
                subtitle = "Housing, utilities, groceries, healthcare & core bills",
                statusLabel = when {
                    metrics.totalIncome <= 0.0 -> "Setup Required"
                    p1Healthy -> "Covered"
                    else -> "Cash Flow Tight"
                },
                isHealthy = p1Healthy,
                progressFraction = p1Progress,
                actionHint = if (p1Healthy) {
                    "Core essentials (${formatCurrency(essentialsNeeded, c)}/mo) are safely covered by monthly income."
                } else {
                    "Ensure monthly income covers core bills and minimum debt obligations before discretionary or investment outflows."
                }
            ),
            HierarchyPriorityStatus(
                priorityNumber = 2,
                title = "Emergency Fund Reserve",
                subtitle = "Target ${recommendedMonths} mos (${config.incomeStability.label}, ${config.dependentsCount} dependents)",
                statusLabel = if (p2Healthy) "Fortified" else "${String.format(Locale.US, "%.1f", metrics.emergencyCoverageMonths)}/${recommendedMonths}m",
                isHealthy = p2Healthy,
                progressFraction = p2Ratio,
                actionHint = if (p2Healthy) {
                    "Your ${formatCurrency(metrics.emergencyFundBalance, c)} reserve meets your personalized ${recommendedMonths}-month buffer."
                } else {
                    "Prioritize liquid emergency reserves before taking aggressive investment risk."
                }
            ),
            HierarchyPriorityStatus(
                priorityNumber = 3,
                title = "High-Interest Debt",
                subtitle = if (hasDebt) "Balance ${formatCurrency(metrics.totalLiabilities, c)} • EMI ${formatCurrency(metrics.totalDebtCommitments, c)}/mo"
                else "No active debt liabilities logged",
                statusLabel = when {
                    !hasDebt -> "Debt-Free"
                    debtAprPct >= 12.0 -> "High Priority"
                    p3Healthy -> "Manageable"
                    else -> "Paydown Focus"
                },
                isHealthy = p3Healthy,
                progressFraction = p3Progress,
                actionHint = if (!hasDebt) {
                    "Zero debt drag lets more of your surplus compound cleanly toward wealth goals."
                } else {
                    "Compare your loan APR against realistic expected returns using the Debt vs. Investment Analyzer before deploying extra cash."
                }
            ),
            HierarchyPriorityStatus(
                priorityNumber = 4,
                title = "Goal-Based Savings",
                subtitle = if (hasGoals) "${goals.size} active goal(s) • Avg ${(avgGoalProgress * 100).roundToInt()}% funded"
                else "Home, Education, Retirement, Business or Travel goals",
                statusLabel = if (p4Healthy) "On Track" else if (hasGoals) "Needs Funding" else "Add Goals",
                isHealthy = p4Healthy,
                progressFraction = if (hasGoals) max(0.15f, avgGoalProgress) else 0.1f,
                actionHint = if (hasGoals) {
                    "Keep timeline-based savings separated by goal urgency so short-term goals avoid market volatility."
                } else {
                    "Define at least one concrete goal with a target amount and year on the Dashboard."
                }
            ),
            HierarchyPriorityStatus(
                priorityNumber = 5,
                title = "Long-Term Investing",
                subtitle = "Diversified, risk-aligned compounding (${config.riskTolerance.label})",
                statusLabel = when {
                    !foundationSolid -> "Stabilize 1–2 First"
                    p5Healthy -> "Active & Aligned"
                    else -> "Build Understanding"
                },
                isHealthy = p5Healthy,
                progressFraction = if (!foundationSolid) 0.15f else min(1f, (investRate / 0.20).toFloat().coerceAtLeast(0.25f)),
                actionHint = if (!foundationSolid) {
                    "Protect downside first: cover essentials and build at least 3 months of emergency buffer before scaling investments."
                } else if (config.understandingChecksCount < 3) {
                    "Complete the 'Understand Before Investing' check below before committing capital to unfamiliar assets."
                } else {
                    config.riskTolerance.equityGuidance
                }
            )
        )
    }

    fun computeSurplusAllocation(
        surplusAmount: Double,
        metrics: FinanceDashboardMetrics,
        goals: List<WealthGoal>,
        config: AdvisoryProfileConfig,
        debtAprPct: Double = 14.0,
        baseEmergencyTargetMonths: Long = 6L
    ): SurplusAllocationPlan {
        val safeSurplus = max(0.0, surplusAmount)
        val recommendedMonths = recommendedEmergencyMonths(baseEmergencyTargetMonths, config)
        val hasDebt = metrics.totalLiabilities > 0.0 || metrics.totalDebtCommitments > 0.0
        val runwayRatio = min(1.0, metrics.emergencyCoverageMonths / recommendedMonths.toDouble())
        val hasHighCostDebt = hasDebt && debtAprPct >= 10.0
        val hasUnfundedGoals = goals.any { it.progressFraction < 1f } || goals.isEmpty()

        var debtWeight = when {
            !hasDebt -> 0.0
            debtAprPct >= 16.0 -> 50.0
            debtAprPct >= 10.0 -> 35.0
            else -> 15.0
        }
        var emergencyWeight = when {
            runwayRatio < 0.40 -> 50.0
            runwayRatio < 0.75 -> 35.0
            runwayRatio < 1.0 -> 20.0
            else -> 5.0
        }
        var goalWeight = when {
            hasUnfundedGoals && runwayRatio >= 0.40 -> 25.0
            hasUnfundedGoals -> 15.0
            else -> 10.0
        }
        var investWeight = when (config.riskTolerance) {
            RiskTolerance.CONSERVATIVE -> 10.0
            RiskTolerance.MODERATE -> 20.0
            RiskTolerance.BALANCED -> 30.0
            RiskTolerance.GROWTH_ORIENTED -> 40.0
            RiskTolerance.AGGRESSIVE -> 45.0
        }

        // Enforce Decision Hierarchy guardrails: never overweight investing while emergency < 3 mos, high-APR debt >= 14%, or low understanding
        if (metrics.emergencyCoverageMonths < 3.0) {
            investWeight = min(investWeight, 10.0)
        }
        if (hasHighCostDebt && debtAprPct >= 14.0) {
            investWeight = min(investWeight, 15.0)
        }
        if (config.understandingChecksCount < 3) {
            investWeight = min(investWeight, 10.0)
        }

        val totalWeight = max(1.0, debtWeight + emergencyWeight + goalWeight + investWeight)
        val rawWeights = doubleArrayOf(debtWeight, emergencyWeight, goalWeight, investWeight)
        val pcts = IntArray(4) { ((rawWeights[it] / totalWeight) * 100.0).roundToInt().coerceIn(0, 100) }

        // Guarantee exact sum = 100 with non-negative percentages under all combinations
        var diff = 100 - pcts.sum()
        while (diff != 0) {
            val idx = if (diff > 0) {
                pcts.indices.maxByOrNull { rawWeights[it] } ?: 0
            } else {
                pcts.indices.filter { pcts[it] > 0 }.maxByOrNull { pcts[it] } ?: 0
            }
            pcts[idx] = (pcts[idx] + if (diff > 0) 1 else -1).coerceIn(0, 100)
            diff = 100 - pcts.sum()
        }

        val debtPct = pcts[0]
        val emergencyPct = pcts[1]
        val goalPct = pcts[2]
        val investPct = pcts[3]

        val reason = when {
            metrics.emergencyCoverageMonths < 3.0 ->
                "Priority 2 First: Your emergency runway (${String.format(Locale.US, "%.1f", metrics.emergencyCoverageMonths)}m) is below 3 months, so cash reserves take top priority."
            hasHighCostDebt ->
                "Priority 3 Shield: With debt around ${String.format(Locale.US, "%.1f", debtAprPct)}% APR, reducing expensive interest delivers a guaranteed risk-free return."
            config.understandingChecksCount < 3 ->
                "Learn Before Investing: Complete at least 3 of 4 Understanding Checks under Ready & Learn before scaling investment exposure."
            runwayRatio < 1.0 ->
                "Balanced Buffer & Growth: Continuing toward your ${recommendedMonths}-month safety target while funding goals and diversified long-term assets."
            else ->
                "Foundation Solid: Emergency target and debt guardrails are healthy, shifting surplus toward goals and ${config.riskTolerance.label} long-term investing."
        }

        return SurplusAllocationPlan(
            surplusAmount = safeSurplus,
            debtReductionPct = debtPct,
            emergencyFundPct = emergencyPct,
            goalSavingsPct = goalPct,
            investmentsPct = investPct,
            debtReductionAmount = safeSurplus * debtPct / 100.0,
            emergencyFundAmount = safeSurplus * emergencyPct / 100.0,
            goalSavingsAmount = safeSurplus * goalPct / 100.0,
            investmentsAmount = safeSurplus * investPct / 100.0,
            primaryFocusReason = reason
        )
    }

    fun compareDebtVsInvestment(
        loanBalance: Double,
        loanAprPct: Double,
        monthlyEmi: Double,
        extraMonthlySurplus: Double,
        expectedAnnualReturnPct: Double
    ): DebtVsInvestComparison {
        val safeBalance = max(0.0, loanBalance)
        val safeApr = loanAprPct.coerceIn(0.0, 60.0)
        val safeEmi = max(0.0, monthlyEmi)
        val safeExtra = max(0.0, extraMonthlySurplus)
        val safeReturn = expectedAnnualReturnPct.coerceIn(0.0, 35.0)

        if (safeBalance <= 0.0) {
            val monthlyInvestRateZeroDebt = (safeReturn / 100.0) / 12.0
            var projectedVal = 0.0
            for (m in 1..12) {
                projectedVal = (projectedVal + safeExtra) * (1.0 + monthlyInvestRateZeroDebt)
            }
            val projectedGain = max(0.0, projectedVal - safeExtra * 12.0)
            return DebtVsInvestComparison(
                loanBalance = 0.0,
                loanAprPct = safeApr,
                monthlyEmi = safeEmi,
                extraMonthlySurplus = safeExtra,
                expectedAnnualReturnPct = safeReturn,
                baselineMonthsToPayoff = 0,
                acceleratedMonthsToPayoff = 0,
                monthsSaved = 0,
                baselineTotalInterest = 0.0,
                acceleratedTotalInterest = 0.0,
                guaranteedInterestSaved = 0.0,
                projectedInvestmentValue = projectedVal,
                projectedInvestmentGain = projectedGain,
                netOptionABenefitOverB = -projectedGain,
                emiCoversMonthlyInterest = true,
                recommendedLean = "You have zero debt balance entered—surplus cash can focus on Emergency Reserves, Goals, and Diversified Long-Term Investing."
            )
        }

        val monthlyDebtRate = (safeApr / 100.0) / 12.0
        val firstMonthInterest = safeBalance * monthlyDebtRate
        val emiCoversInterest = safeApr == 0.0 || safeEmi > firstMonthInterest + 0.01
        val accelCoversInterest = safeApr == 0.0 || (safeEmi + safeExtra) > firstMonthInterest + 0.01

        fun simulateAmortizingPayoff(monthlyPayment: Double, maxMonths: Int = 600): Pair<Int, Double> {
            if (monthlyPayment <= 0.0) return maxMonths to (safeBalance * monthlyDebtRate * min(maxMonths, 60))
            var bal = safeBalance
            var totalInt = 0.0
            var months = 0
            while (bal > 0.01 && months < maxMonths) {
                val interest = bal * monthlyDebtRate
                val payment = min(bal + interest, monthlyPayment)
                totalInt += interest
                bal = (bal + interest) - payment
                months++
            }
            return months to totalInt
        }

        val (accelMonths, accelInterest) = if (accelCoversInterest) {
            simulateAmortizingPayoff(safeEmi + safeExtra)
        } else {
            simulateAmortizingPayoff(safeEmi + safeExtra, maxMonths = 60)
        }

        val horizonMonths: Int
        val baseMonths: Int
        val baseInterest: Double

        if (emiCoversInterest) {
            val (m, intTotal) = simulateAmortizingPayoff(safeEmi)
            baseMonths = m
            baseInterest = intTotal
            horizonMonths = min(baseMonths, 600).coerceAtLeast(1)
        } else {
            // Baseline EMI doesn't cover monthly interest; compare over a finite horizon
            // (accelerated payoff horizon if Option A amortizes the loan, else 60 months).
            horizonMonths = (if (accelCoversInterest) accelMonths else 60).coerceIn(1, 360)
            baseMonths = 600
            var bal = safeBalance
            var intOverHorizon = 0.0
            for (m in 1..horizonMonths) {
                val interest = bal * monthlyDebtRate
                intOverHorizon += interest
                bal = (bal + interest - safeEmi).coerceAtLeast(0.0)
            }
            baseInterest = intOverHorizon
        }

        val monthsSaved = if (emiCoversInterest) max(0, baseMonths - accelMonths) else max(0, horizonMonths - accelMonths)
        val interestSaved = max(0.0, baseInterest - accelInterest)

        val monthlyInvestRate = (safeReturn / 100.0) / 12.0
        var investBalance = 0.0
        for (m in 1..horizonMonths) {
            investBalance = (investBalance + safeExtra) * (1.0 + monthlyInvestRate)
        }
        val totalContributed = safeExtra * horizonMonths
        val investGain = max(0.0, investBalance - totalContributed)

        // Compare guaranteed interest saved (Option A) vs projected market gain (Option B) over the comparison horizon
        val netOptionAOverB = interestSaved - investGain

        val lean = when {
            !accelCoversInterest ->
                "Critical Debt Warning: Even with extra surplus, total monthly payment doesn't cover monthly interest (${String.format(Locale.US, "%.1f", safeApr)}% APR). Increase payments or refinance immediately before investing."
            !emiCoversInterest ->
                "Urgent Debt Priority: Your current EMI doesn't fully cover monthly interest (${String.format(Locale.US, "%.1f", safeApr)}% APR). Adding surplus in Option A stops negative amortization and pays off the loan in $accelMonths mos."
            safeApr >= safeReturn + 1.5 ->
                "Option A Favored (Guaranteed Advantage): Avoiding ${String.format(Locale.US, "%.1f", safeApr)}% debt interest beats a non-guaranteed ${String.format(Locale.US, "%.1f", safeReturn)}% projected return while freeing cash flow $monthsSaved months sooner."
            safeApr >= safeReturn - 1.5 ->
                "Balanced Trade-Off: Debt cost (${String.format(Locale.US, "%.1f", safeApr)}%) and expected return (${String.format(Locale.US, "%.1f", safeReturn)}%) are close. Risk-averse profiles often favor guaranteed debt reduction (Option A) or a 50/50 split."
            else ->
                "Trade-Off Depends on Risk Tolerance: Projected returns (${String.format(Locale.US, "%.1f", safeReturn)}%) exceed debt cost (${String.format(Locale.US, "%.1f", safeApr)}%), but market returns fluctuate while debt interest is guaranteed. Keep emergency reserves intact before choosing Option B."
        }

        return DebtVsInvestComparison(
            loanBalance = safeBalance,
            loanAprPct = safeApr,
            monthlyEmi = safeEmi,
            extraMonthlySurplus = safeExtra,
            expectedAnnualReturnPct = safeReturn,
            baselineMonthsToPayoff = baseMonths,
            acceleratedMonthsToPayoff = accelMonths,
            monthsSaved = monthsSaved,
            baselineTotalInterest = baseInterest,
            acceleratedTotalInterest = accelInterest,
            guaranteedInterestSaved = interestSaved,
            projectedInvestmentValue = investBalance,
            projectedInvestmentGain = investGain,
            netOptionABenefitOverB = netOptionAOverB,
            emiCoversMonthlyInterest = emiCoversInterest,
            recommendedLean = lean
        )
    }

    fun computeInvestmentReadiness(
        profile: UserFinanceProfile,
        metrics: FinanceDashboardMetrics,
        goals: List<WealthGoal>,
        config: AdvisoryProfileConfig
    ): InvestmentReadinessBreakdown {
        val recommendedMonths = recommendedEmergencyMonths(profile.emergencyTargetMonths, config).toDouble()
        val emergencyScore = ((min(1.0, metrics.emergencyCoverageMonths / recommendedMonths) * 85.0) +
            (if (profile.hasHealthInsurance) 15.0 else 0.0)).roundToInt().coerceIn(0, 100)

        val debtToIncome = if (metrics.totalIncome > 0.0) metrics.totalDebtCommitments / metrics.totalIncome else 0.0
        val debtScore = when {
            metrics.totalLiabilities <= 0.0 && metrics.totalDebtCommitments <= 0.0 -> 100
            metrics.totalIncome <= 0.0 -> 20
            debtToIncome <= 0.15 -> 80
            debtToIncome <= 0.30 -> 55
            debtToIncome <= 0.45 -> 30
            else -> 10
        }

        val cashFlowScore = when {
            metrics.totalIncome <= 0.0 -> 20
            metrics.disposableIncome <= 0.0 -> 25
            metrics.disposableIncome / metrics.totalIncome >= 0.25 -> 95
            metrics.disposableIncome / metrics.totalIncome >= 0.10 -> 75
            else -> 55
        }

        val goalClarityScore = when {
            goals.isEmpty() -> 25
            goals.size == 1 -> 70
            goals.any { it.currentAmount > 0.0 } -> 95
            else -> 80
        }

        val riskUnderstandingScore = (config.understandingChecksCount * 25).coerceIn(0, 100)

        val overall = ((emergencyScore * 0.25) +
            (debtScore * 0.20) +
            (cashFlowScore * 0.20) +
            (goalClarityScore * 0.15) +
            (riskUnderstandingScore * 0.20)).roundToInt().coerceIn(0, 100)

        val verdict = when {
            overall >= 80 -> "Investment-Ready"
            overall >= 55 -> "Partially Ready (Strengthen Weak Pillars)"
            else -> "Foundation First (Protect Downside)"
        }

        val nextStep = when {
            emergencyScore < 60 -> "Strengthen emergency fund & health cover before scaling market investments."
            debtScore < 60 -> "Lower debt burden or run the Debt vs. Investment Analyzer on your highest APR loan."
            cashFlowScore < 55 -> "Create positive monthly disposable cash flow in your 5-Step Cash Flow OS."
            riskUnderstandingScore < 75 -> "Complete all 4 'Understand Before Investing' checks so you never buy what you can't explain."
            goalClarityScore < 60 -> "Add specific wealth goals with target amounts and timelines."
            else -> "Keep automating diversified, goal-aligned contributions within your ${config.riskTolerance.label} risk posture."
        }

        return InvestmentReadinessBreakdown(
            overallScore = overall,
            emergencyFundScore = emergencyScore,
            debtLevelScore = debtScore,
            cashFlowScore = cashFlowScore,
            goalClarityScore = goalClarityScore,
            riskUnderstandingScore = riskUnderstandingScore,
            verdictLabel = verdict,
            nextBestStep = nextStep
        )
    }

    fun buildEducationLessons(
        profile: UserFinanceProfile,
        metrics: FinanceDashboardMetrics,
        config: AdvisoryProfileConfig
    ): List<EducationLesson> {
        val c = profile.currencyCode
        val recommendedMonths = recommendedEmergencyMonths(profile.emergencyTargetMonths, config)
        return listOf(
            EducationLesson(
                id = "debt_management",
                title = "1. Debt Management",
                tag = "Priority 3",
                corePrinciple = "High-interest debt compounds against you at a guaranteed rate. Every rupee of principal repaid early saves future interest risk-free.",
                actionableRule = "Your current liabilities: ${formatCurrency(metrics.totalLiabilities, c)}. Focus surplus on highest-APR debt first (Avalanche) unless APR is well below long-term net returns.",
                commonMistake = "Chasing 10% volatile returns while paying 18–36% APR on credit cards or personal loans.",
                guruPrompt = "Teach me how to prioritize paying off debt (${formatCurrency(metrics.totalLiabilities, c)}) vs investing with my numbers."
            ),
            EducationLesson(
                id = "savings_habits",
                title = "2. Savings Habits",
                tag = "Consistency",
                corePrinciple = "Savings is a pre-commitment, not whatever happens to be left at month-end. Paying yourself first separates builders from spenders.",
                actionableRule = "You currently save ${formatCurrency(metrics.totalMonthlySavings, c)}/mo. Automate transfers right after income arrives.",
                commonMistake = "Leaving surplus unallocated in checking accounts where lifestyle creep absorbs it.",
                guruPrompt = "Help me build a stronger automated monthly savings habit based on my income (${formatCurrency(metrics.totalIncome, c)})."
            ),
            EducationLesson(
                id = "emergency_planning",
                title = "3. Emergency Planning",
                tag = "Priority 2",
                corePrinciple = "An emergency fund turns a crisis into an inconvenience and prevents panic-selling investments at market bottoms.",
                actionableRule = "For ${config.incomeStability.label} and ${config.dependentsCount} dependent(s), aim for $recommendedMonths months (you are at ${String.format(Locale.US, "%.1f", metrics.emergencyCoverageMonths)}m).",
                commonMistake = "Parking emergency cash in illiquid or volatile assets that drop right when income is interrupted.",
                guruPrompt = "Review my ${String.format(Locale.US, "%.1f", metrics.emergencyCoverageMonths)}-month emergency runway and suggest how to reach $recommendedMonths months safely."
            ),
            EducationLesson(
                id = "investing_basics",
                title = "4. Investing Basics",
                tag = "Priority 5",
                corePrinciple = "Never invest in anything you cannot explain simply: how it earns money, what makes it drop, and your worst-case downside.",
                actionableRule = "Only invest true long-term surplus with zero borrowed money and a clear multi-year horizon.",
                commonMistake = "Confusing short-term price speculation or social media tips with disciplined long-term investing.",
                guruPrompt = "Explain investing basics step-by-step for someone with a ${config.riskTolerance.label} risk profile—no jargon or product pitches."
            ),
            EducationLesson(
                id = "asset_allocation",
                title = "5. Asset Allocation & Diversification",
                tag = "Concentration Shield",
                corePrinciple = "Concentration builds risk faster than wealth. Spreading across uncorrelated asset classes smooths drawdowns across time horizons.",
                actionableRule = "Match short-term goals (<3 yrs) to liquid/stable reserves and long-term goals (5+ yrs) to diversified growth allocations.",
                commonMistake = "Putting most net worth into a single stock, sector, or illiquid asset.",
                guruPrompt = "Explain diversification, concentration risk, and time horizons for a ${config.riskTolerance.label} investor."
            ),
            EducationLesson(
                id = "risk_management",
                title = "6. Risk Management",
                tag = "Downside First",
                corePrinciple = "Protect downside before chasing upside. Uninsured medical or income shocks wipe out years of compounding overnight.",
                actionableRule = "Health insurance (${if (profile.hasHealthInsurance) "Active" else "Missing"}) + Term life (${if (profile.hasTermLifeInsurance) "Active" else "Missing"}) shield your family & portfolio.",
                commonMistake = "Self-insuring catastrophic risks to chase slightly higher investment contributions.",
                guruPrompt = "Audit my risk management gaps (insurance + emergency buffer) and explain what downside risks matter most."
            ),
            EducationLesson(
                id = "behavioral_finance",
                title = "7. Behavioral Finance",
                tag = "Impulse & FOMO",
                corePrinciple = "Wealth outcomes are driven more by behavior during FOMO rallies and panic drops than by picking clever assets.",
                actionableRule = "Apply a mandatory 30-day cooling period on non-essential wants and ask: 'What evidence supports this, and what goal does it delay?'",
                commonMistake = "Panic selling during recessions, chasing hype trends, or mistaking flash sales for savings.",
                guruPrompt = "Coach me on avoiding FOMO, trend-chasing, and emotional money decisions."
            )
        )
    }
}
