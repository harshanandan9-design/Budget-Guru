package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.model.GuruBadge
import com.example.model.GuruLevel
import com.example.model.INTEGER_INPUT_REGEX
import com.example.ui.components.LinearAllocationBar
import com.example.ui.theme.MonoFigureSmall
import com.example.viewmodel.AiConnectionState
import com.example.viewmodel.FinanceOsUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileAndLevelsScreen(
    state: FinanceOsUiState.Ready,
    snackbarHostState: SnackbarHostState,
    isDesktopView: Boolean,
    aiConnectionState: AiConnectionState = AiConnectionState.NotConfigured,
    onToggleDesktopView: (Boolean) -> Unit,
    onOpenAiSetup: () -> Unit = {},
    onBack: () -> Unit,
    onSaveSettings: (displayName: String, workHours: Long, currency: String) -> Unit,
    onSignOut: () -> Unit
) {
    BackHandler(onBack = onBack)

    val profile = state.profile
    val metrics = state.metrics

    var nameText by remember(profile.displayName, profile.monthlyWorkHours, profile.currencyCode) {
        mutableStateOf(profile.displayName)
    }
    var hoursText by remember(profile.displayName, profile.monthlyWorkHours, profile.currencyCode) {
        mutableStateOf(profile.monthlyWorkHours.toString())
    }
    var currency by remember(profile.displayName, profile.monthlyWorkHours, profile.currencyCode) {
        mutableStateOf(profile.currencyCode)
    }
    var settingsError by remember { mutableStateOf<String?>(null) }

    val levelSummaryCard: @Composable (Modifier) -> Unit = { mod ->
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = mod
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.EmojiEvents,
                        contentDescription = "Level",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Level ${metrics.level.levelNumber}: ${metrics.level.title}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${profile.xp} XP • ${profile.streakDays}d Streak • ${profile.resistedImpulseCount} Impulses Resisted",
                            style = MonoFigureSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                LinearAllocationBar(
                    progress = metrics.levelProgress,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Next milestone: ${metrics.nextLevelXp} XP",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }

    val levelsListCard: @Composable (Modifier) -> Unit = { mod ->
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = mod
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("7 Levels to Financial Freedom", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                GuruLevel.entries.forEachIndexed { idx, lvl ->
                    if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    val unlocked = profile.xp >= lvl.minXp
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (unlocked) Icons.Filled.CheckCircle else Icons.Filled.Lock,
                                contentDescription = lvl.title,
                                tint = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Level ${lvl.levelNumber}: ${lvl.title}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (lvl == metrics.level) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                                Text(lvl.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text("${lvl.minXp} XP", style = MonoFigureSmall)
                    }
                }
            }
        }
    }

    val badgesCard: @Composable (Modifier) -> Unit = { mod ->
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = mod
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Achievement Badges", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GuruBadge.entries.forEach { badge ->
                        val earned = badge.id in profile.unlockedBadges
                        Surface(
                            color = if (earned) MaterialTheme.colorScheme.tertiaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp).widthIn(max = 180.dp)) {
                                Text(
                                    text = if (earned) "🏆 ${badge.title}" else "🔒 ${badge.title}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = badge.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val settingsCard: @Composable (Modifier) -> Unit = { mod ->
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = mod
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Preferences & Display", style = MaterialTheme.typography.titleMedium)

                // Desktop View Toggle
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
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
                                Icons.Filled.DesktopWindows,
                                contentDescription = "Desktop View",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Desktop View", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Multi-column bento layout & side navigation rail",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = isDesktopView,
                            onCheckedChange = onToggleDesktopView,
                            modifier = Modifier.testTag("profile_desktop_view_switch")
                        )
                    }
                }

                // Personal AI Model (BYOK) Management Row
                Surface(
                    color = when (aiConnectionState) {
                        is AiConnectionState.Broken -> MaterialTheme.colorScheme.errorContainer
                        is AiConnectionState.Connected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        AiConnectionState.NotConfigured -> MaterialTheme.colorScheme.tertiaryContainer
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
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
                                Icons.Filled.AutoAwesome,
                                contentDescription = "Personal AI Model",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = when (aiConnectionState) {
                                        is AiConnectionState.Connected -> "Personal AI: ${aiConnectionState.modelOption.displayName}"
                                        is AiConnectionState.Broken -> "AI Needs Attention: ${aiConnectionState.title}"
                                        AiConnectionState.NotConfigured -> "Personal AI Not Attached"
                                    },
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = when (aiConnectionState) {
                                        is AiConnectionState.Connected -> "Key ${aiConnectionState.maskedKey} • Uses your account"
                                        is AiConnectionState.Broken -> aiConnectionState.guidance
                                        AiConnectionState.NotConfigured -> "Attach your free Google AI Studio key"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onOpenAiSetup,
                            modifier = Modifier.testTag("profile_manage_ai_button")
                        ) {
                            Text(
                                when (aiConnectionState) {
                                    is AiConnectionState.Connected -> "Manage"
                                    is AiConnectionState.Broken -> "Repair"
                                    AiConnectionState.NotConfigured -> "Attach"
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = nameText,
                    onValueChange = {
                        nameText = it
                        settingsError = null
                    },
                    label = { Text("Display Name") },
                    singleLine = true,
                    isError = settingsError != null && nameText.isBlank(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hoursText,
                    onValueChange = {
                        if (it.matches(INTEGER_INPUT_REGEX)) {
                            hoursText = it
                            settingsError = null
                        }
                    },
                    label = { Text("Monthly Working Hours (1-744)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    isError = settingsError != null,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("INR", "USD", "EUR").forEach { code ->
                        FilterChip(
                            selected = currency == code,
                            onClick = { currency = code },
                            label = { Text(code) }
                        )
                    }
                }
                settingsError?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Button(
                    onClick = {
                        val hours = hoursText.toLongOrNull()
                        when {
                            nameText.isBlank() -> settingsError = "Please enter a display name."
                            hours == null || hours !in 1L..744L -> settingsError = "Working hours must be between 1 and 744."
                            else -> {
                                settingsError = null
                                onSaveSettings(nameText.trim(), hours, currency)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_preferences_button")
                ) {
                    Text("Save Preferences")
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Wealth Levels & Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val baseDensity = LocalDensity.current
            val targetDesktopWidth = 900.dp
            val effectiveDensity = remember(baseDensity, isDesktopView, maxWidth) {
                if (isDesktopView && maxWidth < targetDesktopWidth) {
                    val scale = (maxWidth / targetDesktopWidth).coerceIn(0.35f, 1f)
                    Density(
                        density = baseDensity.density * scale,
                        fontScale = baseDensity.fontScale
                    )
                } else {
                    baseDensity
                }
            }

            CompositionLocalProvider(LocalDensity provides effectiveDensity) {
                val contentModifier = Modifier
                    .widthIn(max = if (isDesktopView) 1280.dp else 680.dp)
                    .fillMaxWidth()

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item(key = "level_summary") {
                        levelSummaryCard(contentModifier)
                    }

                    if (isDesktopView) {
                        item(key = "desktop_profile_grid") {
                            Row(
                                modifier = contentModifier,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    levelsListCard(Modifier.fillMaxWidth())
                                    badgesCard(Modifier.fillMaxWidth())
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    settingsCard(Modifier.fillMaxWidth())
                                    OutlinedButton(
                                        onClick = onSignOut,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("sign_out_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Sign Out")
                                    }
                                }
                            }
                        }
                    } else {
                        item(key = "levels_list") {
                            levelsListCard(contentModifier)
                        }
                        item(key = "badges_card") {
                            badgesCard(contentModifier)
                        }
                        item(key = "settings_card") {
                            settingsCard(contentModifier)
                        }
                        item(key = "sign_out_button") {
                            OutlinedButton(
                                onClick = onSignOut,
                                modifier = contentModifier.testTag("sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Sign Out")
                            }
                        }
                    }
                }
            }
        }
    }
}
