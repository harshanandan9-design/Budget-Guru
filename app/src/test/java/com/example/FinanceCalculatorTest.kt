package com.example

import com.example.domain.FinanceCalculator
import com.example.model.AllocationBucket
import com.example.model.BudgetExpense
import com.example.model.CashFlowGroup
import com.example.model.CashFlowItem
import com.example.model.FuturePurchaseItem
import com.example.model.FuturePurchaseStatus
import com.example.model.GuruBadge
import com.example.model.GuruLevel
import com.example.model.PurchaseCheckRecord
import com.example.model.PurchaseOutcome
import com.example.model.UserFinanceProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceCalculatorTest {

    @Test
    fun disposableIncomeAndHoursOfWorkMatchPromptExample() {
        val profile = UserFinanceProfile(
            userId = "u1",
            monthlyWorkHours = 200L, // 100,000 / 200 = 500/hr
            hasHealthInsurance = true,
            xp = 300L
        )
        val flows = listOf(
            CashFlowItem(id = "1", groupType = CashFlowGroup.INCOME.name, monthlyAmount = 100_000.0),
            CashFlowItem(id = "2", groupType = CashFlowGroup.COMMITMENT_FIXED.name, monthlyAmount = 30_000.0),
            CashFlowItem(id = "3", groupType = CashFlowGroup.SAVINGS.name, category = "Emergency Fund", monthlyAmount = 10_000.0, balanceAmount = 150_000.0),
            CashFlowItem(id = "4", groupType = CashFlowGroup.INVESTMENT.name, monthlyAmount = 20_000.0, balanceAmount = 300_000.0)
        )
        val expenses = listOf(
            BudgetExpense(id = "e1", bucket = AllocationBucket.NECESSITIES.name, amount = 10_000.0)
        )

        val metrics = FinanceCalculator.computeMetrics(
            profile = profile,
            cashFlows = flows,
            expenses = expenses,
            futurePurchases = emptyList(),
            goals = emptyList(),
            purchaseChecks = emptyList()
        )

        assertEquals(100_000.0, metrics.totalIncome, 0.01)
        assertEquals(30_000.0, metrics.totalCommitments, 0.01)
        assertEquals(10_000.0, metrics.totalMonthlySavings, 0.01)
        assertEquals(20_000.0, metrics.totalMonthlyInvestments, 0.01)
        assertEquals(40_000.0, metrics.disposableIncome, 0.01)
        assertEquals(450_000.0, metrics.netWorth, 0.01)
        assertEquals(500.0, metrics.hourlyEarnings, 0.01)
        assertEquals(160.0, FinanceCalculator.hoursOfWorkRequired(80_000.0, metrics.hourlyEarnings), 0.01)
        assertEquals(GuruLevel.PLANNER, metrics.level)
        assertTrue(metrics.disciplineScore in 50..100)
        assertTrue(metrics.readinessScore in 20..100)
    }

    @Test
    fun negativeDisposableIncomeClampsBucketTargetsToZeroAndHoursZeroIncomeReturnsZero() {
        val profile = UserFinanceProfile(userId = "u2", monthlyWorkHours = 160L)
        val flows = listOf(
            CashFlowItem(id = "1", groupType = CashFlowGroup.INCOME.name, monthlyAmount = 40_000.0),
            CashFlowItem(id = "2", groupType = CashFlowGroup.COMMITMENT_FIXED.name, monthlyAmount = 35_000.0),
            CashFlowItem(id = "3", groupType = CashFlowGroup.COMMITMENT_DEBT.name, monthlyAmount = 15_000.0, balanceAmount = 120_000.0)
        )

        val metrics = FinanceCalculator.computeMetrics(
            profile = profile,
            cashFlows = flows,
            expenses = emptyList(),
            futurePurchases = emptyList(),
            goals = emptyList(),
            purchaseChecks = emptyList()
        )

        assertEquals(-10_000.0, metrics.disposableIncome, 0.01)
        AllocationBucket.entries.forEach { bucket ->
            assertEquals(0.0, metrics.bucketTargets[bucket] ?: -1.0, 0.01)
        }
        assertEquals(0.0, FinanceCalculator.hoursOfWorkRequired(50_000.0, 0.0), 0.01)
    }

    @Test
    fun resistedImpulseCounterDoesNotDoubleCountLoggedChecksAndReconsideredPurchases() {
        val profile = UserFinanceProfile(
            userId = "u3",
            resistedImpulseCount = 1L,
            hasHealthInsurance = true
        )
        val flows = listOf(
            CashFlowItem(id = "1", groupType = CashFlowGroup.INCOME.name, monthlyAmount = 100_000.0),
            CashFlowItem(id = "2", groupType = CashFlowGroup.COMMITMENT_FIXED.name, monthlyAmount = 40_000.0)
        )
        val checks = listOf(
            PurchaseCheckRecord(id = "c1", itemName = "Watch", cost = 12_000.0, outcome = PurchaseOutcome.RESISTED.name)
        )
        val purchases = listOf(
            FuturePurchaseItem(id = "fp1", title = "Phone", cost = 50_000.0, status = FuturePurchaseStatus.RECONSIDERED.name)
        )

        val metricsSingle = FinanceCalculator.computeMetrics(
            profile = profile.copy(resistedImpulseCount = 2L),
            cashFlows = flows,
            expenses = emptyList(),
            futurePurchases = purchases,
            goals = emptyList(),
            purchaseChecks = checks
        )
        val metricsMismatch = FinanceCalculator.computeMetrics(
            profile = profile.copy(resistedImpulseCount = 1L),
            cashFlows = flows,
            expenses = emptyList(),
            futurePurchases = purchases,
            goals = emptyList(),
            purchaseChecks = checks
        )

        // max(2, 1+1) == max(1, 1+1) == 2 -> identical impulse discipline score, never 2 + 2 = 4
        assertEquals(metricsSingle.disciplineScore, metricsMismatch.disciplineScore)
        val badges = FinanceCalculator.evaluateUnlockedBadges(profile.copy(resistedImpulseCount = 2L), metricsSingle, emptyList())
        assertTrue(GuruBadge.IMPULSE_SLAYER.id in badges)
    }
}
