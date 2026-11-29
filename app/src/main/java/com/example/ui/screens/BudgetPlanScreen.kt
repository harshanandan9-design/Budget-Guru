package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AllocationBucket
import com.example.model.CashFlowGroup
import com.example.model.CashFlowItem
import com.example.model.DECIMAL_INPUT_REGEX
import com.example.model.FinanceDashboardMetrics
import com.example.model.FuturePurchaseItem
import com.example.model.FuturePurchaseStatus
import com.example.model.PurchasePriority
import com.example.model.UserFinanceProfile
import com.example.model.formatCurrency
import com.example.ui.components.LinearAllocationBar
import com.example.ui.theme.ChartCommitments
import com.example.ui.theme.ChartDisposable
import com.example.ui.theme.ChartInvestments
import com.example.ui.theme.ChartSavings
import com.example.ui.theme.MonoFigureMedium
import com.example.ui.theme.MonoFigureSmall
import com.example.viewmodel.FinanceOsUiState
import kotlin.math.roundToLong

@Composable
fun BudgetPlanScreen(
    state: FinanceOsUiState.Ready,
    isDesktopView: Boolean = false,
    onAddCashFlow: (String, CashFlowGroup, String, Double, Double) -> Unit,
    onDeleteCashFlow: (String) -> Unit,
    onUpdateAllocations: (Long, Long, Long, Long, Long) -> Unit,
    onAddExpense: (String, AllocationBucket, Double, String) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onAddFuturePurchase: (String, Double, Double, PurchasePriority, String, String) -> Unit,
    onFundFuturePurchase: (FuturePurchaseItem, Double) -> Unit,
    onUpdateFuturePurchaseStatus: (FuturePurchaseItem, FuturePurchaseStatus) -> Unit,
    onRemoveFuturePurchase: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSubTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf("Cash Flow OS", "Buckets & Spend", "Future Buys")

    var addCashFlowGroup by remember { mutableStateOf<CashFlowGroup?>(null) }
    var showAddExpenseDialog by remember { mutableStateOf(false) }
    var showAddFutureDialog by remember { mutableStateOf(false) }
    var fundTargetPurchase by remember { mutableStateOf<FuturePurchaseItem?>(null) }

    val currency = state.profile.currencyCode
    val metrics = state.metrics

    val maxContainerWidth = if (isDesktopView) 1280.dp else 680.dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = maxContainerWidth)
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 10.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                subTabs.forEachIndexed { idx, label ->
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = subTabs.size),
                        onClick = { selectedSubTab = idx },
                        selected = selectedSubTab == idx,
                        modifier = Modifier.testTag("budget_subtab_$idx")
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        Crossfade(
            targetState = selectedSubTab,
            animationSpec = tween(durationMillis = 150),
            label = "budget_subtab_transition",
            modifier = Modifier
                .widthIn(max = maxContainerWidth)
                .fillMaxWidth()
                .weight(1f)
        ) { tab ->
            when (tab) {
                0 -> {
                    val groupedCashFlows = remember(state.cashFlows) {
                        state.cashFlows.groupBy { it.group() }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        cashFlowOsItems(
                            metrics = metrics,
                            groupedCashFlows = groupedCashFlows,
                            currency = currency,
                            isDesktopView = isDesktopView,
                            onOpenAddGroup = { addCashFlowGroup = it },
                            onDeleteItem = onDeleteCashFlow
                        )
                    }
                }
                1 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        bucketsAndExpensesItems(
                            state = state,
                            currency = currency,
                            isDesktopView = isDesktopView,
                            onSaveAllocations = onUpdateAllocations,
                            onOpenAddExpense = { showAddExpenseDialog = true },
                            onDeleteExpense = onDeleteExpense
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        futurePurchasesItems(
                            purchases = state.futurePurchases,
                            futureBudgetTarget = metrics.futureBucketTarget,
                            currency = currency,
                            isDesktopView = isDesktopView,
                            onOpenAdd = { showAddFutureDialog = true },
                            onFund = { fundTargetPurchase = it },
                            onStatusChange = onUpdateFuturePurchaseStatus,
                            onRemove = onRemoveFuturePurchase
                        )
                    }
                }
            }
        }
    }

    addCashFlowGroup?.let { group ->
        AddCashFlowDialog(
            group = group,
            onDismiss = { addCashFlowGroup = null },
            onSave = { title, category, monthly, balance ->
                onAddCashFlow(title, group, category, monthly, balance)
                addCashFlowGroup = null
            }
        )
    }

    if (showAddExpenseDialog) {
        AddExpenseDialog(
            onDismiss = { showAddExpenseDialog = false },
            onSave = { title, bucket, amount, note ->
                onAddExpense(title, bucket, amount, note)
                showAddExpenseDialog = false
            }
        )
    }

    if (showAddFutureDialog) {
        AddFuturePurchaseDialog(
            onDismiss = { showAddFutureDialog = false },
            onSave = { title, cost, saved, priority, targetDate, notes ->
                onAddFuturePurchase(title, cost, saved, priority, targetDate, notes)
                showAddFutureDialog = false
            }
        )
    }

    fundTargetPurchase?.let { item ->
        ContributeAmountDialog(
            title = "Save Toward ${item.title}",
            onDismiss = { fundTargetPurchase = null },
            onConfirm = { amt ->
                onFundFuturePurchase(item, amt)
                fundTargetPurchase = null
            }
        )
    }
}

