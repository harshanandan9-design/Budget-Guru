package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AdvisoryCalculator
import com.example.model.AdvisoryProfileConfig
import com.example.model.EducationLesson
import com.example.model.InvestmentReadinessBreakdown
import com.example.model.RiskTolerance
import com.example.ui.components.LinearAllocationBar
import com.example.ui.components.ScoreGaugeRing
import com.example.ui.theme.MonoFigureSmall
import com.example.viewmodel.FinanceOsUiState

@Composable
fun InvestorLearnScreen(
    state: FinanceOsUiState.Ready,
    advisoryConfig: AdvisoryProfileConfig,
    isDesktopView: Boolean,
    onUpdateAdvisoryConfig: (AdvisoryProfileConfig) -> Unit,
    onAskGuruLesson: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val readiness = remember(state.profile, state.metrics, state.goals, advisoryConfig) {
        AdvisoryCalculator.computeInvestmentReadiness(
            profile = state.profile,
            metrics = state.metrics,
            goals = state.goals,
            config = advisoryConfig
        )
    }

    val lessons = remember(state.profile, state.metrics, advisoryConfig) {
        AdvisoryCalculator.buildEducationLessons(
            profile = state.profile,
            metrics = state.metrics,
            config = advisoryConfig
        )
    }

    val maxContainerWidth = if (isDesktopView) 1280.dp else 680.dp

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (isDesktopView) {
            item(key = "desktop_learn_grid") {
                Row(
                    modifier = Modifier
                        .widthIn(max = maxContainerWidth)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        InvestmentReadinessCard(readiness)
                        RiskAndDiversificationCard(
                            config = advisoryConfig,
                            onUpdateConfig = onUpdateAdvisoryConfig
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        UnderstandBeforeInvestingCard(
                            config = advisoryConfig,
                            onUpdateConfig = onUpdateAdvisoryConfig,
                            onAskGuru = onAskGuruLesson
                        )
                        GoldenRulesCard()
                    }
                }
            }
        } else {
            item(key = "mobile_readiness_card") {
                Column(modifier = Modifier.widthIn(max = maxContainerWidth).fillMaxWidth()) {
                    InvestmentReadinessCard(readiness)
                }
            }
            item(key = "mobile_risk_card") {
                Column(modifier = Modifier.widthIn(max = maxContainerWidth).fillMaxWidth()) {
                    RiskAndDiversificationCard(
                        config = advisoryConfig,
                        onUpdateConfig = onUpdateAdvisoryConfig
                    )
                }
            }
            item(key = "mobile_understand_card") {
                Column(modifier = Modifier.widthIn(max = maxContainerWidth).fillMaxWidth()) {
                    UnderstandBeforeInvestingCard(
                        config = advisoryConfig,
                        onUpdateConfig = onUpdateAdvisoryConfig,
                        onAskGuru = onAskGuruLesson
                    )
                }
            }
            item(key = "mobile_golden_rules_card") {
                Column(modifier = Modifier.widthIn(max = maxContainerWidth).fillMaxWidth()) {
                    GoldenRulesCard()
                }
            }
        }

        item(key = "educational_mode_card") {
            Column(modifier = Modifier.widthIn(max = maxContainerWidth).fillMaxWidth()) {
                EducationalModeCard(
                    lessons = lessons,
                    onAskGuruLesson = onAskGuruLesson
                )
            }
        }
    }
}

@Composable
private fun InvestmentReadinessCard(readiness: InvestmentReadinessBreakdown) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ScoreGaugeRing(
                    score = readiness.overallScore,
                    label = "Ready",
                    accentColor = if (readiness.overallScore >= 75) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.tertiary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Investment Readiness Score", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = readiness.verdictLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = readiness.nextBestStep,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            PillarBar("1. Emergency Fund", readiness.emergencyFundScore)
            PillarBar("2. Debt Levels", readiness.debtLevelScore)
            PillarBar("3. Cash Flow Surplus", readiness.cashFlowScore)
            PillarBar("4. Goal Clarity", readiness.goalClarityScore)
            PillarBar("5. Risk Understanding", readiness.riskUnderstandingScore)
        }
    }
}

