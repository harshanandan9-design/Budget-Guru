package com.example.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.FinanceFirestoreRepository
import com.example.data.GeminiAiRepository
import com.example.data.UserAiKeyStore
import com.example.data.signOutUser
import com.example.model.AdvisoryProfileConfig
import com.example.model.IncomeStability
import com.example.model.RiskTolerance
import com.example.viewmodel.AiConnectionState
import com.example.viewmodel.FinanceOsUiState
import com.example.viewmodel.FinanceOsViewModel
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private data class NavDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppShell(
    currentUserId: String,
    displayName: String,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val prefs = remember(context) {
        context.getSharedPreferences("budget_guru_prefs", Context.MODE_PRIVATE)
    }
    var isDesktopView by remember {
        mutableStateOf(prefs.getBoolean("desktop_view_enabled", false))
    }

    val viewModel: FinanceOsViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val keyStore = UserAiKeyStore(app)
                FinanceOsViewModel(
                    firestoreRepo = FinanceFirestoreRepository(db),
                    aiRepo = GeminiAiRepository(keyStore, currentUserId),
                    keyStore = keyStore,
                    currentUserId = currentUserId,
                    initialDisplayName = displayName
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val insightsState by viewModel.insightsState.collectAsStateWithLifecycle()
    val safetyPlanState by viewModel.safetyPlanState.collectAsStateWithLifecycle()
    val advisorState by viewModel.advisorState.collectAsStateWithLifecycle()
    val purchaseDraft by viewModel.purchaseDraft.collectAsStateWithLifecycle()
    val wealthDebtDraft by viewModel.wealthDebtDraft.collectAsStateWithLifecycle()
    val advisoryConfig by viewModel.advisoryConfig.collectAsStateWithLifecycle()
    val advisoryReportState by viewModel.advisoryReportState.collectAsStateWithLifecycle()
    val guruChatState by viewModel.guruChatState.collectAsStateWithLifecycle()
    val guruChatInput by viewModel.guruChatInput.collectAsStateWithLifecycle()
    val achievement by viewModel.achievement.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val aiConnectionState by viewModel.aiConnectionState.collectAsStateWithLifecycle()
    val showAiSetupDialog by viewModel.showAiSetupDialog.collectAsStateWithLifecycle()
    val aiVerificationState by viewModel.aiVerificationState.collectAsStateWithLifecycle()

    val prefPrefix = "${currentUserId}_"
    LaunchedEffect(prefs, currentUserId) {
        val loadedRisk = RiskTolerance.entries.firstOrNull {
            it.name == prefs.getString("${prefPrefix}advisory_risk", RiskTolerance.BALANCED.name)
        } ?: RiskTolerance.BALANCED
        val loadedStability = IncomeStability.entries.firstOrNull {
            it.name == prefs.getString("${prefPrefix}advisory_stability", IncomeStability.STABLE.name)
        } ?: IncomeStability.STABLE
        viewModel.updateAdvisoryConfig(
            AdvisoryProfileConfig(
                riskTolerance = loadedRisk,
                incomeStability = loadedStability,
                dependentsCount = prefs.getInt("${prefPrefix}advisory_dependents", 0),
                hasHighJobSecurity = prefs.getBoolean("${prefPrefix}advisory_job_security", true),
                understoodAssetPurpose = prefs.getBoolean("${prefPrefix}advisory_u1", false),
                understoodReturnSource = prefs.getBoolean("${prefPrefix}advisory_u2", false),
                understoodDownsideRisk = prefs.getBoolean("${prefPrefix}advisory_u3", false),
                understoodWorstCase = prefs.getBoolean("${prefPrefix}advisory_u4", false)
            )
        )
    }

    val saveAndApplyAdvisoryConfig: (AdvisoryProfileConfig) -> Unit = { updated ->
        viewModel.updateAdvisoryConfig(updated)
        prefs.edit()
            .putString("${prefPrefix}advisory_risk", updated.riskTolerance.name)
            .putString("${prefPrefix}advisory_stability", updated.incomeStability.name)
            .putInt("${prefPrefix}advisory_dependents", updated.dependentsCount)
            .putBoolean("${prefPrefix}advisory_job_security", updated.hasHighJobSecurity)
            .putBoolean("${prefPrefix}advisory_u1", updated.understoodAssetPurpose)
            .putBoolean("${prefPrefix}advisory_u2", updated.understoodReturnSource)
            .putBoolean("${prefPrefix}advisory_u3", updated.understoodDownsideRisk)
            .putBoolean("${prefPrefix}advisory_u4", updated.understoodWorstCase)
            .apply()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val toggleDesktopView: (Boolean) -> Unit = { enabled ->
        isDesktopView = enabled
        prefs.edit().putBoolean("desktop_view_enabled", enabled).apply()
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                if (enabled) "Desktop View enabled (scaled to fit screen)" else "Mobile View enabled"
            )
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var requestedAdvisorSubTab by remember { mutableStateOf<Int?>(null) }
    var showSetupWizard by remember { mutableStateOf(false) }
    var showProfileScreen by remember { mutableStateOf(false) }

    val destinations = remember {
        listOf(
            NavDestination("Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
            NavDestination("Plan", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_plan"),
            NavDestination("Advisor", Icons.Filled.ShoppingBag, Icons.Outlined.ShoppingBag, "nav_advisor"),
            NavDestination("Guru", Icons.Filled.Psychology, Icons.Outlined.Psychology, "nav_guru")
        )
    }

    val readyState = uiState as? FinanceOsUiState.Ready
    BackHandler(enabled = selectedTab != 0 && !showSetupWizard && !showProfileScreen) {
        selectedTab = 0
    }

    if (showProfileScreen && readyState != null) {
        ProfileAndLevelsScreen(
            state = readyState,
            snackbarHostState = snackbarHostState,
            isDesktopView = isDesktopView,
            aiConnectionState = aiConnectionState,
            onToggleDesktopView = toggleDesktopView,
            onOpenAiSetup = { viewModel.openAiSetupDialog() },
            onBack = { showProfileScreen = false },
            onSaveSettings = { name, hours, currency ->
                viewModel.updateCurrencyAndHours(name, hours, currency)
            },
            onSignOut = {
                showProfileScreen = false
                signOutUser(credentialManager, scope, onSignOutComplete = onSignedOut)
            }
        )
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = isDesktopView || maxWidth >= 700.dp
        val isCompactTopBar = maxWidth < 460.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Budget Guru",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            readyState?.let {
                                Text(
                                    text = "Lvl ${it.metrics.level.levelNumber} ${it.metrics.level.title}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        FilterChip(
                            selected = aiConnectionState is AiConnectionState.Connected,
                            onClick = { viewModel.openAiSetupDialog() },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = when (aiConnectionState) {
                                    is AiConnectionState.Broken -> MaterialTheme.colorScheme.errorContainer
                                    AiConnectionState.NotConfigured -> MaterialTheme.colorScheme.tertiaryContainer
                                    is AiConnectionState.Connected -> MaterialTheme.colorScheme.primaryContainer
                                },
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            leadingIcon = {
                                Icon(
                                    imageVector = when (aiConnectionState) {
                                        is AiConnectionState.Broken -> Icons.Filled.Warning
                                        is AiConnectionState.Connected -> Icons.Filled.CheckCircle
                                        AiConnectionState.NotConfigured -> Icons.Filled.AutoAwesome
                                    },
                                    contentDescription = "Personal AI Status",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = when (aiConnectionState) {
                                        is AiConnectionState.Broken -> if (isCompactTopBar) "Fix" else "Fix AI"
                                        is AiConnectionState.Connected -> "AI"
                                        AiConnectionState.NotConfigured -> if (isCompactTopBar) "Setup" else "Attach AI"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .testTag("ai_status_chip")
                        )
                        if (isCompactTopBar) {
                            IconButton(
                                onClick = { toggleDesktopView(!isDesktopView) },
                                modifier = Modifier.testTag("toggle_desktop_view_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DesktopWindows,
                                    contentDescription = if (isDesktopView) "Switch to Mobile View" else "Switch to Desktop View",
                                    tint = if (isDesktopView) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            FilterChip(
                                selected = isDesktopView,
                                onClick = { toggleDesktopView(!isDesktopView) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.DesktopWindows,
                                        contentDescription = if (isDesktopView) "Desktop View active" else "Switch to Desktop View",
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "Desktop",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .testTag("toggle_desktop_view_button")
                            )
                        }
                        IconButton(
                            onClick = { if (readyState != null) showSetupWizard = true },
                            enabled = readyState != null,
                            modifier = Modifier.testTag("topbar_wizard_button")
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = "5-Step Money OS Setup")
                        }
                        IconButton(
                            onClick = { if (readyState != null) showProfileScreen = true },
                            enabled = readyState != null,
                            modifier = Modifier.testTag("topbar_profile_button")
                        ) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = "Levels & Profile")
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        destinations.forEachIndexed { index, dest ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == index) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val baseDensity = LocalDensity.current
                val targetDesktopWidth = 960.dp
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
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useRail) {
                            NavigationRail(
                                windowInsets = WindowInsets(0, 0, 0, 0)
                            ) {
                                Spacer(modifier = Modifier.height(12.dp))
                                destinations.forEachIndexed { index, dest ->
                                    NavigationRailItem(
                                        selected = selectedTab == index,
                                        onClick = { selectedTab = index },
                                        icon = {
                                            Icon(
                                                imageVector = if (selectedTab == index) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = { Text(dest.label) },
                                        modifier = Modifier.testTag(dest.tag)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                        ) {
                            when (val current = uiState) {
                                FinanceOsUiState.Loading -> {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        CircularProgressIndicator()
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text("Loading your Personal Finance OS...")
                                    }
                                }
                                is FinanceOsUiState.Error -> {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(24.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = current.message,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Button(onClick = { viewModel.retryProfileInitialization() }) {
                                                Text("Retry")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    signOutUser(credentialManager, scope, onSignOutComplete = onSignedOut)
                                                }
                                            ) {
                                                Text("Sign Out")
                                            }
                                        }
                                    }
                                }
                                is FinanceOsUiState.Ready -> {
                                    Crossfade(
                                        targetState = selectedTab,
                                        animationSpec = tween(durationMillis = 160),
                                        label = "MainTabCrossfade"
                                    ) { tab ->
                                        when (tab) {
                                            0 -> DashboardScreen(
                                                state = current,
                                                insightsState = insightsState,
                                                aiConnectionState = aiConnectionState,
                                                advisoryConfig = advisoryConfig,
                                                isDesktopView = isDesktopView,
                                                onOpenSetupWizard = { showSetupWizard = true },
                                                onOpenAiSetup = { viewModel.openAiSetupDialog() },
                                                onOpenPurchaseAdvisor = {
                                                    requestedAdvisorSubTab = 0
                                                    selectedTab = 2
                                                },
                                                onOpenAdvisoryEngine = {
                                                    requestedAdvisorSubTab = 1
                                                    selectedTab = 2
                                                },
                                                onOpenLevelsProfile = { showProfileScreen = true },
                                                onRefreshInsights = { viewModel.refreshDashboardInsights() },
                                                onDailyCheckIn = { viewModel.checkInDailyStreak() },
                                                onAddGoal = { t, g, target, cur, yr ->
                                                    viewModel.addGoal(t, g, target, cur, yr)
                                                },
                                                onContributeGoal = { goal, amt ->
                                                    viewModel.contributeToGoal(goal, amt)
                                                },
                                                onDeleteGoal = { id -> viewModel.deleteGoal(id) }
                                            )
                                            1 -> BudgetPlanScreen(
                                                state = current,
                                                isDesktopView = isDesktopView,
                                                onAddCashFlow = { t, g, c, m, b ->
                                                    viewModel.addCashFlowItem(t, g, c, m, b)
                                                },
                                                onDeleteCashFlow = { id -> viewModel.deleteCashFlowItem(id) },
                                                onUpdateAllocations = { n, u, w, l, f ->
                                                    viewModel.updateAllocations(n, u, w, l, f)
                                                },
                                                onAddExpense = { t, b, a, n ->
                                                    viewModel.addExpense(t, b, a, n)
                                                },
                                                onDeleteExpense = { id -> viewModel.deleteExpense(id) },
                                                onAddFuturePurchase = { t, c, s, p, d, n ->
                                                    viewModel.addFuturePurchase(t, c, s, p, d, n)
                                                },
                                                onFundFuturePurchase = { item, amt ->
                                                    viewModel.fundFuturePurchase(item, amt)
                                                },
                                                onUpdateFuturePurchaseStatus = { item, status ->
                                                    viewModel.updateFuturePurchaseStatus(item, status)
                                                },
                                                onRemoveFuturePurchase = { id -> viewModel.removeFuturePurchase(id) }
                                            )
                                            2 -> AdvisorHubScreen(
                                                state = current,
                                                advisorState = advisorState,
                                                purchaseDraft = purchaseDraft,
                                                wealthDebtDraft = wealthDebtDraft,
                                                advisoryConfig = advisoryConfig,
                                                advisoryReportState = advisoryReportState,
                                                aiConnectionState = aiConnectionState,
                                                requestedSubTab = requestedAdvisorSubTab,
                                                onSubTabConsumed = { requestedAdvisorSubTab = null },
                                                isDesktopView = isDesktopView,
                                                onOpenAiSetup = { viewModel.openAiSetupDialog() },
                                                onUpdatePurchaseDraft = { transform -> viewModel.updatePurchaseDraft(transform) },
                                                onEvaluatePurchase = { name, cost, cls, inc, prod, goal, wait, note ->
                                                    viewModel.evaluatePurchase(name, cost, cls, inc, prod, goal, wait, note)
                                                },
                                                onActOnVerdict = { outcome ->
                                                    viewModel.actOnAdvisedPurchase(outcome)
                                                },
                                                onResetPurchaseAdvisor = { viewModel.resetPurchaseAdvisor() },
                                                onUpdateWealthDebtDraft = { transform -> viewModel.updateWealthDebtDraft(transform) },
                                                onSyncLiveWealthDebt = { viewModel.syncWealthDebtDraftFromMetrics() },
                                                onUpdateAdvisoryConfig = saveAndApplyAdvisoryConfig,
                                                onExplainSurplusPlan = { plan, apr ->
                                                    viewModel.explainSurplusPlanWithAi(plan, apr)
                                                },
                                                onExplainDebtVsInvest = { comparison ->
                                                    viewModel.explainDebtVsInvestWithAi(comparison)
                                                },
                                                onDismissAdvisoryReport = { viewModel.clearAdvisoryReport() },
                                                onAskGuruLesson = { prompt ->
                                                    selectedTab = 3
                                                    viewModel.sendGuruMessage(prompt)
                                                }
                                            )
                                            3 -> GuruAndSafetyScreen(
                                                state = current,
                                                chatState = guruChatState,
                                                chatInput = guruChatInput,
                                                safetyPlanState = safetyPlanState,
                                                aiConnectionState = aiConnectionState,
                                                isDesktopView = isDesktopView,
                                                onOpenAiSetup = { viewModel.openAiSetupDialog() },
                                                onChatInputChange = { viewModel.updateGuruChatInput(it) },
                                                onSendGuruMessage = { msg -> viewModel.sendGuruMessage(msg) },
                                                onUpdateUncertainty = { mos, health, term, dis, hAmt, tAmt ->
                                                    viewModel.updateUncertaintySettings(mos, health, term, dis, hAmt, tAmt)
                                                },
                                                onGenerateSafetyPlan = { viewModel.generateSafetyPlan() }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (showSetupWizard && readyState != null) {
        SetupWizardDialog(
            initialCurrency = readyState.profile.currencyCode,
            initialWorkHours = readyState.profile.monthlyWorkHours,
            existingCashFlows = readyState.cashFlows,
            onDismiss = { showSetupWizard = false },
            onComplete = { sal, oth, fix, debtM, debtB, savM, emgB, invM, invB, hrs, cur ->
                viewModel.completeGuidedSetup(sal, oth, fix, debtM, debtB, savM, emgB, invM, invB, hrs, cur)
                showSetupWizard = false
            }
        )
    }

    if (showAiSetupDialog) {
        AiSetupDialog(
            connectionState = aiConnectionState,
            verificationState = aiVerificationState,
            onTestAndAttach = { rawKey, model ->
                viewModel.verifyAndAttachUserAiKey(rawKey, model)
            },
            onTestSavedKey = { model ->
                viewModel.verifyAndAttachSavedKey(model)
            },
            onSwitchModelOnly = { model ->
                viewModel.switchAiModel(model)
            },
            onDisconnectKey = {
                viewModel.disconnectUserAiKey()
            },
            onDismiss = {
                viewModel.dismissAiSetupDialog()
            }
        )
    }

    achievement?.let { event ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissAchievement() },
            icon = {
                Icon(
                    Icons.Filled.EmojiEvents,
                    contentDescription = "Achievement",
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = { Text(event.title) },
            text = { Text("${event.subtitle}\n\n+${event.xpGained} XP earned!") },
            confirmButton = {
                Button(onClick = { viewModel.dismissAchievement() }) {
                    Text("Keep Growing")
                }
            }
        )
    }
}
