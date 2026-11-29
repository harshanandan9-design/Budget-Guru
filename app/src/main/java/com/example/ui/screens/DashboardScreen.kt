package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.AdvisoryCalculator
import com.example.model.AdvisoryProfileConfig
import com.example.model.DECIMAL_INPUT_REGEX
import com.example.model.DashboardInsights
import com.example.model.FinanceDashboardMetrics
import com.example.model.GoalType
import com.example.model.INTEGER_INPUT_REGEX
import com.example.model.WealthGoal
import com.example.model.formatCurrency
import com.example.ui.components.CashFlowDonutChart
import com.example.ui.components.LegendRow
import com.example.ui.components.LinearAllocationBar
import com.example.ui.components.ScoreGaugeRing
import com.example.ui.theme.ChartCommitments
import com.example.ui.theme.ChartDisposable
import com.example.ui.theme.ChartInvestments
import com.example.ui.theme.ChartSavings
import com.example.ui.theme.MonoFigureLarge
import com.example.ui.theme.MonoFigureMedium
import com.example.ui.theme.MonoFigureSmall
import com.example.viewmodel.AiConnectionState
import com.example.viewmodel.FinanceOsUiState
import com.example.viewmodel.InsightsState

@Composable
fun DashboardScreen(
    state: FinanceOsUiState.Ready,
    insightsState: InsightsState,
    aiConnectionState: AiConnectionState = AiConnectionState.NotConfigured,
    advisoryConfig: AdvisoryProfileConfig = AdvisoryProfileConfig(),
    isDesktopView: Boolean = false,
    onOpenSetupWizard: () -> Unit,
    onOpenAiSetup: () -> Unit = {},
    onOpenPurchaseAdvisor: () -> Unit,
    onOpenAdvisoryEngine: () -> Unit = {},
    onOpenLevelsProfile: () -> Unit,
    onRefreshInsights: () -> Unit,
    onDailyCheckIn: () -> Unit,
    onAddGoal: (String, GoalType, Double, Double, Long) -> Unit,
    onContributeGoal: (WealthGoal, Double) -> Unit,
    onDeleteGoal: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = state.profile
    val metrics = state.metrics
    val currency = profile.currencyCode
    val readiness = remember(profile, metrics, state.goals, advisoryConfig) {
        AdvisoryCalculator.computeInvestmentReadiness(profile, metrics, state.goals, advisoryConfig)
    }

    var showAddGoalDialog by remember { mutableStateOf(false) }
    var contributeTargetGoal by remember { mutableStateOf<WealthGoal?>(null) }

    val contentModifier = Modifier
        .widthIn(max = if (isDesktopView) 1280.dp else 680.dp)
        .fillMaxWidth()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "top_gamification_bar") {
            Row(
                modifier = contentModifier,
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .clickable(onClick = onOpenLevelsProfile)
                        .testTag("level_pill_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Bolt,
                            contentDescription = "Guru Level",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Lvl ${metrics.level.levelNumber} • ${metrics.level.title} (${profile.xp} XP)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                FilledTonalButton(
                    onClick = onDailyCheckIn,
                    modifier = Modifier.testTag("daily_checkin_button")
                ) {
                    Icon(
                        Icons.Filled.LocalFireDepartment,
                        contentDescription = "Streak",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("${profile.streakDays}d Streak")
                }
            }
        }

        if (!profile.onboardingCompleted || metrics.totalIncome <= 0.0) {
            item(key = "onboarding_banner") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    ),
                    modifier = contentModifier
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Launch Your 5-Step Money OS",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "Set Income, Commitments, Savings & Investments in 60 seconds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = onOpenSetupWizard,
                            modifier = Modifier.testTag("launch_wizard_button")
                        ) {
                            Text("Start")
                        }
                    }
                }
            }
        }

        if (isDesktopView) {
            item(key = "desktop_bento_row_1") {
                Row(
                    modifier = contentModifier,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    FinancialHealthCard(
                        metrics = metrics,
                        currency = currency,
                        readinessScore = readiness.overallScore,
                        readinessVerdict = readiness.verdictLabel,
                        onOpenSetupWizard = onOpenSetupWizard,
                        onOpenPurchaseAdvisor = onOpenPurchaseAdvisor,
                        onOpenAdvisoryEngine = onOpenAdvisoryEngine,
                        modifier = Modifier.weight(1.15f)
                    )

                    Column(
                        modifier = Modifier.weight(0.85f),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        NetWorthCard(
                            metrics = metrics,
                            currency = currency,
                            modifier = Modifier.fillMaxWidth()
                        )
                        DisciplineScoreCard(
                            metrics = metrics,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item(key = "desktop_bento_row_2") {
                Row(
                    modifier = contentModifier,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    AiInsightsCard(
                        insightsState = insightsState,
                        aiConnectionState = aiConnectionState,
                        onOpenAiSetup = onOpenAiSetup,
                        onRefreshInsights = onRefreshInsights,
                        modifier = Modifier.weight(1f)
                    )
                    GoalsProgressCard(
                        goals = state.goals,
                        currency = currency,
                        onOpenAddGoal = { showAddGoalDialog = true },
                        onContributeGoal = { contributeTargetGoal = it },
                        onDeleteGoal = onDeleteGoal,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            item(key = "health_card") {
                FinancialHealthCard(
                    metrics = metrics,
                    currency = currency,
                    readinessScore = readiness.overallScore,
                    readinessVerdict = readiness.verdictLabel,
                    onOpenSetupWizard = onOpenSetupWizard,
                    onOpenPurchaseAdvisor = onOpenPurchaseAdvisor,
                    onOpenAdvisoryEngine = onOpenAdvisoryEngine,
                    modifier = contentModifier
                )
            }

            item(key = "net_worth_discipline_row") {
                Row(
                    modifier = contentModifier,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NetWorthCard(
                        metrics = metrics,
                        currency = currency,
                        modifier = Modifier.weight(1f)
                    )
                    DisciplineScoreCard(
                        metrics = metrics,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "ai_insights_card") {
                AiInsightsCard(
                    insightsState = insightsState,
                    aiConnectionState = aiConnectionState,
                    onOpenAiSetup = onOpenAiSetup,
                    onRefreshInsights = onRefreshInsights,
                    modifier = contentModifier
                )
            }

            item(key = "goals_progress_card") {
                GoalsProgressCard(
                    goals = state.goals,
                    currency = currency,
                    onOpenAddGoal = { showAddGoalDialog = true },
                    onContributeGoal = { contributeTargetGoal = it },
                    onDeleteGoal = onDeleteGoal,
                    modifier = contentModifier
                )
            }
        }
    }

    if (showAddGoalDialog) {
        AddGoalDialog(
            onDismiss = { showAddGoalDialog = false },
            onSave = { title, type, target, current, year ->
                onAddGoal(title, type, target, current, year)
                showAddGoalDialog = false
            }
        )
    }

    contributeTargetGoal?.let { goal ->
        ContributeAmountDialog(
            title = "Add Funds to ${goal.title}",
            onDismiss = { contributeTargetGoal = null },
            onConfirm = { amount ->
                onContributeGoal(goal, amount)
                contributeTargetGoal = null
            }
        )
    }
}

@Composable
private fun FinancialHealthCard(
    metrics: FinanceDashboardMetrics,
    currency: String,
    readinessScore: Int,
    readinessVerdict: String,
    onOpenSetupWizard: () -> Unit,
    onOpenPurchaseAdvisor: () -> Unit,
    onOpenAdvisoryEngine: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Disposable Income",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatCurrency(metrics.disposableIncome, currency),
                        style = MonoFigureLarge,
                        color = if (metrics.disposableIncome >= 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                }
                IconButton(
                    onClick = onOpenSetupWizard,
                    modifier = Modifier.testTag("edit_cashflow_wizard_button")
                ) {
                    Icon(Icons.Filled.Tune, contentDescription = "Edit 5-Step Cash Flow")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CashFlowDonutChart(
                    commitments = metrics.totalCommitments,
                    savings = metrics.totalMonthlySavings,
                    investments = metrics.totalMonthlyInvestments,
                    disposable = metrics.disposableIncome,
                    centerTitle = "Income",
                    centerValue = formatCurrency(metrics.totalIncome, currency)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LegendRow(
                        color = MaterialTheme.colorScheme.primary,
                        label = "Income",
                        value = formatCurrency(metrics.totalIncome, currency)
                    )
                    LegendRow(
                        color = ChartCommitments,
                        label = "Commitments",
                        value = formatCurrency(metrics.totalCommitments, currency)
                    )
                    LegendRow(
                        color = ChartSavings,
                        label = "Savings",
                        value = formatCurrency(metrics.totalMonthlySavings, currency)
                    )
                    LegendRow(
                        color = ChartInvestments,
                        label = "Investments",
                        value = formatCurrency(metrics.totalMonthlyInvestments, currency)
                    )
                    LegendRow(
                        color = ChartDisposable,
                        label = "Disposable",
                        value = formatCurrency(metrics.disposableIncome, currency)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            FilledTonalButton(
                onClick = onOpenPurchaseAdvisor,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_purchase_advisor_button")
            ) {
                Icon(Icons.Filled.ShoppingBag, contentDescription = "Check purchase")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Before You Buy: Check with AI Advisor")
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenAdvisoryEngine,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_advisory_engine_button")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = "Advisory Engine", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Debt vs Invest & Surplus Plan • Ready $readinessScore/100")
            }
        }
    }
}

@Composable
private fun NetWorthCard(
    metrics: FinanceDashboardMetrics,
    currency: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Net Worth",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = formatCurrency(metrics.netWorth, currency),
                style = MonoFigureMedium,
                color = if (metrics.netWorth >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Assets: ${formatCurrency(metrics.totalAssets, currency)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Debt: ${formatCurrency(metrics.totalLiabilities, currency)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Hourly: ${formatCurrency(metrics.hourlyEarnings, currency)}/hr",
                style = MonoFigureSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun DisciplineScoreCard(
    metrics: FinanceDashboardMetrics,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Discipline Score",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            ScoreGaugeRing(
                score = metrics.disciplineScore,
                label = "/ 100",
                accentColor = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Budget ${metrics.budgetComplianceScore}% • Save ${metrics.savingConsistencyScore}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Invest ${metrics.investmentConsistencyScore}% • Impulse ${metrics.impulseAvoidanceScore}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AiInsightsCard(
    insightsState: InsightsState,
    aiConnectionState: AiConnectionState,
    onOpenAiSetup: () -> Unit,
    onRefreshInsights: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.AutoAwesome,
                        contentDescription = "AI Insights",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "AI Guru Insights",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                IconButton(
                    onClick = onRefreshInsights,
                    enabled = insightsState !is InsightsState.Loading,
                    modifier = Modifier.testTag("refresh_insights_button")
                ) {
                    if (insightsState is InsightsState.Loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh AI Insights")
                    }
                }
            }

            if (aiConnectionState !is AiConnectionState.Connected) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = if (aiConnectionState is AiConnectionState.Broken) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (aiConnectionState) {
                                    is AiConnectionState.Broken -> aiConnectionState.title
                                    else -> "Attach Your Personal AI Key"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = when (aiConnectionState) {
                                    is AiConnectionState.Broken -> aiConnectionState.guidance
                                    else -> "Uses your own Google AI Studio key (free tier available)."
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(onClick = onOpenAiSetup) {
                            Text(if (aiConnectionState is AiConnectionState.Broken) "Fix AI" else "Setup")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (insightsState) {
                InsightsState.Idle -> {
                    Text(
                        text = "Add your monthly cash flow or tap refresh to receive 5 personalized AI insights.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                InsightsState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Budget Guru is analyzing your numbers...", style = MaterialTheme.typography.bodySmall)
                    }
                }
                is InsightsState.Error -> {
                    Text(
                        text = insightsState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onRefreshInsights) { Text("Retry") }
                        TextButton(onClick = onOpenAiSetup) { Text("AI Setup / Repair") }
                    }
                }
                is InsightsState.Success -> {
                    val ins: DashboardInsights = insightsState.insights
                    InsightRow(Icons.Filled.Psychology, "1. Financial Observation", ins.observation, MaterialTheme.colorScheme.primary)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    InsightRow(Icons.Filled.Warning, "2. Risk Alert", ins.riskAlert, MaterialTheme.colorScheme.error)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    InsightRow(Icons.Filled.Lightbulb, "3. Opportunity", ins.opportunity, ChartSavings)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    InsightRow(Icons.Filled.CheckCircle, "4. Discipline Reminder", ins.disciplineReminder, MaterialTheme.colorScheme.tertiary)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    InsightRow(Icons.Filled.Bolt, "5. Motivation Message", ins.motivationMessage, MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun GoalsProgressCard(
    goals: List<WealthGoal>,
    currency: String,
    onOpenAddGoal: () -> Unit,
    onContributeGoal: (WealthGoal) -> Unit,
    onDeleteGoal: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Flag, contentDescription = "Goals", tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Goal Progress", style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(
                    onClick = onOpenAddGoal,
                    modifier = Modifier.testTag("add_goal_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add Goal", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Goal")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (goals.isEmpty()) {
                Text(
                    text = "Track milestones like House, Car, Travel, Startup, or Retirement to see live wealth progress.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                goals.forEachIndexed { index, goal ->
                    if (index > 0) Spacer(modifier = Modifier.height(12.dp))
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${goal.title} (${goal.goalTypeEnum().label} • ${goal.targetYear})",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${formatCurrency(goal.currentAmount, currency)} / ${formatCurrency(goal.targetAmount, currency)}",
                                    style = MonoFigureSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { onContributeGoal(goal) }) {
                                Text("+ Fund")
                            }
                            IconButton(onClick = { onDeleteGoal(goal.id) }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete goal",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        LinearAllocationBar(
                            progress = goal.progressFraction,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightRow(
    icon: ImageVector,
    label: String,
    text: String,
    tint: Color
) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = tint)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddGoalDialog(
    onDismiss: () -> Unit,
    onSave: (String, GoalType, Double, Double, Long) -> Unit
) {
    var selectedType by remember { mutableStateOf(GoalType.HOUSE) }
    var title by remember { mutableStateOf("Dream Home Fund") }
    var targetText by remember { mutableStateOf("1500000") }
    var currentText by remember { mutableStateOf("100000") }
    var yearText by remember { mutableStateOf("2030") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Wealth Goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GoalType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = {
                                selectedType = type
                                title = "${type.label} Goal"
                                errorText = null
                            },
                            label = { Text(type.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorText = null
                    },
                    label = { Text("Goal Name") },
                    singleLine = true,
                    isError = errorText != null && title.isBlank()
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = {
                        if (it.matches(DECIMAL_INPUT_REGEX)) {
                            targetText = it
                            errorText = null
                        }
                    },
                    label = { Text("Target Amount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = errorText != null && (targetText.toDoubleOrNull() ?: 0.0) <= 0.0
                )
                OutlinedTextField(
                    value = currentText,
                    onValueChange = { if (it.matches(DECIMAL_INPUT_REGEX)) currentText = it },
                    label = { Text("Saved So Far") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = yearText,
                    onValueChange = { if (it.matches(INTEGER_INPUT_REGEX)) yearText = it },
                    label = { Text("Target Year (2025-2100)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val cleanTitle = title.trim()
                val target = targetText.toDoubleOrNull() ?: 0.0
                val current = currentText.toDoubleOrNull() ?: 0.0
                val year = yearText.toLongOrNull()
                when {
                    cleanTitle.isBlank() -> errorText = "Please enter a goal name."
                    cleanTitle.length > 80 -> errorText = "Goal name must be 80 characters or fewer."
                    target <= 0.0 -> errorText = "Target amount must be greater than 0."
                    target > 10_000_000_000.0 || current > 10_000_000_000.0 ->
                        errorText = "Amounts cannot exceed 10,000,000,000."
                    year == null || year !in 2025L..2100L ->
                        errorText = "Target year must be between 2025 and 2100."
                    else -> onSave(cleanTitle, selectedType, target, current, year)
                }
            }) {
                Text("Save Goal")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ContributeAmountDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var amountText by remember { mutableStateOf("5000") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        if (it.matches(DECIMAL_INPUT_REGEX)) {
                            amountText = it
                            errorText = null
                        }
                    },
                    label = { Text("Contribution Amount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = errorText != null
                )
                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amountText.toDoubleOrNull() ?: 0.0
                when {
                    amt <= 0.0 -> errorText = "Enter an amount greater than 0."
                    amt > 10_000_000_000.0 -> errorText = "Contribution cannot exceed 10,000,000,000."
                    else -> onConfirm(amt)
                }
            }) {
                Text("Add")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