@Composable
private fun PillarBar(label: String, score: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text("$score / 100", style = MonoFigureSmall)
        }
        LinearAllocationBar(
            progress = score / 100f,
            color = if (score >= 75) MaterialTheme.colorScheme.primary
            else if (score >= 50) MaterialTheme.colorScheme.tertiary
            else MaterialTheme.colorScheme.error
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RiskAndDiversificationCard(
    config: AdvisoryProfileConfig,
    onUpdateConfig: (AdvisoryProfileConfig) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Shield, contentDescription = "Risk Assessment", tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Risk Assessment & Diversification", style = MaterialTheme.typography.titleMedium)
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RiskTolerance.entries.forEach { risk ->
                    FilterChip(
                        selected = config.riskTolerance == risk,
                        onClick = { onUpdateConfig(config.copy(riskTolerance = risk)) },
                        label = { Text(risk.label) },
                        modifier = Modifier.testTag("risk_chip_${risk.name.lowercase()}")
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(config.riskTolerance.summary, style = MaterialTheme.typography.titleSmall)
                    Text(config.riskTolerance.equityGuidance, style = MaterialTheme.typography.bodySmall)
                }
            }

            Text(
                text = "Diversification Guardrails: Never concentrate wealth into one asset or sector. Match short horizons (<3 yrs) to cash/liquid reserves and long horizons (5+ yrs) to broad diversified allocations.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UnderstandBeforeInvestingCard(
    config: AdvisoryProfileConfig,
    onUpdateConfig: (AdvisoryProfileConfig) -> Unit,
    onAskGuru: (String) -> Unit
) {
    val checks = config.understandingChecksCount
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = "Understand First", tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Understand Before Investing ($checks/4)", style = MaterialTheme.typography.titleMedium)
            }

            CheckSwitch("1. Do you understand how the asset works?", config.understoodAssetPurpose) {
                onUpdateConfig(config.copy(understoodAssetPurpose = it))
            }
            CheckSwitch("2. Do you know how it generates returns?", config.understoodReturnSource) {
                onUpdateConfig(config.copy(understoodReturnSource = it))
            }
            CheckSwitch("3. Do you know the key risks & volatility?", config.understoodDownsideRisk) {
                onUpdateConfig(config.copy(understoodDownsideRisk = it))
            }
            CheckSwitch("4. Can you survive a worst-case scenario?", config.understoodWorstCase) {
                onUpdateConfig(config.copy(understoodWorstCase = it))
            }

            if (checks < 3) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = "Learn first", tint = MaterialTheme.colorScheme.onErrorContainer)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Recommendation: Learn First",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Never put money into products you don't clearly understand. Review the lessons below or ask Budget Guru first.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
                FilledTonalButton(
                    onClick = {
                        onAskGuru("I want to understand an investment option safely before risking money. Walk me through return sources, downside risks, and worst-case scenarios.")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Psychology, contentDescription = "Ask Guru", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Learn First with AI Guru")
                }
            }
        }
    }
}

@Composable
private fun CheckSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun GoldenRulesCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Golden Rules of Wealth Discipline", style = MaterialTheme.typography.titleMedium)
            Text("✅ Protect downside first • Keep emergency reserves • Prioritize high-APR debt • Diversify • Think long term • Focus on goals", style = MaterialTheme.typography.bodySmall)
            Text("❌ Never guarantee returns • Never promote speculation • Never borrow to invest • Never follow hype or products you don't understand", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun EducationalModeCard(
    lessons: List<EducationLesson>,
    onAskGuruLesson: (String) -> Unit
) {
    var expandedId by remember { mutableStateOf<String?>(lessons.firstOrNull()?.id) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.School, contentDescription = "Educational Mode", tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("Educational Mode (7 Core Pillars)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Build lifelong financial decision-making skill",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            lessons.forEachIndexed { idx, lesson ->
                if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                val isExpanded = expandedId == lesson.id
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedId = if (isExpanded) null else lesson.id }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(lesson.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(lesson.tag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Icon(
                            imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = "Toggle lesson"
                        )
                    }
                    AnimatedVisibility(visible = isExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Principle: ${lesson.corePrinciple}", style = MaterialTheme.typography.bodySmall)
                            Text("Your Numbers: ${lesson.actionableRule}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            Text("Avoid Mistake: ${lesson.commonMistake}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            FilledTonalButton(
                                onClick = { onAskGuruLesson(lesson.guruPrompt) },
                                modifier = Modifier.testTag("ask_guru_lesson_${lesson.id}")
                            ) {
                                Icon(Icons.Filled.Psychology, contentDescription = "Teach me", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ask AI Guru to Teach Me")
                            }
                        }
                    }
                }
            }
        }
    }
}
