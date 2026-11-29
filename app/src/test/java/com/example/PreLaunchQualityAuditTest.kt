package com.example

import com.example.domain.AdvisoryCalculator
import com.example.domain.FinanceCalculator
import com.example.model.AdvisoryProfileConfig
import com.example.model.AllocationBucket
import com.example.model.BudgetExpense
import com.example.model.CashFlowGroup
import com.example.model.CashFlowItem
import com.example.model.FuturePurchaseItem
import com.example.model.FuturePurchaseStatus
import com.example.model.GoalType
import com.example.model.GuruLevel
import com.example.model.IncomeStability
import com.example.model.PurchaseCheckRecord
import com.example.model.PurchaseClassification
import com.example.model.PurchaseOutcome
import com.example.model.PurchasePriority
import com.example.model.PurchaseVerdict
import com.example.model.RiskTolerance
import com.example.model.UserFinanceProfile
import com.example.model.WealthGoal
import com.example.model.formatCurrency
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Exhaustive pre-launch combinatorial & randomized stress audit across all financial options,
 * edge cases, currencies, advisory rules, and scoring invariants.
 */
class PreLaunchQualityAuditTest {

    @Test
    fun `currency formatting never outputs negative zero and supports INR USD EUR`() {
        assertEquals("₹0", formatCurrency(-0.2, "INR"))
        assertEquals("$0", formatCurrency(-0.4, "USD"))
        assertEquals("€0", formatCurrency(0.0, "EUR"))
        assertEquals("₹0", formatCurrency(Double.NaN, "INR"))
        assertEquals("-₹500", formatCurrency(-500.0, "INR"))
        assertEquals("$1,250", formatCurrency(1250.4, "USD"))
        assertTrue(formatCurrency(999999.0, "EUR").startsWith("€"))
    }

    @Test
    fun `zero budget allocation with spending penalizes compliance score and zero income debt penalizes debt pillar`() {
        val profile = UserFinanceProfile(
            userId = "u1",
            monthlyWorkHours = 160L,
            allocationNecessitiesPct = 0L,
            allocationUsefulPct = 0L,
            allocationWantsPct = 0L,
            allocationLuxuryPct = 0L,
            allocationFuturePct = 100L
        )
        val cashFlows = listOf(
            CashFlowItem(title = "Salary", groupType = CashFlowGroup.INCOME.name, monthlyAmount = 50000.0)
        )
        val expenses = listOf(
            BudgetExpense(title = "Dinner", bucket = AllocationBucket.WANTS.name, amount = 4500.0)
        )
        val metrics = FinanceCalculator.computeMetrics(profile, cashFlows, expenses, emptyList(), emptyList(), emptyList())
        assertEquals(25, metrics.budgetComplianceScore)

        val zeroIncomeDebtFlows = listOf(
            CashFlowItem(
                title = "Card",
                groupType = CashFlowGroup.COMMITMENT_DEBT.name,
                monthlyAmount = 3000.0,
                balanceAmount = 80000.0
            )
        )
        val zeroIncomeMetrics = FinanceCalculator.computeMetrics(
            profile, zeroIncomeDebtFlows, emptyList(), emptyList(), emptyList(), emptyList()
        )
        val config = AdvisoryProfileConfig()
        val hierarchy = AdvisoryCalculator.evaluateHierarchy(profile, zeroIncomeMetrics, emptyList(), config, debtAprPct = 18.0)
        val debtPriority = hierarchy.first { it.priorityNumber == 3 }
        assertFalse(debtPriority.isHealthy)
        assertEquals(0.2f, debtPriority.progressFraction, 0.001f)

        val readiness = AdvisoryCalculator.computeInvestmentReadiness(profile, zeroIncomeMetrics, emptyList(), config)
        assertEquals(20, readiness.debtLevelScore)
    }

