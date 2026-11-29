package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AdvisoryProfileConfig
import com.example.model.DebtVsInvestComparison
import com.example.model.PurchaseClassification
import com.example.model.PurchaseOutcome
import com.example.model.SurplusAllocationPlan
import com.example.viewmodel.AdvisoryReportState
import com.example.viewmodel.AiConnectionState
import com.example.viewmodel.FinanceOsUiState
import com.example.viewmodel.PurchaseAdvisorState
import com.example.viewmodel.PurchaseDraftState
import com.example.viewmodel.WealthDebtDraftState

@Composable
fun AdvisorHubScreen(
    state: FinanceOsUiState.Ready,
    advisorState: PurchaseAdvisorState,
    purchaseDraft: PurchaseDraftState,
    wealthDebtDraft: WealthDebtDraftState,
    advisoryConfig: AdvisoryProfileConfig,
    advisoryReportState: AdvisoryReportState,
    aiConnectionState: AiConnectionState = AiConnectionState.NotConfigured,
    requestedSubTab: Int?,
    onSubTabConsumed: () -> Unit,
    isDesktopView: Boolean,
    onOpenAiSetup: () -> Unit = {},
    onUpdatePurchaseDraft: ((PurchaseDraftState) -> PurchaseDraftState) -> Unit,
    onEvaluatePurchase: (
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
    onResetPurchaseAdvisor: () -> Unit,
    onUpdateWealthDebtDraft: ((WealthDebtDraftState) -> WealthDebtDraftState) -> Unit,
    onSyncLiveWealthDebt: () -> Unit,
    onUpdateAdvisoryConfig: (AdvisoryProfileConfig) -> Unit,
    onExplainSurplusPlan: (SurplusAllocationPlan, Double) -> Unit,
    onExplainDebtVsInvest: (DebtVsInvestComparison) -> Unit,
    onDismissAdvisoryReport: () -> Unit,
    onAskGuruLesson: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSubTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf("Buy Check", "Wealth & Debt", "Ready & Learn")

    LaunchedEffect(requestedSubTab) {
        if (requestedSubTab != null && requestedSubTab in subTabs.indices) {
            selectedSubTab = requestedSubTab
            onSubTabConsumed()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = if (isDesktopView) 1280.dp else 680.dp)
                .fillMaxWidth()
                .padding(top = 12.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                subTabs.forEachIndexed { idx, label ->
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = subTabs.size),
                        onClick = { selectedSubTab = idx },
                        selected = selectedSubTab == idx,
                        modifier = Modifier.testTag("advisor_subtab_$idx")
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        Crossfade(
            targetState = selectedSubTab,
            animationSpec = tween(durationMillis = 150),
            label = "advisor_subtab_transition",
            modifier = Modifier.weight(1f)
        ) { tab ->
            when (tab) {
                0 -> PurchaseAdvisorScreen(
                    state = state,
                    advisorState = advisorState,
                    draft = purchaseDraft,
                    aiConnectionState = aiConnectionState,
                    isDesktopView = isDesktopView,
                    onOpenAiSetup = onOpenAiSetup,
                    onUpdateDraft = onUpdatePurchaseDraft,
                    onEvaluate = onEvaluatePurchase,
                    onActOnVerdict = onActOnVerdict,
                    onReset = onResetPurchaseAdvisor,
                    modifier = Modifier.fillMaxSize()
                )
                1 -> WealthDebtAdvisoryScreen(
                    state = state,
                    draft = wealthDebtDraft,
                    advisoryConfig = advisoryConfig,
                    advisoryReportState = advisoryReportState,
                    aiConnectionState = aiConnectionState,
                    isDesktopView = isDesktopView,
                    onOpenAiSetup = onOpenAiSetup,
                    onUpdateDraft = onUpdateWealthDebtDraft,
                    onSyncLiveMetrics = onSyncLiveWealthDebt,
                    onUpdateAdvisoryConfig = onUpdateAdvisoryConfig,
                    onExplainSurplusPlan = onExplainSurplusPlan,
                    onExplainDebtVsInvest = onExplainDebtVsInvest,
                    onDismissReport = onDismissAdvisoryReport,
                    modifier = Modifier.fillMaxSize()
                )
                else -> InvestorLearnScreen(
                    state = state,
                    advisoryConfig = advisoryConfig,
                    isDesktopView = isDesktopView,
                    onUpdateAdvisoryConfig = onUpdateAdvisoryConfig,
                    onAskGuruLesson = onAskGuruLesson,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
