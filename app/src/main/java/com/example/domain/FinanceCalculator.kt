package com.example.domain

import com.example.model.AllocationBucket
import com.example.model.BudgetExpense
import com.example.model.CashFlowGroup
import com.example.model.CashFlowItem
import com.example.model.FinanceDashboardMetrics
import com.example.model.FuturePurchaseItem
import com.example.model.FuturePurchaseStatus
import com.example.model.GuruBadge
import com.example.model.GuruLevel
import com.example.model.PurchaseCheckRecord
import com.example.model.PurchaseOutcome
import com.example.model.UncertaintyScenarioStatus
import com.example.model.UserFinanceProfile
import com.example.model.WealthGoal
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object FinanceCalculator {

    fun computeMetrics(
        profile: UserFinanceProfile,
        cashFlows: List<CashFlowItem>,
        expenses: List<BudgetExpense>,
        futurePurchases: List<FuturePurchaseItem>,
        goals: List<WealthGoal>,
        purchaseChecks: List<PurchaseCheckRecord>
    ): FinanceDashboardMetrics {
        val totalIncome = cashFlows.filter { it.group() == CashFlowGroup.INCOME }.sumOf { it.monthlyAmount }
        val totalFixed = cashFlows.filter { it.group() == CashFlowGroup.COMMITMENT_FIXED }.sumOf { it.monthlyAmount }
        val totalDebt = cashFlows.filter { it.group() == CashFlowGroup.COMMITMENT_DEBT }.sumOf { it.monthlyAmount }
        val totalCommitments = totalFixed + totalDebt

        val totalMonthlySavings = cashFlows.filter { it.group() == CashFlowGroup.SAVINGS }.sumOf { it.monthlyAmount }
        val totalMonthlyInvestments = cashFlows.filter { it.group() == CashFlowGroup.INVESTMENT }.sumOf { it.monthlyAmount }

        val disposableIncome = totalIncome - totalCommitments - totalMonthlySavings - totalMonthlyInvestments

        val savingsBalance = cashFlows.filter { it.group() == CashFlowGroup.SAVINGS }.sumOf { it.balanceAmount }
        val investmentBalance = cashFlows.filter { it.group() == CashFlowGroup.INVESTMENT }.sumOf { it.balanceAmount }
        val totalAssets = savingsBalance + investmentBalance + goals.sumOf { it.currentAmount }
        val totalLiabilities = cashFlows.filter { it.group() == CashFlowGroup.COMMITMENT_DEBT }.sumOf { it.balanceAmount }
        val netWorth = totalAssets - totalLiabilities

        val workHours = max(1L, profile.monthlyWorkHours).toDouble()
        val hourlyEarnings = if (totalIncome > 0.0) totalIncome / workHours else 0.0

        val emergencyBalance = cashFlows
            .filter { it.group() == CashFlowGroup.SAVINGS && it.category.contains("Emergency", ignoreCase = true) }
            .sumOf { it.balanceAmount }
            .let { if (it > 0.0) it else savingsBalance }

        val targetDisposable = max(0.0, disposableIncome)
        val bucketTargets = mapOf(
            AllocationBucket.NECESSITIES to targetDisposable * (profile.allocationNecessitiesPct / 100.0),
            AllocationBucket.USEFUL to targetDisposable * (profile.allocationUsefulPct / 100.0),
            AllocationBucket.WANTS to targetDisposable * (profile.allocationWantsPct / 100.0),
            AllocationBucket.LUXURY to targetDisposable * (profile.allocationLuxuryPct / 100.0)
        )
        val futureBucketTarget = targetDisposable * (profile.allocationFuturePct / 100.0)

        val bucketSpent = AllocationBucket.entries.associateWith { bucket ->
            expenses.filter { it.bucketEnum() == bucket }.sumOf { it.amount }
        }

        // Essential monthly burn = commitments + necessities allocation (or actual necessities spent)
        val necessitiesBurn = max(bucketTargets[AllocationBucket.NECESSITIES] ?: 0.0, bucketSpent[AllocationBucket.NECESSITIES] ?: 0.0)
        val monthlyEssentialBurn = max(1.0, totalCommitments + necessitiesBurn)
        val emergencyCoverageMonths = if (totalCommitments + necessitiesBurn > 0.0) {
            emergencyBalance / monthlyEssentialBurn
        } else {
            0.0
        }

        // Uncertainty Readiness (4 scenarios: Job Loss, Medical Emergency, Family Emergency, Economic Recession)
        val targetMonths = max(1L, profile.emergencyTargetMonths).toDouble()
        val runwayRatio = min(1.0, emergencyCoverageMonths / targetMonths)
        val jobLossPct = (runwayRatio * 85.0 + if (profile.hasDisabilityCover) 15.0 else 0.0).roundToInt().coerceIn(0, 100)
        val medicalPct = ((if (profile.hasHealthInsurance) 65.0 else 10.0) + runwayRatio * 35.0).roundToInt().coerceIn(0, 100)
        val familyPct = ((if (profile.hasTermLifeInsurance) 45.0 else 10.0) + (if (profile.hasHealthInsurance) 20.0 else 0.0) + runwayRatio * 35.0).roundToInt().coerceIn(0, 100)
        val investmentRatio = if (totalIncome > 0.0) min(1.0, totalMonthlyInvestments / (totalIncome * 0.2)) else 0.0
        val debtToIncome = if (totalIncome > 0.0) min(1.0, totalDebt / totalIncome) else 1.0
        val recessionPct = (runwayRatio * 45.0 + investmentRatio * 30.0 + (1.0 - debtToIncome) * 25.0).roundToInt().coerceIn(0, 100)

        val scenarioStatuses = listOf(
            UncertaintyScenarioStatus(
                title = "Job Loss",
                readinessPct = jobLossPct,
                statusLabel = readinessLabel(jobLossPct),
                detail = String.format(Locale.US, "%.1f / %.0f mos runway", emergencyCoverageMonths, targetMonths)
            ),
            UncertaintyScenarioStatus(
                title = "Medical Emergency",
                readinessPct = medicalPct,
                statusLabel = readinessLabel(medicalPct),
                detail = if (profile.hasHealthInsurance) "Health cover active" else "Add health insurance"
            ),
            UncertaintyScenarioStatus(
                title = "Family Emergency",
                readinessPct = familyPct,
                statusLabel = readinessLabel(familyPct),
                detail = if (profile.hasTermLifeInsurance) "Term life + buffer active" else "Term life missing"
            ),
            UncertaintyScenarioStatus(
                title = "Economic Recession",
                readinessPct = recessionPct,
                statusLabel = readinessLabel(recessionPct),
                detail = if (debtToIncome < 0.2) "Low debt exposure" else "Reduce debt load"
            )
        )
        val readinessScore = if (scenarioStatuses.isEmpty()) 0 else scenarioStatuses.map { it.readinessPct }.average().roundToInt()

        // Discipline Score: Budget Compliance, Saving Consistency, Investment Consistency, Impulse Avoidance
        val totalAllocatedNonFuture = bucketTargets.values.sum()
        val totalSpent = bucketSpent.values.sum()
        val budgetComplianceScore = when {
            totalIncome <= 0.0 -> 40
            disposableIncome < 0.0 -> 25
            totalAllocatedNonFuture <= 0.0 && totalSpent > 0.0 -> 25
            totalAllocatedNonFuture <= 0.0 -> 70
            totalSpent <= totalAllocatedNonFuture -> 95
            else -> max(20, (95 - ((totalSpent - totalAllocatedNonFuture) / totalAllocatedNonFuture * 70)).roundToInt())
        }.coerceIn(0, 100)

        val savingRate = if (totalIncome > 0.0) totalMonthlySavings / totalIncome else 0.0
        val savingConsistencyScore = when {
            totalIncome <= 0.0 -> 30
            savingRate >= 0.20 -> 98
            savingRate >= 0.10 -> 80
            savingRate > 0.0 -> 60
            else -> 25
        }

        val investRate = if (totalIncome > 0.0) totalMonthlyInvestments / totalIncome else 0.0
        val investmentConsistencyScore = when {
            totalIncome <= 0.0 -> 30
            investRate >= 0.20 -> 98
            investRate >= 0.10 -> 82
            investRate > 0.0 -> 62
            else -> 25
        }

        val loggedResisted = purchaseChecks.count { it.outcomeEnum() == PurchaseOutcome.RESISTED }.toLong()
        val reconsideredCount = futurePurchases.count { it.statusEnum() == FuturePurchaseStatus.RECONSIDERED }.toLong()
        val effectiveResistedCount = max(profile.resistedImpulseCount, loggedResisted + reconsideredCount)
        val impulseAvoidanceScore = min(100, (55L + effectiveResistedCount * 12L).toInt())

        val disciplineScore = ((budgetComplianceScore + savingConsistencyScore + investmentConsistencyScore + impulseAvoidanceScore) / 4.0)
            .roundToInt()
            .coerceIn(0, 100)

        val level = GuruLevel.forXp(profile.xp)
        val nextLevel = GuruLevel.entries.firstOrNull { it.levelNumber == level.levelNumber + 1 }
        val nextLevelXp = nextLevel?.minXp ?: level.minXp
        val levelProgress = if (nextLevel == null) {
            1f
        } else {
            val span = max(1L, nextLevel.minXp - level.minXp).toFloat()
            ((profile.xp - level.minXp).toFloat() / span).coerceIn(0f, 1f)
        }

        val stateHash = listOf(
            totalIncome.roundToInt(),
            totalCommitments.roundToInt(),
            totalMonthlySavings.roundToInt(),
            totalMonthlyInvestments.roundToInt(),
            totalSpent.roundToInt(),
            readinessScore,
            disciplineScore,
            goals.size,
            futurePurchases.size
        ).joinToString("_")

        return FinanceDashboardMetrics(
            totalIncome = totalIncome,
            totalFixedCommitments = totalFixed,
            totalDebtCommitments = totalDebt,
            totalCommitments = totalCommitments,
            totalMonthlySavings = totalMonthlySavings,
            totalMonthlyInvestments = totalMonthlyInvestments,
            disposableIncome = disposableIncome,
            totalAssets = totalAssets,
            totalLiabilities = totalLiabilities,
            netWorth = netWorth,
            hourlyEarnings = hourlyEarnings,
            emergencyFundBalance = emergencyBalance,
            emergencyCoverageMonths = emergencyCoverageMonths,
            readinessScore = readinessScore,
            scenarioStatuses = scenarioStatuses,
            disciplineScore = disciplineScore,
            budgetComplianceScore = budgetComplianceScore,
            savingConsistencyScore = savingConsistencyScore,
            investmentConsistencyScore = investmentConsistencyScore,
            impulseAvoidanceScore = impulseAvoidanceScore,
            level = level,
            nextLevelXp = nextLevelXp,
            levelProgress = levelProgress,
            bucketTargets = bucketTargets,
            bucketSpent = bucketSpent,
            futureBucketTarget = futureBucketTarget,
            stateHash = stateHash
        )
    }

    fun evaluateUnlockedBadges(
        profile: UserFinanceProfile,
        metrics: FinanceDashboardMetrics,
        goals: List<WealthGoal>
    ): List<String> {
        val badges = profile.unlockedBadges.toMutableSet()
        if (profile.onboardingCompleted || metrics.totalIncome > 0.0) {
            badges.add(GuruBadge.FIRST_STEP.id)
        }
        if (metrics.disposableIncome > 0.0) {
            badges.add(GuruBadge.POSITIVE_FLOW.id)
        }
        if (metrics.emergencyCoverageMonths >= 3.0) {
            badges.add(GuruBadge.EMERGENCY_SHIELD.id)
        }
        if (profile.resistedImpulseCount >= 1L) {
            badges.add(GuruBadge.IMPULSE_SLAYER.id)
        }
        if (metrics.disciplineScore >= 75) {
            badges.add(GuruBadge.DISCIPLINE_PRO.id)
        }
        if (goals.isNotEmpty()) {
            badges.add(GuruBadge.GOAL_GETTER.id)
        }
        if (profile.streakDays >= 7L) {
            badges.add(GuruBadge.STREAK_WEEK.id)
        }
        if (metrics.totalIncome > 0.0 && (metrics.totalMonthlyInvestments / metrics.totalIncome) >= 0.15) {
            badges.add(GuruBadge.INVESTOR_MIND.id)
        }
        return badges.toList().take(20)
    }

    fun hoursOfWorkRequired(cost: Double, hourlyEarnings: Double): Double {
        if (cost <= 0.0 || hourlyEarnings <= 0.0) return 0.0
        return cost / hourlyEarnings
    }

    private fun readinessLabel(score: Int): String = when {
        score >= 80 -> "Strong"
        score >= 55 -> "Moderate"
        else -> "Vulnerable"
    }
}