    @Test
    fun `exhaustive cartesian matrix of advisory config options satisfies all invariants`() {
        val sampleProfiles = listOf(
            // Scenario A: Tight debt + low emergency
            Triple(
                UserFinanceProfile(
                    currencyCode = "INR",
                    emergencyTargetMonths = 6L,
                    hasHealthInsurance = false,
                    hasTermLifeInsurance = false
                ),
                listOf(
                    CashFlowItem(title = "Salary", groupType = CashFlowGroup.INCOME.name, monthlyAmount = 60000.0),
                    CashFlowItem(title = "Rent", groupType = CashFlowGroup.COMMITMENT_FIXED.name, monthlyAmount = 22000.0),
                    CashFlowItem(title = "Personal Loan", groupType = CashFlowGroup.COMMITMENT_DEBT.name, monthlyAmount = 15000.0, balanceAmount = 300000.0),
                    CashFlowItem(title = "Cash", groupType = CashFlowGroup.SAVINGS.name, category = "Emergency Fund", monthlyAmount = 3000.0, balanceAmount = 20000.0)
                ),
                emptyList<WealthGoal>()
            ),
            // Scenario B: Solid foundation + goal + investing
            Triple(
                UserFinanceProfile(
                    currencyCode = "USD",
                    emergencyTargetMonths = 6L,
                    hasHealthInsurance = true,
                    hasTermLifeInsurance = true,
                    hasDisabilityCover = true
                ),
                listOf(
                    CashFlowItem(title = "Tech Salary", groupType = CashFlowGroup.INCOME.name, monthlyAmount = 9000.0),
                    CashFlowItem(title = "Rent", groupType = CashFlowGroup.COMMITMENT_FIXED.name, monthlyAmount = 2400.0),
                    CashFlowItem(title = "HYSA", groupType = CashFlowGroup.SAVINGS.name, category = "Emergency Fund", monthlyAmount = 600.0, balanceAmount = 36000.0),
                    CashFlowItem(title = "Index ETF", groupType = CashFlowGroup.INVESTMENT.name, monthlyAmount = 1800.0, balanceAmount = 75000.0)
                ),
                listOf(
                    WealthGoal(title = "Retirement", goalType = GoalType.RETIREMENT.name, targetAmount = 1500000.0, currentAmount = 250000.0, targetYear = 2045L)
                )
            )
        )

        var combinationsTested = 0
        for ((baseProfile, flows, goals) in sampleProfiles) {
            val metrics = FinanceCalculator.computeMetrics(baseProfile, flows, emptyList(), emptyList(), goals, emptyList())
            for (risk in RiskTolerance.entries) {
                for (stability in IncomeStability.entries) {
                    for (dependents in listOf(0, 2, 5)) {
                        for (jobSecurity in listOf(true, false)) {
                            for (uChecks in listOf(0, 2, 4)) {
                                val config = AdvisoryProfileConfig(
                                    riskTolerance = risk,
                                    incomeStability = stability,
                                    dependentsCount = dependents,
                                    hasHighJobSecurity = jobSecurity,
                                    understoodAssetPurpose = uChecks >= 1,
                                    understoodReturnSource = uChecks >= 2,
                                    understoodDownsideRisk = uChecks >= 3,
                                    understoodWorstCase = uChecks >= 4
                                )
                                for (apr in listOf(0.0, 8.5, 18.0, 36.0)) {
                                    val recMonths = AdvisoryCalculator.recommendedEmergencyMonths(baseProfile.emergencyTargetMonths, config)
                                    assertTrue(recMonths in 3L..24L)

                                    val hierarchy = AdvisoryCalculator.evaluateHierarchy(baseProfile, metrics, goals, config, apr)
                                    assertEquals(5, hierarchy.size)
                                    hierarchy.forEach { h ->
                                        assertTrue("progress=${h.progressFraction}", h.progressFraction in 0f..1f)
                                        assertTrue(h.title.isNotBlank())
                                        assertTrue(h.actionHint.isNotBlank())
                                    }

                                    val plan = AdvisoryCalculator.computeSurplusAllocation(10000.0, metrics, goals, config, apr)
                                    val sum = plan.debtReductionPct + plan.emergencyFundPct + plan.goalSavingsPct + plan.investmentsPct
                                    assertEquals("Expected exact sum 100 but got $sum", 100, sum)
                                    assertTrue(plan.debtReductionPct >= 0)
                                    assertTrue(plan.emergencyFundPct >= 0)
                                    assertTrue(plan.goalSavingsPct >= 0)
                                    assertTrue(plan.investmentsPct >= 0)
                                    if (uChecks < 3) {
                                        assertTrue("Low understanding should cap investments", plan.investmentsPct <= 25)
                                    }

                                    val readiness = AdvisoryCalculator.computeInvestmentReadiness(baseProfile, metrics, goals, config)
                                    assertTrue(readiness.overallScore in 0..100)
                                    assertTrue(readiness.nextBestStep.isNotBlank())

                                    val lessons = AdvisoryCalculator.buildEducationLessons(baseProfile, metrics, config)
                                    assertEquals(7, lessons.size)
                                    combinationsTested++
                                }
                            }
                        }
                    }
                }
            }
        }
        assertTrue(combinationsTested >= 360)
    }