private fun LazyListScope.cashFlowOsItems(
    metrics: FinanceDashboardMetrics,
    groupedCashFlows: Map<CashFlowGroup, List<CashFlowItem>>,
    currency: String,
    isDesktopView: Boolean,
    onOpenAddGroup: (CashFlowGroup) -> Unit,
    onDeleteItem: (String) -> Unit
) {
    item(key = "cashflow_formula_summary") {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Step 5: Disposable Income Formula",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = formatCurrency(metrics.disposableIncome, currency),
                    style = MonoFigureMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "Income (${formatCurrency(metrics.totalIncome, currency)}) − Commitments (${formatCurrency(metrics.totalCommitments, currency)}) − Savings (${formatCurrency(metrics.totalMonthlySavings, currency)}) − Investments (${formatCurrency(metrics.totalMonthlyInvestments, currency)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }

    val groupConfigs = listOf(
        Triple(CashFlowGroup.INCOME, "Step 1: Monthly Income", null),
        Triple(CashFlowGroup.COMMITMENT_FIXED, "Step 2A: Fixed Expenses", ChartCommitments),
        Triple(CashFlowGroup.COMMITMENT_DEBT, "Step 2B: Debt & Loans", ChartCommitments),
        Triple(CashFlowGroup.SAVINGS, "Step 3: Savings", ChartSavings),
        Triple(CashFlowGroup.INVESTMENT, "Step 4: Investments", ChartInvestments)
    )

    if (isDesktopView) {
        val pairs = groupConfigs.chunked(2)
        items(items = pairs, key = { pair -> pair.joinToString("_") { it.first.name } }) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                pair.forEach { (group, heading, accentOverride) ->
                    CashFlowGroupCard(
                        group = group,
                        heading = heading,
                        accent = accentOverride ?: MaterialTheme.colorScheme.primary,
                        items = groupedCashFlows[group].orEmpty(),
                        currency = currency,
                        onOpenAddGroup = { onOpenAddGroup(group) },
                        onDeleteItem = onDeleteItem,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    } else {
        items(items = groupConfigs, key = { it.first.name }) { (group, heading, accentOverride) ->
            CashFlowGroupCard(
                group = group,
                heading = heading,
                accent = accentOverride ?: MaterialTheme.colorScheme.primary,
                items = groupedCashFlows[group].orEmpty(),
                currency = currency,
                onOpenAddGroup = { onOpenAddGroup(group) },
                onDeleteItem = onDeleteItem,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CashFlowGroupCard(
    group: CashFlowGroup,
    heading: String,
    accent: Color,
    items: List<CashFlowItem>,
    currency: String,
    onOpenAddGroup: () -> Unit,
    onDeleteItem: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val total = items.sumOf { it.monthlyAmount }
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(heading, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${formatCurrency(total, currency)} / month",
                        style = MonoFigureSmall,
                        color = accent
                    )
                }
                OutlinedButton(
                    onClick = onOpenAddGroup,
                    modifier = Modifier.testTag("add_${group.name.lowercase()}_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add $heading", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }

            if (items.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                items.forEachIndexed { idx, item ->
                    if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                            val balText = if (item.balanceAmount > 0.0) {
                                " • Balance: ${formatCurrency(item.balanceAmount, currency)}"
                            } else ""
                            Text(
                                text = "${item.category}$balText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = formatCurrency(item.monthlyAmount, currency),
                            style = MonoFigureSmall
                        )
                        IconButton(onClick = { onDeleteItem(item.id) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove ${item.title}")
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.bucketsAndExpensesItems(
    state: FinanceOsUiState.Ready,
    currency: String,
    isDesktopView: Boolean,
    onSaveAllocations: (Long, Long, Long, Long, Long) -> Unit,
    onOpenAddExpense: () -> Unit,
    onDeleteExpense: (String) -> Unit
) {
    if (isDesktopView) {
        item(key = "desktop_buckets_and_tracker") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                AllocationConfigCard(
                    profile = state.profile,
                    disposableIncome = state.metrics.disposableIncome,
                    currency = currency,
                    onSaveAllocations = onSaveAllocations,
                    modifier = Modifier.weight(1f)
                )
                BucketTrackerCard(
                    state = state,
                    currency = currency,
                    onOpenAddExpense = onOpenAddExpense,
                    onDeleteExpense = onDeleteExpense,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    } else {
        item(key = "bucket_allocation_config") {
            AllocationConfigCard(
                profile = state.profile,
                disposableIncome = state.metrics.disposableIncome,
                currency = currency,
                onSaveAllocations = onSaveAllocations,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item(key = "bucket_monthly_tracker") {
            BucketTrackerCard(
                state = state,
                currency = currency,
                onOpenAddExpense = onOpenAddExpense,
                onDeleteExpense = onDeleteExpense,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AllocationConfigCard(
    profile: UserFinanceProfile,
    disposableIncome: Double,
    currency: String,
    onSaveAllocations: (Long, Long, Long, Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    // Key remember strictly on allocation fields so unrelated XP/insights writes do not wipe user slider drags
    var necPct by remember(
        profile.allocationNecessitiesPct,
        profile.allocationUsefulPct,
        profile.allocationWantsPct,
        profile.allocationLuxuryPct,
        profile.allocationFuturePct
    ) { mutableStateOf(profile.allocationNecessitiesPct.toFloat()) }
    var usePct by remember(
        profile.allocationNecessitiesPct,
        profile.allocationUsefulPct,
        profile.allocationWantsPct,
        profile.allocationLuxuryPct,
        profile.allocationFuturePct
    ) { mutableStateOf(profile.allocationUsefulPct.toFloat()) }
    var wantPct by remember(
        profile.allocationNecessitiesPct,
        profile.allocationUsefulPct,
        profile.allocationWantsPct,
        profile.allocationLuxuryPct,
        profile.allocationFuturePct
    ) { mutableStateOf(profile.allocationWantsPct.toFloat()) }
    var luxPct by remember(
        profile.allocationNecessitiesPct,
        profile.allocationUsefulPct,
        profile.allocationWantsPct,
        profile.allocationLuxuryPct,
        profile.allocationFuturePct
    ) { mutableStateOf(profile.allocationLuxuryPct.toFloat()) }
    var futPct by remember(
        profile.allocationNecessitiesPct,
        profile.allocationUsefulPct,
        profile.allocationWantsPct,
        profile.allocationLuxuryPct,
        profile.allocationFuturePct
    ) { mutableStateOf(profile.allocationFuturePct.toFloat()) }
    var splitError by remember { mutableStateOf<String?>(null) }

    val totalPct = (necPct + usePct + wantPct + luxPct + futPct).roundToLong()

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
                Text("5-Bucket Allocation", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Total: $totalPct%",
                    style = MonoFigureSmall,
                    color = if (totalPct == 100L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            Text(
                text = "Distribute your ${formatCurrency(disposableIncome, currency)} disposable income:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            AllocationSliderRow("1. Necessities (Groceries, Transport, Medical)", necPct) { necPct = it; splitError = null }
            AllocationSliderRow("2. Useful (Courses, Books, Tools, Skills)", usePct) { usePct = it; splitError = null }
            AllocationSliderRow("3. Wants (Dining, Hobbies, Entertainment)", wantPct) { wantPct = it; splitError = null }
            AllocationSliderRow("4. Luxury (Gadgets, Vacations)", luxPct) { luxPct = it; splitError = null }
            AllocationSliderRow("5. Future Purchases Fund", futPct) { futPct = it; splitError = null }

            splitError?.let { err ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (totalPct != 100L) {
                    OutlinedButton(
                        onClick = {
                            val raw = listOf(necPct, usePct, wantPct, luxPct, futPct)
                            val sum = raw.sum()
                            if (sum <= 0f) {
                                necPct = 40f
                                usePct = 20f
                                wantPct = 15f
                                luxPct = 10f
                                futPct = 15f
                            } else {
                                val scaled = raw.map { ((it / sum) * 100f).roundToLong() }.toMutableList()
                                val diff = 100L - scaled.sum()
                                if (diff != 0L) {
                                    val maxIdx = scaled.indices.maxByOrNull { scaled[it] } ?: 0
                                    scaled[maxIdx] = (scaled[maxIdx] + diff).coerceAtLeast(0L)
                                }
                                necPct = scaled[0].toFloat()
                                usePct = scaled[1].toFloat()
                                wantPct = scaled[2].toFloat()
                                luxPct = scaled[3].toFloat()
                                futPct = scaled[4].toFloat()
                            }
                            splitError = null
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Auto-Balance 100%")
                    }
                }
                Button(
                    onClick = {
                        if (totalPct == 100L) {
                            splitError = null
                            onSaveAllocations(
                                necPct.roundToLong(),
                                usePct.roundToLong(),
                                wantPct.roundToLong(),
                                luxPct.roundToLong(),
                                futPct.roundToLong()
                            )
                        } else {
                            splitError = "Total is $totalPct%. Adjust sliders or tap Auto-Balance 100%."
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_bucket_split_button")
                ) {
                    Text("Save Bucket Split")
                }
            }
        }
    }
}

@Composable
private fun BucketTrackerCard(
    state: FinanceOsUiState.Ready,
    currency: String,
    onOpenAddExpense: () -> Unit,
    onDeleteExpense: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = state.metrics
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
                Text("Monthly Bucket Tracker", style = MaterialTheme.typography.titleMedium)
                Button(
                    onClick = onOpenAddExpense,
                    modifier = Modifier.testTag("log_expense_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Log Expense", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Log Spend")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            AllocationBucket.entries.forEach { bucket ->
                val target = metrics.bucketTargets[bucket] ?: 0.0
                val spent = metrics.bucketSpent[bucket] ?: 0.0
                val progress = if (target > 0.0) (spent / target).toFloat() else if (spent > 0.0) 1f else 0f
                val over = target > 0.0 && spent > target
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(bucket.label, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${formatCurrency(spent, currency)} / ${formatCurrency(target, currency)}",
                            style = MonoFigureSmall,
                            color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearAllocationBar(
                        progress = progress,
                        color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (state.expenses.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))
                Text("Recent Spend Logs", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                state.expenses.take(12).forEach { exp ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(exp.title, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = exp.bucketEnum().label + if (exp.note.isNotBlank()) " • ${exp.note}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(formatCurrency(exp.amount, currency), style = MonoFigureSmall)
                        IconButton(onClick = { onDeleteExpense(exp.id) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete expense")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AllocationSliderRow(
    label: String,
    value: Float,
    onChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("${value.roundToLong()}%", style = MonoFigureSmall)
        }
        Slider(
            value = value,
            onValueChange = { onChange(it.roundToLong().toFloat()) },
            valueRange = 0f..100f
        )
    }
}

private fun LazyListScope.futurePurchasesItems(
    purchases: List<FuturePurchaseItem>,
    futureBudgetTarget: Double,
    currency: String,
    isDesktopView: Boolean,
    onOpenAdd: () -> Unit,
    onFund: (FuturePurchaseItem) -> Unit,
    onStatusChange: (FuturePurchaseItem, FuturePurchaseStatus) -> Unit,
    onRemove: (String) -> Unit
) {
    item(key = "future_purchases_header") {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Future Purchases Bucket", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Monthly target: ${formatCurrency(futureBudgetTarget, currency)}",
                            style = MonoFigureSmall,
                            color = ChartDisposable
                        )
                    }
                    Button(
                        onClick = onOpenAdd,
                        modifier = Modifier.testTag("add_future_purchase_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add future purchase", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Item")
                    }
                }
            }
        }
    }

    if (purchases.isEmpty()) {
        item(key = "future_purchases_empty") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Filled.ShoppingCart,
                        contentDescription = "Empty future purchases",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("No Planned Purchases Yet", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Add big items like Laptop, Bike, Car, Travel, Home Setup, or Startup to save mindfully instead of buying on impulse.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else if (isDesktopView) {
        val pairs = purchases.chunked(2)
        items(items = pairs, key = { pair -> pair.joinToString("_") { it.id } }) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                pair.forEach { item ->
                    FuturePurchaseCard(
                        item = item,
                        currency = currency,
                        onFund = { onFund(item) },
                        onStatusChange = { status -> onStatusChange(item, status) },
                        onRemove = { onRemove(item.id) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    } else {
        items(items = purchases, key = { it.id }) { item ->
            FuturePurchaseCard(
                item = item,
                currency = currency,
                onFund = { onFund(item) },
                onStatusChange = { status -> onStatusChange(item, status) },
                onRemove = { onRemove(item.id) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FuturePurchaseCard(
    item: FuturePurchaseItem,
    currency: String,
    onFund: () -> Unit,
    onStatusChange: (FuturePurchaseStatus) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentStatus = item.statusEnum()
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Priority: ${item.priorityEnum().label} • Target: ${item.targetDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = when (currentStatus) {
                        FuturePurchaseStatus.BOUGHT -> MaterialTheme.colorScheme.primaryContainer
                        FuturePurchaseStatus.RECONSIDERED -> MaterialTheme.colorScheme.tertiaryContainer
                        FuturePurchaseStatus.COOLING -> MaterialTheme.colorScheme.secondaryContainer
                        FuturePurchaseStatus.SAVING -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = currentStatus.label,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Saved: ${formatCurrency(item.savedAmount, currency)}",
                    style = MonoFigureSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Cost: ${formatCurrency(item.cost, currency)}",
                    style = MonoFigureSmall
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            LinearAllocationBar(
                progress = item.progressFraction,
                color = MaterialTheme.colorScheme.primary
            )

            if (item.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(item.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val isFullyFunded = item.savedAmount >= item.cost
                if (!isFullyFunded) {
                    OutlinedButton(onClick = onFund) {
                        Text("+ Save")
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "Funded ✓",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (currentStatus == FuturePurchaseStatus.BOUGHT) {
                    FilledTonalButton(onClick = { onStatusChange(FuturePurchaseStatus.SAVING) }) {
                        Icon(Icons.Filled.Check, contentDescription = "Bought", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Bought")
                    }
                } else {
                    OutlinedButton(onClick = { onStatusChange(FuturePurchaseStatus.BOUGHT) }) {
                        Text("Buy Now")
                    }
                }

                when (currentStatus) {
                    FuturePurchaseStatus.COOLING -> {
                        FilledTonalButton(onClick = { onStatusChange(FuturePurchaseStatus.SAVING) }) {
                            Text("Resume Saving")
                        }
                    }
                    FuturePurchaseStatus.SAVING -> {
                        OutlinedButton(onClick = { onStatusChange(FuturePurchaseStatus.COOLING) }) {
                            Text("30d Cooling")
                        }
                    }
                    FuturePurchaseStatus.BOUGHT, FuturePurchaseStatus.RECONSIDERED -> {
                        OutlinedButton(onClick = { onStatusChange(FuturePurchaseStatus.SAVING) }) {
                            Text("Move to Saving")
                        }
                    }
                }

                if (currentStatus == FuturePurchaseStatus.RECONSIDERED) {
                    FilledTonalButton(onClick = { onStatusChange(FuturePurchaseStatus.SAVING) }) {
                        Icon(Icons.Filled.Check, contentDescription = "Reconsidered", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reconsidered")
                    }
                } else {
                    OutlinedButton(onClick = { onStatusChange(FuturePurchaseStatus.RECONSIDERED) }) {
                        Text("Reconsider")
                    }
                }

                TextButton(onClick = onRemove) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddCashFlowDialog(
    group: CashFlowGroup,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, Double) -> Unit
) {
    val categorySuggestions = when (group) {
        CashFlowGroup.INCOME -> listOf("Salary", "Freelance", "Business", "Rental", "Other")
        CashFlowGroup.COMMITMENT_FIXED -> listOf("Rent", "EMI", "Insurance", "Utilities", "Subscriptions", "Family Support")
        CashFlowGroup.COMMITMENT_DEBT -> listOf("Loans", "Credit Cards")
        CashFlowGroup.SAVINGS -> listOf("Emergency Fund", "Cash Savings", "Fixed Deposits", "Other Savings")
        CashFlowGroup.INVESTMENT -> listOf("Mutual Funds", "Stocks", "ETFs", "Gold", "Real Estate", "Other")
    }

    var selectedCategory by remember { mutableStateOf(categorySuggestions.first()) }
    var title by remember { mutableStateOf(categorySuggestions.first()) }
    var monthlyText by remember { mutableStateOf("") }
    var balanceText by remember { mutableStateOf("0") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val showBalanceField = group in listOf(
        CashFlowGroup.COMMITMENT_DEBT,
        CashFlowGroup.SAVINGS,
        CashFlowGroup.INVESTMENT
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add ${group.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categorySuggestions.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                title = cat
                                errorText = null
                            },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorText = null
                    },
                    label = { Text("Label") },
                    singleLine = true,
                    isError = errorText != null && title.isBlank()
                )
                OutlinedTextField(
                    value = monthlyText,
                    onValueChange = {
                        if (it.matches(DECIMAL_INPUT_REGEX)) {
                            monthlyText = it
                            errorText = null
                        }
                    },
                    label = { Text("Monthly Amount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = errorText != null
                )
                if (showBalanceField) {
                    OutlinedTextField(
                        value = balanceText,
                        onValueChange = {
                            if (it.matches(DECIMAL_INPUT_REGEX)) {
                                balanceText = it
                                errorText = null
                            }
                        },
                        label = {
                            Text(
                                if (group == CashFlowGroup.COMMITMENT_DEBT) "Outstanding Debt Balance"
                                else "Current Asset Balance"
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val monthly = monthlyText.toDoubleOrNull() ?: 0.0
                val balance = balanceText.toDoubleOrNull() ?: 0.0
                val cleanTitle = title.trim()
                when {
                    cleanTitle.isBlank() -> errorText = "Please enter a label."
                    cleanTitle.length > 80 -> errorText = "Label must be 80 characters or fewer."
                    monthly <= 0.0 && balance <= 0.0 -> errorText = "Enter a monthly amount or balance greater than 0."
                    monthly > 1_000_000_000.0 -> errorText = "Monthly amount cannot exceed 1,000,000,000."
                    balance > 10_000_000_000.0 -> errorText = "Balance cannot exceed 10,000,000,000."
                    else -> onSave(cleanTitle, selectedCategory, monthly, balance)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddExpenseDialog(
    onDismiss: () -> Unit,
    onSave: (String, AllocationBucket, Double, String) -> Unit
) {
    var selectedBucket by remember { mutableStateOf(AllocationBucket.NECESSITIES) }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Disposable Spend") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AllocationBucket.entries.forEach { bucket ->
                        FilterChip(
                            selected = selectedBucket == bucket,
                            onClick = { selectedBucket = bucket },
                            label = { Text(bucket.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What did you buy?") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        if (it.matches(DECIMAL_INPUT_REGEX)) {
                            amountText = it
                            errorText = null
                        }
                    },
                    label = { Text("Amount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = errorText != null
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Optional note") },
                    singleLine = true
                )
                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amountText.toDoubleOrNull() ?: 0.0
                val cleanTitle = title.trim().ifBlank { selectedBucket.label }
                val cleanNote = note.trim()
                when {
                    cleanTitle.length > 80 -> errorText = "Item title must be 80 characters or fewer."
                    cleanNote.length > 200 -> errorText = "Note must be 200 characters or fewer."
                    amt <= 0.0 -> errorText = "Enter an amount greater than 0."
                    amt > 1_000_000_000.0 -> errorText = "Amount cannot exceed 1,000,000,000."
                    else -> onSave(cleanTitle, selectedBucket, amt, cleanNote)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddFuturePurchaseDialog(
    onDismiss: () -> Unit,
    onSave: (String, Double, Double, PurchasePriority, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("") }
    var savedText by remember { mutableStateOf("0") }
    var priority by remember { mutableStateOf(PurchasePriority.MEDIUM) }
    var targetDate by remember { mutableStateOf("2027-06-01") }
    var notes by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Plan Future Purchase") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorText = null
                    },
                    label = { Text("Item (Laptop, Bike, Travel...)") },
                    singleLine = true,
                    isError = errorText != null && title.isBlank()
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = {
                        if (it.matches(DECIMAL_INPUT_REGEX)) {
                            costText = it
                            errorText = null
                        }
                    },
                    label = { Text("Estimated Cost") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = errorText != null && (costText.toDoubleOrNull() ?: 0.0) <= 0.0
                )
                OutlinedTextField(
                    value = savedText,
                    onValueChange = { if (it.matches(DECIMAL_INPUT_REGEX)) savedText = it },
                    label = { Text("Saved So Far") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PurchasePriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = targetDate,
                    onValueChange = {
                        targetDate = it
                        errorText = null
                    },
                    label = { Text("Target Date (YYYY-MM-DD)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Why does this matter?") },
                    singleLine = true
                )
                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val cost = costText.toDoubleOrNull() ?: 0.0
                val saved = savedText.toDoubleOrNull() ?: 0.0
                val cleanTitle = title.trim()
                val cleanDate = targetDate.trim()
                val cleanNotes = notes.trim()
                when {
                    cleanTitle.isBlank() -> errorText = "Please enter an item name."
                    cleanTitle.length > 80 -> errorText = "Item name must be 80 characters or fewer."
                    cost <= 0.0 -> errorText = "Estimated cost must be greater than 0."
                    cost > 1_000_000_000.0 -> errorText = "Estimated cost cannot exceed 1,000,000,000."
                    saved > cost -> errorText = "Saved amount cannot exceed the estimated cost."
                    cleanDate.isBlank() || cleanDate.length > 30 -> errorText = "Enter a target date (1-30 chars, e.g. 2027-06-01)."
                    cleanNotes.length > 300 -> errorText = "Notes must be 300 characters or fewer."
                    else -> onSave(cleanTitle, cost, saved, priority, cleanDate, cleanNotes)
                }
            }) { Text("Save Plan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
