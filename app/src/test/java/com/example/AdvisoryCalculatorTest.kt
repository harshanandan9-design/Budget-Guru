package com.example

import com.example.domain.AdvisoryCalculator
import com.example.domain.FinanceCalculator
import com.example.model.AdvisoryProfileConfig
import com.example.model.CashFlowGroup
import com.example.model.CashFlowItem
import com.example.model.GoalType
import com.example.model.IncomeStability
import com.example.model.RiskTolerance
import com.example.model.UserFinanceProfile
import com.example.model.WealthGoal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdvisoryCalculatorTest {

    @Test
    fun emergencyTargetScalesWithStabilityAndDependents() {
        val stableNoDeps = AdvisoryProfileConfig(
            riskTolerance = RiskTolerance.BALANCED,
            incomeStability = IncomeStability.STABLE,
            dependentsCount = 0,
            hasHighJobSecurity = true
        )
        val variableWithDeps = AdvisoryProfileConfig(
            riskTolerance = RiskTolerance.CONSERVATIVE,
            incomeStability = IncomeStability.VARIABLE,
            dependentsCount = 2,
            hasHighJobSecurity = false
        )
        val baseRec = AdvisoryCalculator.recommendedEmergencyMonths(6L, stableNoDeps)
        val highRec = AdvisoryCalculator.recommendedEmergencyMonths(6L, variableWithDeps)
        assertEquals(6L, baseRec)
        assertTrue(highRec > baseRec)
        assertEquals(13L, highRec) // 3 + 4(variable) + 2(deps) + 2(security) + 2(conservative)
    }

    @Test
    fun highAprDebtVsLowerReturnFavorsOptionA() {
        val result = AdvisoryCalculator.compareDebtVsInvestment(
            loanBalance = 200_000.0,
            loanAprPct = 18.0,
            monthlyEmi = 6_000.0,
            extraMonthlySurplus = 4_000.0,
            expectedAnnualReturnPct = 9.0
        )
        assertTrue(result.emiCoversMonthlyInterest)
        assertTrue(result.monthsSaved > 0)
        assertTrue(result.guaranteedInterestSaved > result.projectedInvestmentGain)
        assertTrue(result.netOptionABenefitOverB > 0.0)
        assertTrue(result.recommendedLean.contains("Option A"))
        assertEquals("This is a comparison scenario only. Actual returns and risks may vary.", result.disclaimer)
    }

    @Test
    fun insufficientEmiUsesFiniteComparisonHorizonAndFlagsWarning() {
        val result = AdvisoryCalculator.compareDebtVsInvestment(
            loanBalance = 500_000.0,
            loanAprPct = 24.0,
            monthlyEmi = 5_000.0, // monthly interest = 10,000
            extraMonthlySurplus = 6_000.0, // total 11,000 covers interest and amortizes
            expectedAnnualReturnPct = 10.0
        )
        assertFalse(result.emiCoversMonthlyInterest)
        assertTrue(result.acceleratedMonthsToPayoff < 600)
        assertTrue(result.projectedInvestmentGain < 5_000_000.0) // bounded over accelMonths, not 600-month compound blow-up
        assertTrue(result.recommendedLean.contains("Urgent Debt Priority"))

        val critical = AdvisoryCalculator.compareDebtVsInvestment(
            loanBalance = 500_000.0,
            loanAprPct = 24.0,
            monthlyEmi = 5_000.0,
            extraMonthlySurplus = 1_000.0, // total 6,000 still < 10,000 monthly interest
            expectedAnnualReturnPct = 10.0
        )
        assertFalse(critical.emiCoversMonthlyInterest)
        assertTrue(critical.recommendedLean.contains("Critical Debt Warning"))
    }

    @Test
    fun zeroDebtComparisonProducesZeroInterestSavings() {
        val zeroDebt = AdvisoryCalculator.compareDebtVsInvestment(
            loanBalance = 0.0,
            loanAprPct = 18.0,
            monthlyEmi = 0.0,
            extraMonthlySurplus = 5_000.0,
            expectedAnnualReturnPct = 9.0
        )
        assertTrue(zeroDebt.emiCoversMonthlyInterest)
        assertEquals(0, zeroDebt.baselineMonthsToPayoff)
        assertEquals(0.0, zeroDebt.guaranteedInterestSaved, 0.01)
    }

    @Test
    fun surplusAllocationSumsTo100RespectsBaseTargetAndPrioritizesWeakEmergencyFund() {
        val profile = UserFinanceProfile(userId = "u1", emergencyTargetMonths = 12L, hasHealthInsurance = false)
        val flows = listOf(
            CashFlowItem(id = "1", groupType = CashFlowGroup.INCOME.name, monthlyAmount = 100_000.0),
            CashFlowItem(id = "2", groupType = CashFlowGroup.COMMITMENT_FIXED.name, monthlyAmount = 40_000.0),
            CashFlowItem(id = "3", groupType = CashFlowGroup.SAVINGS.name, category = "Emergency Fund", monthlyAmount = 5_000.0, balanceAmount = 30_000.0)
        )
        val metrics = FinanceCalculator.computeMetrics(profile, flows, emptyList(), emptyList(), emptyList(), emptyList())
        val config = AdvisoryProfileConfig(riskTolerance = RiskTolerance.AGGRESSIVE)

        val plan = AdvisoryCalculator.computeSurplusAllocation(
            surplusAmount = 20_000.0,
            metrics = metrics,
            goals = emptyList(),
            config = config,
            debtAprPct = 0.0,
            baseEmergencyTargetMonths = profile.emergencyTargetMonths
        )
        assertEquals(100, plan.debtReductionPct + plan.emergencyFundPct + plan.goalSavingsPct + plan.investmentsPct)
        assertTrue(plan.emergencyFundPct > plan.investmentsPct)

        val zeroPlan = AdvisoryCalculator.computeSurplusAllocation(0.0, metrics, emptyList(), config, debtAprPct = 0.0)
        assertEquals(100, zeroPlan.debtReductionPct + zeroPlan.emergencyFundPct + zeroPlan.goalSavingsPct + zeroPlan.investmentsPct)
        assertEquals(0.0, zeroPlan.emergencyFundAmount, 0.01)

        val goals = listOf(WealthGoal(id = "g1", title = "Home", goalType = GoalType.HOUSE.name, targetAmount = 1_000_000.0, currentAmount = 200_000.0))
        val readiness = AdvisoryCalculator.computeInvestmentReadiness(profile, metrics, goals, config)
        assertTrue(readiness.overallScore in 0..100)
        assertEquals(0, readiness.riskUnderstandingScore)
    }
}