    @Test
    fun `debt vs investment analyzer handles zero debt small USD debt and non-amortizing edge cases`() {
        // Zero debt should still project 12-month compounding on extra surplus
        val zeroDebt = AdvisoryCalculator.compareDebtVsInvestment(
            loanBalance = 0.0,
            loanAprPct = 14.0,
            monthlyEmi = 0.0,
            extraMonthlySurplus = 500.0,
            expectedAnnualReturnPct = 10.0
        )
        assertTrue(zeroDebt.projectedInvestmentGain > 0.0)
        assertTrue(zeroDebt.projectedInvestmentValue > 6000.0)
        assertEquals(0, zeroDebt.baselineMonthsToPayoff)

        // Small $50 loan with 12% APR ($0.50 monthly interest) & $10 EMI must amortize properly
        val smallUsdLoan = AdvisoryCalculator.compareDebtVsInvestment(
            loanBalance = 50.0,
            loanAprPct = 12.0,
            monthlyEmi = 10.0,
            extraMonthlySurplus = 10.0,
            expectedAnnualReturnPct = 8.0
        )
        assertTrue(smallUsdLoan.emiCoversMonthlyInterest)
        assertEquals(6, smallUsdLoan.baselineMonthsToPayoff)
        assertEquals(3, smallUsdLoan.acceleratedMonthsToPayoff)

        // Non-amortizing loan: 100,000 at 24% APR (2,000/mo interest) with only 1,500 EMI
        val underpaying = AdvisoryCalculator.compareDebtVsInvestment(
            loanBalance = 100000.0,
            loanAprPct = 24.0,
            monthlyEmi = 1500.0,
            extraMonthlySurplus = 2500.0,
            expectedAnnualReturnPct = 12.0
        )
        assertFalse(underpaying.emiCoversMonthlyInterest)
        assertTrue(underpaying.acceleratedMonthsToPayoff < 600)
        assertTrue(underpaying.guaranteedInterestSaved > 0.0)

        // Extreme APR & Return bounds clamped safely without NaN/Infinity
        val extreme = AdvisoryCalculator.compareDebtVsInvestment(
            loanBalance = 500000.0,
            loanAprPct = 999.0,
            monthlyEmi = 30000.0,
            extraMonthlySurplus = 10000.0,
            expectedAnnualReturnPct = 500.0
        )
        assertEquals(60.0, extreme.loanAprPct, 0.001)
        assertEquals(35.0, extreme.expectedAnnualReturnPct, 0.001)
        assertTrue(extreme.guaranteedInterestSaved.isFinite())
        assertTrue(extreme.projectedInvestmentGain.isFinite())
    }

