package com.example.ui.screens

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
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.FinanceCalculator
import com.example.model.DECIMAL_INPUT_REGEX
import com.example.model.PurchaseClassification
import com.example.model.PurchaseOutcome
import com.example.model.PurchaseVerdict
import com.example.model.formatCurrency
import com.example.ui.theme.MonoFigureMedium
import com.example.ui.theme.MonoFigureSmall
import com.example.viewmodel.AiConnectionState
import com.example.viewmodel.FinanceOsUiState
import com.example.viewmodel.PurchaseAdvisorState
import com.example.viewmodel.PurchaseDraftState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PurchaseAdvisorScreen(
    state: FinanceOsUiState.Ready,
    advisorState: PurchaseAdvisorState,
    draft: PurchaseDraftState,
    aiConnectionState: AiConnectionState = AiConnectionState.NotConfigured,
    isDesktopView: Boolean = false,
    onOpenAiSetup: () -> Unit = {},
    onUpdateDraft: ((PurchaseDraftState) -> PurchaseDraftState) -> Unit,
    onEvaluate: (
        itemName: String,
        cost: Double,
        classification: PurchaseClassification,
        improvesIncome: Boolean,
        improvesProductivity: Boolean,
        alignsWithGoals: Boolean,
        canWait30Days: Boolean,
        contextNote: String
    ) -> Unit,
    onActOnVerdict: (PurchaseOutcome) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = state.profile.currencyCode
    val hourlyEarnings = state.metrics.hourlyEarnings

    var validationError by remember { mutableStateOf<String?>(null) }

    val cost = draft.costText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val hoursRequired = FinanceCalculator.hoursOfWorkRequired(cost, hourlyEarnings)

    val advisorFormCard: @Composable (Modifier) -> Unit = { mod ->
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = mod
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("AI Purchase Advisor", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Pause before every major purchase. See true Hours of Work Required & get a reality check.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = draft.itemName,
                    onValueChange = { value ->
                        onUpdateDraft { it.copy(itemName = value) }
                        validationError = null
                    },
                    label = { Text("What do you want to buy?") },
                    placeholder = { Text("e.g., Laptop, Noise-Cancelling Headphones") },
                    singleLine = true,
                    isError = validationError != null && draft.itemName.isBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("advisor_item_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = draft.costText,
                    onValueChange = { value ->
                        if (value.matches(DECIMAL_INPUT_REGEX)) {
                            onUpdateDraft { it.copy(costText = value) }
                            validationError = null
                        }
                    },
                    label = { Text("Price ($currency)") },
                    placeholder = { Text("e.g., 80000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = validationError != null && cost <= 0.0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("advisor_cost_input")
                )

                // Live Hours of Work Required Preview
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.AccessTime,
                            contentDescription = "Hours of work",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Hours of Work Required",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = if (hourlyEarnings > 0.0) {
                                    String.format(Locale.US, "%.1f Hours of Work", hoursRequired)
                                } else {
                                    "Set monthly income to compute work hours"
                                },
                                style = MonoFigureMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            if (hourlyEarnings > 0.0) {
                                Text(
                                    text = "Based on ${formatCurrency(hourlyEarnings, currency)}/hr earnings",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text("1. Is it a Need, Useful, Want, or Luxury?", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PurchaseClassification.entries.forEach { item ->
                        FilterChip(
                            selected = draft.classification == item,
                            onClick = { onUpdateDraft { it.copy(classification = item) } },
                            label = { Text(item.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                AdvisorToggleRow("2. Does it improve income?", draft.improvesIncome) { v ->
                    onUpdateDraft { it.copy(improvesIncome = v) }
                }
                AdvisorToggleRow("3. Does it improve productivity?", draft.improvesProductivity) { v ->
                    onUpdateDraft { it.copy(improvesProductivity = v) }
                }
                AdvisorToggleRow("4. Does it align with your goals?", draft.alignsWithGoals) { v ->
                    onUpdateDraft { it.copy(alignsWithGoals = v) }
                }
                AdvisorToggleRow("5. Can it wait 30 days?", draft.canWait30Days) { v ->
                    onUpdateDraft { it.copy(canWait30Days = v) }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = draft.contextNote,
                    onValueChange = { v -> onUpdateDraft { it.copy(contextNote = v) } },
                    label = { Text("Feeling / Sale / FOMO Context (Optional)") },
                    placeholder = { Text("e.g., Flash sale ending tonight, feeling stressed...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                validationError?.let { err ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        val cleanName = draft.itemName.trim()
                        when {
                            cleanName.isBlank() -> validationError = "Enter what you want to buy before evaluating."
                            cleanName.length > 80 -> validationError = "Item name must be 80 characters or fewer."
                            cost <= 0.0 -> validationError = "Enter a valid price greater than 0."
                            cost > 1_000_000_000.0 -> validationError = "Maximum supported price is 1,000,000,000."
                            else -> {
                                validationError = null
                                onEvaluate(
                                    cleanName,
                                    cost,
                                    draft.classification,
                                    draft.improvesIncome,
                                    draft.improvesProductivity,
                                    draft.alignsWithGoals,
                                    draft.canWait30Days,
                                    draft.contextNote.trim()
                                )
                            }
                        }
                    },
                    enabled = advisorState !is PurchaseAdvisorState.Evaluating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("evaluate_purchase_button")
                ) {
                    if (advisorState is PurchaseAdvisorState.Evaluating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Evaluating...")
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "Evaluate")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Evaluate with AI Purchase Advisor")
                    }
                }
            }
        }
    }

    val outputAndLogColumn: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (advisorState) {
                PurchaseAdvisorState.Idle -> {
                    if (isDesktopView) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text("Pre-Purchase Reality Check", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Fill in an item and price on the left to get an AI verdict (Buy Now ✅, Delay ⏳, Save First 💰, or Avoid ❌), FOMO detection, and your work-hour cost.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                PurchaseAdvisorState.Evaluating -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(14.dp))
                            Text("Checking cost vs value, FOMO traps & goals...")
                        }
                    }
                }
                is PurchaseAdvisorState.Error -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(advisorState.message, color = MaterialTheme.colorScheme.onErrorContainer)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onOpenAiSetup) {
                                    Text("Attach / Repair AI")
                                }
                                TextButton(onClick = onReset) { Text("Dismiss") }
                            }
                        }
                    }
                }
                is PurchaseAdvisorState.ResultReady -> {
                    val advice = advisorState.advice
                    val verdictBg = when (advice.verdict) {
                        PurchaseVerdict.BUY_NOW -> MaterialTheme.colorScheme.primaryContainer
                        PurchaseVerdict.DELAY, PurchaseVerdict.SAVE_FIRST -> MaterialTheme.colorScheme.tertiaryContainer
                        PurchaseVerdict.AVOID -> MaterialTheme.colorScheme.errorContainer
                    }
                    val verdictFg = when (advice.verdict) {
                        PurchaseVerdict.BUY_NOW -> MaterialTheme.colorScheme.onPrimaryContainer
                        PurchaseVerdict.DELAY, PurchaseVerdict.SAVE_FIRST -> MaterialTheme.colorScheme.onTertiaryContainer
                        PurchaseVerdict.AVOID -> MaterialTheme.colorScheme.onErrorContainer
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = verdictBg),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "${advice.verdict.emoji} ${advice.verdict.label}",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = verdictFg
                            )
                            Text(
                                text = "${advisorState.itemName} • ${formatCurrency(advisorState.cost, currency)}",
                                style = MonoFigureSmall,
                                color = verdictFg.copy(alpha = 0.85f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = advice.headline,
                                style = MaterialTheme.typography.titleMedium,
                                color = verdictFg
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(10.dp))

                            AdviceDetail("Cost vs Value", advice.costVsValue, verdictFg)
                            if (advice.realityCheck.isNotBlank()) {
                                AdviceDetail("Reality Check (Evidence)", advice.realityCheck, verdictFg)
                            }
                            if (advice.opportunityCost.isNotBlank()) {
                                AdviceDetail("Opportunity Cost (What You Sacrifice)", advice.opportunityCost, verdictFg)
                            }
                            AdviceDetail("FOMO & Marketing Check", advice.fomoTrapAnalysis, verdictFg)
                            AdviceDetail("Cooling Period", advice.coolingPeriodAdvice, verdictFg)
                            AdviceDetail("Goal Impact", advice.goalImpact, verdictFg)

                            Spacer(modifier = Modifier.height(14.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Button(
                                    onClick = {
                                        validationError = null
                                        onActOnVerdict(PurchaseOutcome.RESISTED)
                                    },
                                    modifier = Modifier.testTag("resist_impulse_button")
                                ) {
                                    Icon(Icons.Filled.Block, contentDescription = "Resist", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Resist Buy (+45 XP)")
                                }
                                OutlinedButton(onClick = {
                                    validationError = null
                                    onActOnVerdict(PurchaseOutcome.SAVED_LATER)
                                }) {
                                    Icon(Icons.Filled.BookmarkAdd, contentDescription = "Save for Later", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save for Later")
                                }
                                TextButton(onClick = {
                                    validationError = null
                                    onActOnVerdict(PurchaseOutcome.BOUGHT)
                                }) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = "Mark bought", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("I Bought It")
                                }
                            }
                        }
                    }
                }
            }

            if (state.purchaseChecks.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Purchase Decision Log", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        state.purchaseChecks.take(10).forEachIndexed { index, record ->
                            if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${record.verdictEnum().emoji} ${record.itemName}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "${formatCurrency(record.cost, currency)} • ${String.format(Locale.US, "%.1f", record.hoursOfWork)} hrs • ${record.outcomeEnum().label}",
                                        style = MonoFigureSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val maxContainerWidth = if (isDesktopView) 1280.dp else 680.dp

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (aiConnectionState !is AiConnectionState.Connected) {
            item(key = "purchase_ai_status_banner") {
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
            item(key = "desktop_advisor_split") {
                Row(
                    modifier = Modifier
                        .widthIn(max = maxContainerWidth)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    advisorFormCard(Modifier.weight(1f))
                    outputAndLogColumn(Modifier.weight(1f))
                }
            }
        } else {
            item(key = "mobile_advisor_form") {
                advisorFormCard(
                    Modifier
                        .widthIn(max = maxContainerWidth)
                        .fillMaxWidth()
                )
            }
            item(key = "mobile_advisor_output_and_log") {
                outputAndLogColumn(
                    Modifier
                        .widthIn(max = maxContainerWidth)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun AdvisorToggleRow(
    question: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(question, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AdviceDetail(label: String, text: String, color: Color) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = color)
        Text(text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}
