package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.INTEGER_INPUT_REGEX
import com.example.model.formatCurrency
import com.example.ui.components.LinearAllocationBar
import com.example.ui.components.ScoreGaugeRing
import com.example.ui.theme.MonoFigureSmall
import com.example.viewmodel.AiConnectionState
import com.example.viewmodel.FinanceOsUiState
import com.example.viewmodel.GuruChatUiState
import com.example.viewmodel.SafetyPlanState
import java.util.Locale

@Composable
fun GuruAndSafetyScreen(
    state: FinanceOsUiState.Ready,
    chatState: GuruChatUiState,
    chatInput: String,
    safetyPlanState: SafetyPlanState,
    aiConnectionState: AiConnectionState = AiConnectionState.NotConfigured,
    isDesktopView: Boolean = false,
    onOpenAiSetup: () -> Unit = {},
    onChatInputChange: (String) -> Unit,
    onSendGuruMessage: (String) -> Unit,
    onUpdateUncertainty: (Long, Boolean, Boolean, Boolean, Double, Double) -> Unit,
    onGenerateSafetyPlan: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("AI Financial Guru", "Uncertainty Safety")

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (isDesktopView) {
            Row(
                modifier = Modifier
                    .widthIn(max = 1280.dp)
                    .fillMaxSize()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(bottom = 16.dp)
                ) {
                    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                        Text("AI Financial Guru", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        GuruChatSection(
                            chatState = chatState,
                            inputText = chatInput,
                            aiConnectionState = aiConnectionState,
                            onOpenAiSetup = onOpenAiSetup,
                            onInputChange = onChatInputChange,
                            onSendMessage = onSendGuruMessage,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                UncertaintyPlanningSection(
                    state = state,
                    safetyPlanState = safetyPlanState,
                    aiConnectionState = aiConnectionState,
                    onOpenAiSetup = onOpenAiSetup,
                    onUpdateUncertainty = onUpdateUncertainty,
                    onGenerateSafetyPlan = onGenerateSafetyPlan,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .padding(top = 12.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { index, title ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                            onClick = { selectedTab = index },
                            selected = selectedTab == index,
                            modifier = Modifier.testTag("guru_safety_tab_$index")
                        ) {
                            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Crossfade(
                    targetState = selectedTab,
                    animationSpec = tween(durationMillis = 150),
                    label = "guru_safety_transition",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    if (tab == 0) {
                        GuruChatSection(
                            chatState = chatState,
                            inputText = chatInput,
                            aiConnectionState = aiConnectionState,
                            onOpenAiSetup = onOpenAiSetup,
                            onInputChange = onChatInputChange,
                            onSendMessage = onSendGuruMessage,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        UncertaintyPlanningSection(
                            state = state,
                            safetyPlanState = safetyPlanState,
                            aiConnectionState = aiConnectionState,
                            onOpenAiSetup = onOpenAiSetup,
                            onUpdateUncertainty = onUpdateUncertainty,
                            onGenerateSafetyPlan = onGenerateSafetyPlan,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuruChatSection(
    chatState: GuruChatUiState,
    inputText: String,
    aiConnectionState: AiConnectionState,
    onOpenAiSetup: () -> Unit,
    onInputChange: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val quickPrompts = listOf(
        "Stop me from an impulse buy!",
        "Is this flash sale a FOMO trap?",
        "How can I save 20% more?",
        "Build my investing discipline"
    )

    val submitMessage: () -> Unit = {
        val toSend = inputText.trim()
        if (toSend.isNotEmpty() && !chatState.isStreaming) {
            onInputChange("")
            onSendMessage(toSend)
        }
    }

    LaunchedEffect(chatState.messages.size, chatState.streamingReply?.length, chatState.error) {
        val totalItems = 1 + chatState.messages.size +
            (if (chatState.streamingReply != null) 1 else 0) +
            (if (chatState.error != null) 1 else 0)
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (aiConnectionState !is AiConnectionState.Connected) {
            PersonalAiBanner(
                aiConnectionState = aiConnectionState,
                onOpenAiSetup = onOpenAiSetup,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "quick_prompts") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickPrompts.forEach { prompt ->
                        SuggestionChip(
                            onClick = { onSendMessage(prompt) },
                            enabled = !chatState.isStreaming,
                            label = { Text(prompt) }
                        )
                    }
                }
            }

            items(chatState.messages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (msg.isUser) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        shape = RoundedCornerShape(18.dp),
                        tonalElevation = if (msg.isUser) 0.dp else 2.dp,
                        modifier = Modifier.widthIn(max = 520.dp)
                    ) {
                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (msg.isUser) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            if (chatState.streamingReply != null) {
                item(key = "streaming_reply") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        tonalElevation = 2.dp,
                        modifier = Modifier.widthIn(max = 520.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = chatState.streamingReply.ifBlank { "Budget Guru is thinking..." },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            if (chatState.error != null) {
                item(key = "chat_error") {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = chatState.error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            TextButton(onClick = onOpenAiSetup) {
                                Text("Attach / Repair AI Key")
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = onInputChange,
                placeholder = { Text("Ask Guru about spending, FOMO, or wealth...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submitMessage() }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("guru_chat_input")
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = submitMessage,
                enabled = inputText.isNotBlank() && !chatState.isStreaming,
                modifier = Modifier.testTag("guru_send_button")
            ) {
                if (chatState.isStreaming) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send to Guru")
                }
            }
        }
    }
}

@Composable
private fun UncertaintyPlanningSection(
    state: FinanceOsUiState.Ready,
    safetyPlanState: SafetyPlanState,
    aiConnectionState: AiConnectionState,
    onOpenAiSetup: () -> Unit,
    onUpdateUncertainty: (Long, Boolean, Boolean, Boolean, Double, Double) -> Unit,
    onGenerateSafetyPlan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = state.profile
    val metrics = state.metrics
    val currency = profile.currencyCode

    // Key remember strictly on uncertainty fields so unrelated XP/streak updates do not wipe edits
    var targetMonthsText by remember(
        profile.emergencyTargetMonths,
        profile.hasHealthInsurance,
        profile.hasTermLifeInsurance,
        profile.hasDisabilityCover,
        profile.healthCoverAmount,
        profile.termCoverAmount
    ) { mutableStateOf(profile.emergencyTargetMonths.toString()) }
    var hasHealth by remember(
        profile.emergencyTargetMonths,
        profile.hasHealthInsurance,
        profile.hasTermLifeInsurance,
        profile.hasDisabilityCover,
        profile.healthCoverAmount,
        profile.termCoverAmount
    ) { mutableStateOf(profile.hasHealthInsurance) }
    var hasTerm by remember(
        profile.emergencyTargetMonths,
        profile.hasHealthInsurance,
        profile.hasTermLifeInsurance,
        profile.hasDisabilityCover,
        profile.healthCoverAmount,
        profile.termCoverAmount
    ) { mutableStateOf(profile.hasTermLifeInsurance) }
    var hasDisability by remember(
        profile.emergencyTargetMonths,
        profile.hasHealthInsurance,
        profile.hasTermLifeInsurance,
        profile.hasDisabilityCover,
        profile.healthCoverAmount,
        profile.termCoverAmount
    ) { mutableStateOf(profile.hasDisabilityCover) }
    var healthCoverText by remember(
        profile.emergencyTargetMonths,
        profile.hasHealthInsurance,
        profile.hasTermLifeInsurance,
        profile.hasDisabilityCover,
        profile.healthCoverAmount,
        profile.termCoverAmount
    ) { mutableStateOf(profile.healthCoverAmount.toLong().toString()) }
    var termCoverText by remember(
        profile.emergencyTargetMonths,
        profile.hasHealthInsurance,
        profile.hasTermLifeInsurance,
        profile.hasDisabilityCover,
        profile.healthCoverAmount,
        profile.termCoverAmount
    ) { mutableStateOf(profile.termCoverAmount.toLong().toString()) }
    var safetyError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "safety_readiness_header") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ScoreGaugeRing(
                        score = metrics.readinessScore,
                        label = "Ready",
                        accentColor = if (metrics.readinessScore >= 75) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.tertiary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Uncertainty Readiness", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Emergency Fund: ${formatCurrency(metrics.emergencyFundBalance, currency)} (${String.format(Locale.US, "%.1f", metrics.emergencyCoverageMonths)} mos runway)",
                            style = MonoFigureSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Insurance: ${if (profile.hasHealthInsurance) "Health ✓" else "No Health"} • ${if (profile.hasTermLifeInsurance) "Term ✓" else "No Term"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 4 Uncertainty Scenarios
        item(key = "crisis_scenarios") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Shield, contentDescription = "Scenarios", tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("4 Crisis Readiness Scenarios", style = MaterialTheme.typography.titleMedium)
                    }
                    metrics.scenarioStatuses.forEach { scenario ->
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(scenario.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${scenario.readinessPct}% (${scenario.statusLabel})",
                                    style = MonoFigureSmall,
                                    color = if (scenario.readinessPct >= 75) MaterialTheme.colorScheme.primary
                                    else if (scenario.readinessPct >= 50) MaterialTheme.colorScheme.tertiary
                                    else MaterialTheme.colorScheme.error
                                )
                            }
                            Text(scenario.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearAllocationBar(
                                progress = scenario.readinessPct / 100f,
                                color = if (scenario.readinessPct >= 75) MaterialTheme.colorScheme.primary
                                else if (scenario.readinessPct >= 50) MaterialTheme.colorScheme.tertiary
                                else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        // Insurance & Target Runway Editor
        item(key = "insurance_editor") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, contentDescription = "Insurance", tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Safety & Insurance Status", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = targetMonthsText,
                        onValueChange = {
                            if (it.matches(INTEGER_INPUT_REGEX)) {
                                targetMonthsText = it
                                safetyError = null
                            }
                        },
                        label = { Text("Emergency Fund Target (Months, 1-36)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = safetyError != null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Health Insurance Active", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = hasHealth, onCheckedChange = { hasHealth = it })
                    }
                    if (hasHealth) {
                        OutlinedTextField(
                            value = healthCoverText,
                            onValueChange = { if (it.matches(INTEGER_INPUT_REGEX)) healthCoverText = it },
                            label = { Text("Health Cover Amount ($currency)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Term Life Insurance Active", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = hasTerm, onCheckedChange = { hasTerm = it })
                    }
                    if (hasTerm) {
                        OutlinedTextField(
                            value = termCoverText,
                            onValueChange = { if (it.matches(INTEGER_INPUT_REGEX)) termCoverText = it },
                            label = { Text("Term Cover Amount ($currency)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Income / Disability Protection", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = hasDisability, onCheckedChange = { hasDisability = it })
                    }
                    safetyError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = {
                            val months = targetMonthsText.toLongOrNull()
                            val hCover = healthCoverText.toDoubleOrNull() ?: 0.0
                            val tCover = termCoverText.toDoubleOrNull() ?: 0.0
                            when {
                                months == null || months !in 1L..36L ->
                                    safetyError = "Enter an emergency fund target between 1 and 36 months."
                                hCover > 1_000_000_000.0 || tCover > 1_000_000_000.0 ->
                                    safetyError = "Insurance cover amounts cannot exceed 1,000,000,000."
                                else -> {
                                    safetyError = null
                                    onUpdateUncertainty(
                                        months,
                                        hasHealth,
                                        hasTerm,
                                        hasDisability,
                                        hCover,
                                        tCover
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_safety_status_button")
                    ) {
                        Text("Save Safety Status")
                    }
                }
            }
        }

        // AI Safety Action Plan
        item(key = "ai_safety_action_plan") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "AI Safety Plan", tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("AI Uncertainty Action Plan", style = MaterialTheme.typography.titleMedium)
                    }

                    when (safetyPlanState) {
                        SafetyPlanState.Idle -> {
                            Text(
                                text = "Get tailored AI recommendations to strengthen your emergency runway and insurance gaps.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SafetyPlanState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Evaluating crisis resilience...")
                            }
                        }
                        is SafetyPlanState.Error -> {
                            Text(safetyPlanState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = onOpenAiSetup) {
                                Text("Attach / Repair AI Key")
                            }
                        }
                        is SafetyPlanState.Success -> {
                            Text(
                                text = safetyPlanState.plan,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Normal)
                            )
                        }
                    }

                    if (aiConnectionState !is AiConnectionState.Connected && safetyPlanState !is SafetyPlanState.Error) {
                        PersonalAiBanner(
                            aiConnectionState = aiConnectionState,
                            onOpenAiSetup = onOpenAiSetup,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Button(
                        onClick = onGenerateSafetyPlan,
                        enabled = safetyPlanState !is SafetyPlanState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generate_safety_plan_button")
                    ) {
                        Text("Generate AI Safety Suggestions")
                    }
                }
            }
        }
    }
}