    @Test
    fun `randomized fuzz test across 200 user profiles preserves all numeric and badge invariants`() {
        val rng = Random(42)
        val currencies = listOf("INR", "USD", "EUR")

        repeat(200) { iter ->
            val a1 = rng.nextLong(0, 60)
            val a2 = rng.nextLong(0, 101 - a1)
            val a3 = rng.nextLong(0, 101 - a1 - a2)
            val a4 = rng.nextLong(0, 101 - a1 - a2 - a3)
            val a5 = 100 - a1 - a2 - a3 - a4

            val profile = UserFinanceProfile(
                userId = "fuzz_$iter",
                displayName = "Tester $iter",
                monthlyWorkHours = rng.nextLong(1, 745),
                currencyCode = currencies[iter % currencies.size],
                emergencyTargetMonths = rng.nextLong(1, 37),
                hasHealthInsurance = rng.nextBoolean(),
                hasTermLifeInsurance = rng.nextBoolean(),
                hasDisabilityCover = rng.nextBoolean(),
                healthCoverAmount = rng.nextDouble(0.0, 5_000_000.0),
                termCoverAmount = rng.nextDouble(0.0, 20_000_000.0),
                xp = rng.nextLong(0, 2500),
                streakDays = rng.nextLong(0, 40),
                resistedImpulseCount = rng.nextLong(0, 15),
                onboardingCompleted = rng.nextBoolean(),
                allocationNecessitiesPct = a1,
                allocationUsefulPct = a2,
                allocationWantsPct = a3,
                allocationLuxuryPct = a4,
                allocationFuturePct = a5
            )

            val flows = List(rng.nextInt(0, 8)) { idx ->
                val grp = CashFlowGroup.entries[rng.nextInt(CashFlowGroup.entries.size)]
                CashFlowItem(
                    id = "cf_$idx",
                    title = "Item $idx",
                    groupType = grp.name,
                    category = if (grp == CashFlowGroup.SAVINGS) "Emergency Fund" else grp.label,
                    monthlyAmount = rng.nextDouble(0.0, 200_000.0),
                    balanceAmount = rng.nextDouble(0.0, 5_000_000.0)
                )
            }

            val expenses = List(rng.nextInt(0, 10)) { idx ->
                BudgetExpense(
                    id = "ex_$idx",
                    title = "Exp $idx",
                    bucket = AllocationBucket.entries[rng.nextInt(AllocationBucket.entries.size)].name,
                    amount = rng.nextDouble(1.0, 25_000.0)
                )
            }

            val futureBuys = List(rng.nextInt(0, 5)) { idx ->
                val cost = rng.nextDouble(100.0, 100_000.0)
                FuturePurchaseItem(
                    id = "fp_$idx",
                    title = "Buy $idx",
                    cost = cost,
                    savedAmount = rng.nextDouble(0.0, cost * 1.2),
                    priority = PurchasePriority.entries[rng.nextInt(PurchasePriority.entries.size)].name,
                    status = FuturePurchaseStatus.entries[rng.nextInt(FuturePurchaseStatus.entries.size)].name
                )
            }

            val goals = List(rng.nextInt(0, 4)) { idx ->
                val target = rng.nextDouble(1000.0, 5_000_000.0)
                WealthGoal(
                    id = "g_$idx",
                    title = "Goal $idx",
                    goalType = GoalType.entries[rng.nextInt(GoalType.entries.size)].name,
                    targetAmount = target,
                    currentAmount = rng.nextDouble(0.0, target * 1.5),
                    targetYear = rng.nextLong(2025, 2060)
                )
            }

            val checks = List(rng.nextInt(0, 5)) { idx ->
                PurchaseCheckRecord(
                    id = "pc_$idx",
                    itemName = "Check $idx",
                    cost = rng.nextDouble(10.0, 50_000.0),
                    hoursOfWork = rng.nextDouble(0.0, 200.0),
                    classification = PurchaseClassification.entries[rng.nextInt(PurchaseClassification.entries.size)].name,
                    verdict = PurchaseVerdict.entries[rng.nextInt(PurchaseVerdict.entries.size)].name,
                    reasoning = "Test",
                    outcome = PurchaseOutcome.entries[rng.nextInt(PurchaseOutcome.entries.size)].name
                )
            }

            val metrics = FinanceCalculator.computeMetrics(profile, flows, expenses, futureBuys, goals, checks)
            assertTrue(metrics.disposableIncome.isFinite())
            assertTrue(metrics.netWorth.isFinite())
            assertTrue(metrics.hourlyEarnings.isFinite())
            assertTrue(metrics.hourlyEarnings >= 0.0)
            assertTrue(metrics.emergencyCoverageMonths.isFinite())
            assertTrue(metrics.emergencyCoverageMonths >= 0.0)
            assertTrue(metrics.readinessScore in 0..100)
            assertTrue(metrics.disciplineScore in 0..100)
            assertTrue(metrics.levelProgress in 0f..1f)
            assertEquals(GuruLevel.forXp(profile.xp), metrics.level)
            futureBuys.forEach { assertTrue(it.progressFraction in 0f..1f) }
            goals.forEach { assertTrue(it.progressFraction in 0f..1f) }

            val badges = FinanceCalculator.evaluateUnlockedBadges(profile, metrics, goals)
            assertTrue(badges.size <= 20)
        }
    }
}
