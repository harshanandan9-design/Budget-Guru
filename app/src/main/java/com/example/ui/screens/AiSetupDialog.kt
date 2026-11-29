package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.UserAiKeyStore
import com.example.data.UserAiModelOption
import com.example.viewmodel.AiConnectionState
import com.example.viewmodel.AiVerificationUiState

private const val AI_STUDIO_KEY_URL = "https://aistudio.google.com/apikey"

private data class SetupFaqItem(
    val id: String,
    val question: String,
    val answer: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiSetupDialog(
    connectionState: AiConnectionState,
    verificationState: AiVerificationUiState,
    onTestAndAttach: (rawKey: String, model: UserAiModelOption) -> Unit,
    onTestSavedKey: (model: UserAiModelOption) -> Unit = {},
    onSwitchModelOnly: (model: UserAiModelOption) -> Unit,
    onDisconnectKey: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val initialModel = when (connectionState) {
        is AiConnectionState.Connected -> connectionState.modelOption
        is AiConnectionState.Broken -> connectionState.modelOption
        AiConnectionState.NotConfigured -> UserAiModelOption.FLASH_LITE
    }

    val savedMaskedKey = when (connectionState) {
        is AiConnectionState.Connected -> connectionState.maskedKey
        is AiConnectionState.Broken -> connectionState.maskedKey
        AiConnectionState.NotConfigured -> null
    }
    val hasSavedKey = !savedMaskedKey.isNullOrBlank()

    var selectedModel by remember(initialModel) { mutableStateOf(initialModel) }
    var apiKeyInput by remember { mutableStateOf("") }
    var showKeyPlain by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var linkCopiedHint by remember { mutableStateOf(false) }
    var showFaqSection by remember { mutableStateOf(connectionState is AiConnectionState.Broken) }
    var expandedFaqId by remember { mutableStateOf<String?>(null) }

    val faqs = remember {
        listOf(
            SetupFaqItem(
                id = "free",
                question = "Do I need a paid subscription to get an AI key?",
                answer = "No. Google AI Studio provides a free tier for personal Gemini API keys. Choose 'Gemini 3.5 Flash-Lite' for the fastest speeds and highest free-tier limits."
            ),
            SetupFaqItem(
                id = "why_own",
                question = "Why does Budget Guru ask for my own AI key?",
                answer = "Budget Guru runs strictly on your own personal AI quota instead of any shared developer plan. Your key stays encrypted privately on this device and is never shared."
            ),
            SetupFaqItem(
                id = "breaks",
                question = "What happens if my AI stops working in the middle?",
                answer = "If your key hits a rate limit, expires, or is revoked, Budget Guru automatically pauses AI calls and re-opens this guide with the exact reason so you can switch models or attach a fresh key and continue right where you left off."
            ),
            SetupFaqItem(
                id = "howto",
                question = "Step-by-step: How do I copy a key in Google AI Studio?",
                answer = "1) Tap 'Open Google AI Studio' above.\n2) Sign in with your Google account.\n3) Tap 'Create API key' -> select/create a project.\n4) Tap Copy, return here, tap 'Paste', and press 'Test & Attach AI Model'."
            )
        )
    }

    val isVerifying = verificationState is AiVerificationUiState.Verifying

    Dialog(
        onDismissRequest = { if (!isVerifying) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 580.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = when (connectionState) {
                            is AiConnectionState.Broken -> MaterialTheme.colorScheme.errorContainer
                            is AiConnectionState.Connected -> MaterialTheme.colorScheme.primaryContainer
                            AiConnectionState.NotConfigured -> MaterialTheme.colorScheme.tertiaryContainer
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = when (connectionState) {
                                    is AiConnectionState.Broken -> Icons.Filled.Warning
                                    is AiConnectionState.Connected -> Icons.Filled.CheckCircle
                                    AiConnectionState.NotConfigured -> Icons.Filled.AutoAwesome
                                },
                                contentDescription = "AI Setup",
                                tint = when (connectionState) {
                                    is AiConnectionState.Broken -> MaterialTheme.colorScheme.onErrorContainer
                                    is AiConnectionState.Connected -> MaterialTheme.colorScheme.onPrimaryContainer
                                    AiConnectionState.NotConfigured -> MaterialTheme.colorScheme.onTertiaryContainer
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (connectionState) {
                                is AiConnectionState.Broken -> "AI Connection Interrupted — Repair"
                                is AiConnectionState.Connected -> "Manage Your Personal AI"
                                AiConnectionState.NotConfigured -> "Attach Your Personal AI Model"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Runs strictly on YOUR Google AI key — never a developer subscription plan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Diagnosis card if broken in the middle or verification failed
                if (verificationState is AiVerificationUiState.Failed) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = verificationState.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = verificationState.guidance,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Details: ${verificationState.detail}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                } else if (connectionState is AiConnectionState.Broken) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Why it paused: ${connectionState.title}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = connectionState.guidance,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            if (!connectionState.maskedKey.isNullOrBlank()) {
                                Text(
                                    text = "Current Key: ${connectionState.maskedKey} • Error: ${connectionState.technicalDetail}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                } else if (connectionState is AiConnectionState.Connected) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Connected: ${connectionState.modelOption.displayName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                val latText = if (connectionState.latencyMs > 0L) " • Verified in ${connectionState.latencyMs}ms" else ""
                                Text(
                                    text = "Key ${connectionState.maskedKey}$latText",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            TextButton(onClick = onDisconnectKey) {
                                Text("Disconnect", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                // Step 1: Get Key
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Step 1: Get Your Personal Gemini Key",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "1. Open Google AI Studio & sign in with Google.\n2. Tap 'Create API key' -> pick/create a project.\n3. Copy the key (starts with AIza...) and return here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(AI_STUDIO_KEY_URL))
                                        )
                                    }.onFailure {
                                        localError = "Open $AI_STUDIO_KEY_URL in your browser to create your key."
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_ai_studio_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open Google AI Studio", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open AI Studio")
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(AI_STUDIO_KEY_URL))
                                    linkCopiedHint = true
                                },
                                modifier = Modifier.testTag("copy_ai_studio_link_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy AI Studio link", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (linkCopiedHint) "Copied!" else "Copy Link")
                            }
                        }
                    }
                }

                // Step 2: Pick Model
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Step 2: Choose Required Gemini Model",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            UserAiModelOption.entries.forEach { option ->
                                FilterChip(
                                    selected = selectedModel == option,
                                    onClick = {
                                        selectedModel = option
                                        if (connectionState is AiConnectionState.Connected && apiKeyInput.isBlank()) {
                                            onSwitchModelOnly(option)
                                        }
                                    },
                                    label = { Text(option.displayName) },
                                    modifier = Modifier.testTag("select_model_${option.name.lowercase()}")
                                )
                            }
                        }
                        Text(
                            text = selectedModel.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Step 3: Paste & Attach
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Step 3: Paste & Attach Key",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(
                                onClick = {
                                    val clip = clipboard.getText()?.text.orEmpty()
                                    val cleaned = UserAiKeyStore.sanitizeApiKey(clip)
                                    if (cleaned.isNotBlank()) {
                                        apiKeyInput = cleaned
                                        localError = null
                                    } else {
                                        localError = "Clipboard is empty. Copy your key from Google AI Studio first."
                                    }
                                },
                                modifier = Modifier.testTag("paste_ai_key_button")
                            ) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = "Paste key", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Paste")
                            }
                        }

                        OutlinedTextField(
                            value = apiKeyInput,
                            onValueChange = {
                                apiKeyInput = it
                                localError = null
                            },
                            label = {
                                Text(
                                    if (connectionState is AiConnectionState.Connected) {
                                        "Enter new key to replace (${connectionState.maskedKey})"
                                    } else {
                                        "Your Google AI Studio API Key"
                                    }
                                )
                            },
                            placeholder = { Text("AIzaSy...") },
                            leadingIcon = { Icon(Icons.Filled.Key, contentDescription = "API Key") },
                            trailingIcon = {
                                IconButton(onClick = { showKeyPlain = !showKeyPlain }) {
                                    Icon(
                                        imageVector = if (showKeyPlain) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (showKeyPlain) "Hide key" else "Show key"
                                    )
                                }
                            },
                            visualTransformation = if (showKeyPlain) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                            singleLine = true,
                            isError = localError != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_key_input")
                        )

                        val previewCleaned = remember(apiKeyInput) { UserAiKeyStore.sanitizeApiKey(apiKeyInput) }
                        if (previewCleaned.isNotBlank() && !previewCleaned.startsWith("AIza")) {
                            Text(
                                text = "Heads up: Google AI Studio keys normally start with 'AIza...'. Verify you copied the key value cleanly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }

                        localError?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }

                        val buttonLabel = when {
                            previewCleaned.isBlank() && hasSavedKey ->
                                "Test Saved Key (${savedMaskedKey}) on ${selectedModel.displayName}"
                            connectionState is AiConnectionState.Broken -> "Test & Re-Attach AI Model"
                            else -> "Test & Attach AI Model"
                        }

                        Button(
                            onClick = {
                                val cleaned = UserAiKeyStore.sanitizeApiKey(apiKeyInput)
                                when {
                                    cleaned.isNotBlank() -> {
                                        localError = null
                                        onTestAndAttach(cleaned, selectedModel)
                                    }
                                    hasSavedKey -> {
                                        localError = null
                                        onTestSavedKey(selectedModel)
                                    }
                                    else -> {
                                        localError = "Paste your personal API key from Step 1 to test & attach it."
                                    }
                                }
                            },
                            enabled = !isVerifying,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verify_attach_ai_button")
                        ) {
                            if (isVerifying) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Testing Connection...")
                            } else {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = "Verify", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(buttonLabel)
                            }
                        }
                    }
                }

                // Questions & Answers Setup Helper
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showFaqSection = !showFaqSection },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.HelpOutline,
                                    contentDescription = "Setup FAQ",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Setup Questions & Fixes", style = MaterialTheme.typography.titleSmall)
                            }
                            Icon(
                                imageVector = if (showFaqSection) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = "Toggle Q&A"
                            )
                        }

                        AnimatedVisibility(visible = showFaqSection) {
                            Column(modifier = Modifier.padding(top = 8.dp)) {
                                faqs.forEachIndexed { idx, faq ->
                                    if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                    val expanded = expandedFaqId == faq.id
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { expandedFaqId = if (expanded) null else faq.id }
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = faq.question,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        AnimatedVisibility(visible = expanded) {
                                            Text(
                                                text = faq.answer,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Dismiss / Offline Calculators Option
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isVerifying,
                        modifier = Modifier.testTag("dismiss_ai_setup_button")
                    ) {
                        Text(
                            if (connectionState is AiConnectionState.Connected) "Done"
                            else "Use Calculators Without AI For Now"
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PersonalAiBanner(
    aiConnectionState: AiConnectionState,
    onOpenAiSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (aiConnectionState is AiConnectionState.Connected) return
    val isBroken = aiConnectionState is AiConnectionState.Broken
    Surface(
        color = if (isBroken) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (isBroken) Icons.Filled.Warning else Icons.Filled.AutoAwesome,
                    contentDescription = "Personal AI Status",
                    tint = if (isBroken) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = when (aiConnectionState) {
                            is AiConnectionState.Broken -> aiConnectionState.title
                            else -> "Attach Your Personal AI Key"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isBroken) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Text(
                        text = when (aiConnectionState) {
                            is AiConnectionState.Broken -> aiConnectionState.guidance
                            else -> "Runs on your own Google AI Studio key (free tier available)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isBroken) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onOpenAiSetup,
                modifier = Modifier.testTag("banner_open_ai_setup_button")
            ) {
                Text(if (isBroken) "Repair" else "Setup")
            }
        }
    }
}
