package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.AdvisoryCalculator
import com.example.model.AdvisoryProfileConfig
import com.example.model.DECIMAL_INPUT_REGEX
import com.example.model.DebtVsInvestComparison
import com.example.model.ExplainableAdvisoryReport
import com.example.model.IncomeStability
import com.example.model.SurplusAllocationPlan
import com.example.model.formatCurrency
import com.example.ui.components.LinearAllocationBar
import com.example.ui.theme.ChartCommitments
import com.example.ui.theme.ChartDisposable
import com.example.ui.theme.ChartInvestments
import com.example.ui.theme.ChartSavings
import com.example.ui.theme.MonoFigureMedium
import com.example.ui.theme.MonoFigureSmall
import com.example.viewmodel.AdvisoryReportState
import com.example.viewmodel.AiConnectionState
import com.example.viewmodel.FinanceOsUiState
import com.example.viewmodel.WealthDebtDraftState
import java.util.Locale

@Composable
fun WealthDebtAdvisoryScreen(
    state: FinanceOsUiState.Ready,
    draft: WealthDebtDraftState,
    advisoryConfig: AdvisoryProfileConfig,
    advisoryReportState: AdvisoryReportState,
    aiConnectionState: AiConnectionState = AiConnectionState.NotConfigured,
    isDesktopView: Boolean,
    onOpenAiSetup: () -> Unit = {},
    onUpdateDraft: ((WealthDebtDraftState) -> WealthDebtDraftState) -> Unit,
    onSyncLiveMetrics: () -> Unit,
    onUpdateAdvisoryConfig: (AdvisoryProfileConfig) -> Unit,
    onExplainSurplusPlan: (SurplusAllocationPlan, Double) -> Unit,
    onExplainDebtVsInvest: (DebtVsInvestComparison) -> Unit,
    onDismissReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = state.profile
    val metrics = state.metrics
    val currency = profile.currencyCode

    val surplusAmount = draft.surplusInput.toDoubleOrNull() ?: 0.0
    val assumedDebtApr = (draft.assumedDebtAprInput.toDoubleOrNull() ?: 18.0).coerceIn(0.0, 60.0)

    val hierarchyList = remember(profile, metrics, state.goals, advisoryConfig, assumedDebtApr) {
        AdvisoryCalculator.evaluateHierarchy(
            profile = profile,
            metrics = metrics,
            goals = state.goals,
            config = advisoryConfig,
            debtAprPct = assumedDebtApr
        )
    }

    val surplusPlan = remember(
        surplusAmount,
        metrics,
        state.goals,
        advisoryConfig,
        assumedDebtApr,
        profile.emergencyTargetMonths
    ) {
        AdvisoryCalculator.computeSurplusAllocation(
            surplusAmount = surplusAmount,
            metrics = metrics,
            goals = state.goals,
            config = advisoryConfig,
            debtAprPct = assumedDebtApr,
            baseEmergencyTargetMonths = profile.emergencyTargetMonths
        )
    }

    val comparison = remember(
        draft.loanBalanceInput,
        draft.loanAprInput,
        draft.monthlyEmiInput,
        draft.extraSurplusInput,
        draft.expectedReturnInput
    ) {
        AdvisoryCalculator.compareDebtVsInvestment(
            loanBalance = draft.loanBalanceInput.toDoubleOrNull() ?: 0.0,
            loanAprPct = draft.loanAprInput.toDoubleOrNull() ?: 0.0,
            monthlyEmi = draft.monthlyEmiInput.toDoubleOrNull() ?: 0.0,
            extraMonthlySurplus = draft.extraSurplusInput.toDoubleOrNull() ?: 0.0,
            expectedAnnualReturnPct = draft.expectedReturnInput.toDoubleOrNull() ?: 0.0
        )
    }

    val maxContainerWidth = if (isDesktopView) 1280.dp else 680.dp

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (aiConnectionState !is AiConnectionState.Connected) {
            item(key = "advisory_ai_status_banner") {
                PersonalAiBanner(
                    aiConnectionState = aiConnectionState,
                    onOpenAiSetup = onOpenAiSetup,
                    modifier = Modifier
                        .widthIn(max = maxContainerWidth)
                        .fillMaxWidth()
                )
            }
        }
        if (isDesktopView) {
            item(key = "desktop_top_advisory_cards") {
                Row(
                    modifier = Modifier
                        .widthIn(max = maxContainerWidth)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    DecisionHierarchyCard(
                        hierarchyList = hierarchyList,
                        config = advisoryConfig,
                        onUpdateConfig = onUpdateAdvisoryConfig,
                        modifier = Modifier.weight(1f)
                    )
                    SurplusAllocationCard(
                        currency = currency,
                        surplusInput = draft.surplusInput,
                        onSurplusChange = { v -> onUpdateDraft { it.copy(surplusInput = v) } },
                        debtAprInput = draft.assumedDebtAprInput,
                        onDebtAprChange = { v -> onUpdateDraft { it.copy(assumedDebtAprInput = v) } },
                        plan = surplusPlan,
                        advisoryReportState = advisoryReportState,
                        onExplain = { onExplainSurplusPlan(surplusPlan, assumedDebtApr) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            item(key = "mobile_hierarchy_card") {
                DecisionHierarchyCard(
                    hierarchyList = hierarchyList,
                    config = advisoryConfig,
                    onUpdateConfig = onUpdateAdvisoryConfig,
                    modifier = Modifier
                        .widthIn(max = maxContainerWidth)
                        .fillMaxWidth()
                )
            }
            item(key = "mobile_surplus_card") {
                SurplusAllocationCard(
                    currency = currency,
                    surplusInput = draft.surplusInput,
                    onSurplusChange = { v -> onUpdateDraft { it.copy(surplusInput = v) } },
                    debtAprInput = draft.assumedDebtAprInput,
                    onDebtAprChange = { v -> onUpdateDraft { it.copy(assumedDebtAprInput = v) } },
                    plan = surplusPlan,
                    advisoryReportState = advisoryReportState,
                    onExplain = { onExplainSurplusPlan(surplusPlan, assumedDebtApr) },
                    modifier = Modifier
                        .widthIn(max = maxContainerWidth)
                        .fillMaxWidth()
                )
            }
        }

        if (advisoryReportState !is AdvisoryReportState.Idle) {
            item(key = "advisory_report_banner") {
                Column(
                    modifier = Modifier
                        .widthIn(max = maxContainerWidth)
                        .fillMaxWidth()
                ) {
                    when (advisoryReportState) {
                        is AdvisoryReportState.Loading -> {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("Preparing 6-point transparent recommendation & trade-off report...")
                                }
                            }
                        }
                        is AdvisoryReportState.Error -> {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = advisoryReportState.message,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = onOpenAiSetup) {
                                            Text("Attach / Repair AI")
                                        }
                                        TextButton(onClick = onDismissReport) { Text("Dismiss") }
                                    }
                                }
                            }
                        }
                        is AdvisoryReportState.Success -> {
                            ExplainableReportCard(
                                report = advisoryReportState.report,
                                isStale = advisoryReportState.inputSignature.isNotBlank() &&
                                    advisoryReportState.inputSignature != draft.signature(),
                                onDismiss = onDismissReport
                            )
                        }
                        AdvisoryReportState.Idle -> Unit
                    }
                }
            }
        }

        item(key = "debt_vs_investment_card") {
            Column(
                modifier = Modifier
                    .widthIn(max = maxContainerWidth)
                    .fillMaxWidth()
            ) {
                DebtVsInvestmentCard(
                    currency = currency,
                    isDesktopView = isDesktopView,
                    loanBalanceInput = draft.loanBalanceInput,
                    onLoanBalanceChange = { v -> onUpdateDraft { it.copy(loanBalanceInput = v) } },
                    loanAprInput = draft.loanAprInput,
                    onLoanAprChange = { v -> onUpdateDraft { it.copy(loanAprInput = v) } },
                    monthlyEmiInput = draft.monthlyEmiInput,
                    onMonthlyEmiChange = { v -> onUpdateDraft { it.copy(monthlyEmiInput = v) } },
                    extraSurplusInput = draft.extraSurplusInput,
                    onExtraSurplusChange = { v -> onUpdateDraft { it.copy(extraSurplusInput = v) } },
                    expectedReturnInput = draft.expectedReturnInput,
                    onExpectedReturnChange = { v -> onUpdateDraft { it.copy(expectedReturnInput = v) } },
                    comparison = comparison,
                    isLoadingAi = advisoryReportState is AdvisoryReportState.Loading,
                    onSyncLiveMetrics = onSyncLiveMetrics,
                    onExplainWithAi = { onExplainDebtVsInvest(comparison) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DecisionHierarchyCard(
    hierarchyList: List<com.example.model.HierarchyPriorityStatus>,
    config: AdvisoryProfileConfig,
    onUpdateConfig: (AdvisoryProfileConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSafetyTuning by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.AccountBalance, contentDescription = "Hierarchy", tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("5-Priority Decision Hierarchy", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Downside protection before long-term risk",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = { showSafetyTuning = !showSafetyTuning },
                    modifier = Modifier.testTag("toggle_safety_tuning_button")
                ) {
                    Icon(
                        imageVector = if (showSafetyTuning) Icons.Filled.ExpandLess else Icons.Filled.Tune,
                        contentDescription = "Customize stability & dependents"
                    )
                }
            }

            AnimatedVisibility(visible = showSafetyTuning) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Personalize Emergency Runway Target", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IncomeStability.entries.forEach { stability ->
                                FilterChip(
                                    selected = config.incomeStability == stability,
                                    onClick = { onUpdateConfig(config.copy(incomeStability = stability)) },
                                    label = { Text(stability.label) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Financial Dependents: ${config.dependentsCount}", style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        onUpdateConfig(config.copy(dependentsCount = (config.dependentsCount - 1).coerceAtLeast(0)))
                                    }
                                ) { Text("−") }
                                OutlinedButton(
                                    onClick = {
                                        onUpdateConfig(config.copy(dependentsCount = (config.dependentsCount + 1).coerceAtMost(8)))
                                    }
                                ) { Text("+") }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("High Job / Contract Security", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = config.hasHighJobSecurity,
                                onCheckedChange = { onUpdateConfig(config.copy(hasHighJobSecurity = it)) }
                            )
                        }
                    }
                }
            }

            hierarchyList.forEachIndexed { idx, step ->
                if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (step.isHealthy) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                contentDescription = step.statusLabel,
                                tint = if (step.isHealthy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Priority ${step.priorityNumber}: ${step.title}",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Surface(
                            color = if (step.isHealthy) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = step.statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (step.isHealthy) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = step.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LinearAllocationBar(
                        progress = step.progressFraction,
                        color = if (step.isHealthy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = step.actionHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun SurplusAllocationCard(
    currency: String,
    surplusInput: String,
    onSurplusChange: (String) -> Unit,
    debtAprInput: String,
    onDebtAprChange: (String) -> Unit,
    plan: SurplusAllocationPlan,
    advisoryReportState: AdvisoryReportState,
    onExplain: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.PieChart, contentDescription = "Surplus Allocator", tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("Surplus Cash Allocation Advisor", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Dynamic split calculated from your safety, debt & goal gaps",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = surplusInput,
                    onValueChange = { if (it.matches(DECIMAL_INPUT_REGEX)) onSurplusChange(it) },
                    label = { Text("Monthly Surplus ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1.3f).testTag("surplus_amount_input")
                )
                OutlinedTextField(
                    value = debtAprInput,
                    onValueChange = { if (it.matches(DECIMAL_INPUT_REGEX)) onDebtAprChange(it) },
                    label = { Text("Debt APR %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.9f)
                )
            }

            AllocationSliceRow("Debt Reduction", plan.debtReductionPct, plan.debtReductionAmount, currency, ChartCommitments)
            AllocationSliceRow("Emergency Fund", plan.emergencyFundPct, plan.emergencyFundAmount, currency, ChartSavings)
            AllocationSliceRow("Goal Savings", plan.goalSavingsPct, plan.goalSavingsAmount, currency, ChartDisposable)
            AllocationSliceRow("Long-Term Investments", plan.investmentsPct, plan.investmentsAmount, currency, ChartInvestments)

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = plan.primaryFocusReason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Button(
                onClick = onExplain,
                enabled = advisoryReportState !is AdvisoryReportState.Loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explain_surplus_ai_button")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = "Explain Surplus Allocation", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Explain This Allocation (6-Point AI)")
            }
        }
    }
}

@Composable
private fun AllocationSliceRow(
    label: String,
    pct: Int,
    amount: Double,
    currency: String,
    color: androidx.compose.ui.graphics.Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("$label ($pct%)", style = MaterialTheme.typography.labelLarge)
            Text(formatCurrency(amount, currency), style = MonoFigureSmall, color = color)
        }
        LinearAllocationBar(progress = pct / 100f, color = color)
    }
}

@Composable
private fun DebtVsInvestmentCard(
    currency: String,
    isDesktopView: Boolean,
    loanBalanceInput: String,
    onLoanBalanceChange: (String) -> Unit,
    loanAprInput: String,
    onLoanAprChange: (String) -> Unit,
    monthlyEmiInput: String,
    onMonthlyEmiChange: (String) -> Unit,
    extraSurplusInput: String,
    onExtraSurplusChange: (String) -> Unit,
    expectedReturnInput: String,
    onExpectedReturnChange: (String) -> Unit,
    comparison: DebtVsInvestComparison,
    isLoadingAi: Boolean,
    onSyncLiveMetrics: () -> Unit,
    onExplainWithAi: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.CompareArrows, contentDescription = "Debt vs Investment", tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("Debt vs. Investment Analyzer", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Should extra cash reduce debt faster or invest alongside EMI?",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = onSyncLiveMetrics) {
                    Text("Use Live")
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Info,
                        contentDescription = "Disclaimer",
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = comparison.disclaimer,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }

            if (!comparison.emiCoversMonthlyInterest && comparison.loanBalance > 0.0) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = "Interest warning",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Current EMI does not cover first-month interest (${String.format(Locale.US, "%.1f", comparison.loanAprPct)}% APR). Debt will grow without extra principal payment.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = loanBalanceInput,
                    onValueChange = { if (it.matches(DECIMAL_INPUT_REGEX)) onLoanBalanceChange(it) },
                    label = { Text("Loan Balance ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = loanAprInput,
                    onValueChange = { if (it.matches(DECIMAL_INPUT_REGEX)) onLoanAprChange(it) },
                    label = { Text("Loan APR %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.75f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = monthlyEmiInput,
                    onValueChange = { if (it.matches(DECIMAL_INPUT_REGEX)) onMonthlyEmiChange(it) },
                    label = { Text("Current EMI") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = extraSurplusInput,
                    onValueChange = { if (it.matches(DECIMAL_INPUT_REGEX)) onExtraSurplusChange(it) },
                    label = { Text("Extra Surplus") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = expectedReturnInput,
                    onValueChange = { if (it.matches(DECIMAL_INPUT_REGEX)) onExpectedReturnChange(it) },
                    label = { Text("Exp Return %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.9f)
                )
            }

            val optionACard: @Composable (Modifier) -> Unit = { mod ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = mod
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Option A: Reduce Debt Faster", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${comparison.acceleratedMonthsToPayoff} mos to Debt-Free (Saves ${comparison.monthsSaved} mos)",
                            style = MonoFigureSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Guaranteed Interest Saved: ${formatCurrency(comparison.guaranteedInterestSaved, currency)}",
                            style = MonoFigureMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text("✓ Advantages: Risk-free return equal to avoided interest, faster cash-flow freedom, lower stress.", style = MaterialTheme.typography.bodySmall)
                        Text("⚠ Risks: Delays early investment compounding.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            val optionBCard: @Composable (Modifier) -> Unit = { mod ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = mod
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Option B: Invest Surplus & Keep Debt", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        val basePayoffLabel = if (!comparison.emiCoversMonthlyInterest && comparison.loanBalance > 0.0) {
                            "600+ mos (Non-amortizing)"
                        } else {
                            "${comparison.baselineMonthsToPayoff} mos"
                        }
                        Text(
                            text = "Debt Payoff: $basePayoffLabel (Interest ${formatCurrency(comparison.baselineTotalInterest, currency)})",
                            style = MonoFigureSmall
                        )
                        Text(
                            text = "Projected Invest Gain: ${formatCurrency(comparison.projectedInvestmentGain, currency)}",
                            style = MonoFigureMedium,
                            color = ChartInvestments
                        )
                        Text("✓ Advantages: Starts wealth compounding earlier; maintains liquidity if invested in liquid assets.", style = MaterialTheme.typography.bodySmall)
                        Text("⚠ Risks: Market returns may fall below ${String.format(Locale.US, "%.1f", comparison.loanAprPct)}% debt cost; higher risk.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (isDesktopView) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    optionACard(Modifier.weight(1f))
                    optionBCard(Modifier.weight(1f))
                }
            } else {
                optionACard(Modifier.fillMaxWidth())
                optionBCard(Modifier.fillMaxWidth())
            }

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val diffLabel = if (comparison.netOptionABenefitOverB >= 0) {
                        "Net Guaranteed Savings Advantage (Option A): +${formatCurrency(comparison.netOptionABenefitOverB, currency)}"
                    } else {
                        "Projected Return Spread (Option B, Non-Guaranteed): +${formatCurrency(-comparison.netOptionABenefitOverB, currency)}"
                    }
                    Text(diffLabel, style = MonoFigureSmall, fontWeight = FontWeight.Bold)
                    Text(comparison.recommendedLean, style = MaterialTheme.typography.bodySmall)
                }
            }

            Button(
                onClick = onExplainWithAi,
                enabled = !isLoadingAi,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explain_debt_invest_ai_button")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = "Analyze Trade-offs", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Analyze Trade-Offs with AI (6-Point Report)")
            }
        }
    }
}

@Composable
private fun ExplainableReportCard(
    report: ExplainableAdvisoryReport,
    isStale: Boolean,
    onDismiss: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = report.headline,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss) { Text("Close") }
            }
            if (isStale) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Simulator numbers changed since this AI report was generated. Tap Explain/Analyze again to refresh.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            HorizontalDivider()
            ExplainLine("1. Why This Suggestion Was Generated", report.whyGenerated)
            ExplainLine("2. Benefits", report.benefits)
            ExplainLine("3. Risks & Downside Notes", report.risks)
            ExplainLine("4. Assumptions Used", report.assumptions)
            ExplainLine("5. Alternative Options", report.alternatives)
            ExplainLine("6. Impact on Long-Term Goals", report.longTermGoalImpact)
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("Educational Takeaway", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(report.educationalTakeaway, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun ExplainLine(label: String, content: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Text(
            text = content,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}
