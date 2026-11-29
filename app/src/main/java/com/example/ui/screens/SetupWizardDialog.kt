package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.CashFlowGroup
import com.example.model.CashFlowItem
import com.example.model.DECIMAL_INPUT_REGEX
import com.example.model.INTEGER_INPUT_REGEX
import com.example.model.formatCurrency
import com.example.ui.theme.MonoFigureLarge
import com.example.ui.theme.MonoFigureSmall

@Composable
fun SetupWizardDialog(
    initialCurrency: String,
    initialWorkHours: Long,
    existingCashFlows: List<CashFlowItem>,
    onDismiss: () -> Unit,
    onComplete: (
        salaryMonthly: Double,
        otherIncomeMonthly: Double,
        fixedExpensesMonthly: Double,
        debtEmiMonthly: Double,
        debtBalance: Double,
        monthlySavings: Double,
        emergencyFundBalance: Double,
        monthlyInvestments: Double,
        investmentPortfolioBalance: Double,
        workHoursPerMonth: Long,
        currencyCode: String
    ) -> Unit
) {
    var step by remember { mutableIntStateOf(1) }
    var currency by remember { mutableStateOf(initialCurrency) }
    var workHoursText by remember { mutableStateOf(initialWorkHours.toString()) }
    var stepError by remember { mutableStateOf<String?>(null) }

    val initialValues = remember(existingCashFlows) {
        val hasExisting = existingCashFlows.isNotEmpty()
        listOf(
            if (hasExisting) {
                formatEditableAmount(
                    existingCashFlows.filter { it.group() == CashFlowGroup.INCOME && it.category.equals("Salary", true) }
                        .sumOf { it.monthlyAmount }
                )
            } else "80000",
            if (hasExisting) {
                formatEditableAmount(
                    existingCashFlows.filter { it.group() == CashFlowGroup.INCOME && !it.category.equals("Salary", true) }
                        .sumOf { it.monthlyAmount }
                )
            } else "20000",
            if (hasExisting) {
                formatEditableAmount(
                    existingCashFlows.filter { it.group() == CashFlowGroup.COMMITMENT_FIXED }
                        .sumOf { it.monthlyAmount }
                )
            } else "25000",
            if (hasExisting) {
                formatEditableAmount(
                    existingCashFlows.filter { it.group() == CashFlowGroup.COMMITMENT_DEBT }
                        .sumOf { it.monthlyAmount }
                )
            } else "5000",
            if (hasExisting) {
                formatEditableAmount(
                    existingCashFlows.filter { it.group() == CashFlowGroup.COMMITMENT_DEBT }
                        .sumOf { it.balanceAmount }
                )
            } else "50000",
            if (hasExisting) {
                formatEditableAmount(
                    existingCashFlows.filter { it.group() == CashFlowGroup.SAVINGS }
                        .sumOf { it.monthlyAmount }
                )
            } else "10000",
            if (hasExisting) {
                formatEditableAmount(
                    existingCashFlows.filter { it.group() == CashFlowGroup.SAVINGS }
                        .sumOf { it.balanceAmount }
                )
            } else "120000",
            if (hasExisting) {
                formatEditableAmount(
                    existingCashFlows.filter { it.group() == CashFlowGroup.INVESTMENT }
                        .sumOf { it.monthlyAmount }
                )
            } else "20000",
            if (hasExisting) {
                formatEditableAmount(
                    existingCashFlows.filter { it.group() == CashFlowGroup.INVESTMENT }
                        .sumOf { it.balanceAmount }
                )
            } else "200000"
        )
    }

    var salaryText by remember { mutableStateOf(initialValues[0]) }
    var otherIncomeText by remember { mutableStateOf(initialValues[1]) }
    var fixedExpensesText by remember { mutableStateOf(initialValues[2]) }
    var debtEmiText by remember { mutableStateOf(initialValues[3]) }
    var debtBalanceText by remember { mutableStateOf(initialValues[4]) }
    var monthlySavingsText by remember { mutableStateOf(initialValues[5]) }
    var emergencyBalanceText by remember { mutableStateOf(initialValues[6]) }
    var monthlyInvestmentsText by remember { mutableStateOf(initialValues[7]) }
    var investmentBalanceText by remember { mutableStateOf(initialValues[8]) }

    val salary = salaryText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val otherIncome = otherIncomeText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val totalIncome = salary + otherIncome

    val fixedExp = fixedExpensesText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val debtEmi = debtEmiText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val debtBalance = debtBalanceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val totalCommitments = fixedExp + debtEmi

    val monthlySavings = monthlySavingsText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val emergencyBalance = emergencyBalanceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val monthlyInvestments = monthlyInvestmentsText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val investmentBalance = investmentBalanceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    val disposableIncome = totalIncome - totalCommitments - monthlySavings - monthlyInvestments
    val workHours = workHoursText.toLongOrNull()?.coerceIn(1L, 744L) ?: 160L
    val hourlyEarnings = if (totalIncome > 0.0) totalIncome / workHours else 0.0

    BackHandler {
        if (step > 1) step-- else onDismiss()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Step $step of 5 • Money OS Setup",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close setup wizard")
                    }
                }

                LinearProgressIndicator(
                    progress = { step / 5f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(tween(170)) { it / 6 * dir } + fadeIn(tween(150)))
                            .togetherWith(slideOutHorizontally(tween(150)) { -it / 6 * dir } + fadeOut(tween(130)))
                    },
                    label = "WizardStepTransition"
                ) { activeStep ->
                    Column {
                        when (activeStep) {
                            1 -> {
                                Text(
                                    text = "Step 1: Monthly Income",
                                    style = MaterialTheme.typography.headlineMedium
                                )
                                Text(
                                    text = "Capture your monthly income sources and working hours so Budget Guru can calculate hourly value.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("INR", "USD", "EUR").forEach { code ->
                                        FilterChip(
                                            selected = currency == code,
                                            onClick = { currency = code },
                                            label = { Text(code) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                NumericField("Monthly Salary", salaryText, { salaryText = it; stepError = null }, Modifier.testTag("wizard_salary_input"))
                                Spacer(modifier = Modifier.height(10.dp))
                                NumericField("Freelance / Business / Rental / Other", otherIncomeText, { otherIncomeText = it; stepError = null })
                                Spacer(modifier = Modifier.height(10.dp))
                                NumericField("Work Hours per Month (1-744, e.g. 160)", workHoursText, {
                                    if (it.matches(INTEGER_INPUT_REGEX)) {
                                        workHoursText = it
                                        stepError = null
                                    }
                                })
                        stepError?.let { err ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        SummaryBanner(
                            title = "Total Monthly Income",
                            value = formatCurrency(totalIncome, currency),
                            subtitle = "Hourly value: ${formatCurrency(hourlyEarnings, currency)}/hr"
                        )
                    }
                    2 -> {
                        Text(
                            text = "Step 2: Existing Commitments",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "Fixed monthly obligations (Rent, Insurance, Utilities, Subscriptions, Family Support) and Debt EMIs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        NumericField("Monthly Fixed Expenses", fixedExpensesText, { fixedExpensesText = it; stepError = null })
                        Spacer(modifier = Modifier.height(10.dp))
                        NumericField("Monthly Debt / Loan / Card EMIs", debtEmiText, { debtEmiText = it; stepError = null })
                        Spacer(modifier = Modifier.height(10.dp))
                        NumericField("Total Remaining Debt Balance (for Net Worth)", debtBalanceText, { debtBalanceText = it; stepError = null })
                        stepError?.let { err ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        SummaryBanner(
                            title = "Total Monthly Commitments",
                            value = formatCurrency(totalCommitments, currency),
                            subtitle = "Liabilities tracked: ${formatCurrency(debtBalance, currency)}"
                        )
                    }
                    3 -> {
                        Text(
                            text = "Step 3: Monthly Savings",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "Define your monthly savings target (Emergency Fund, Cash Savings, Fixed Deposits).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        NumericField("Monthly Savings Target", monthlySavingsText, { monthlySavingsText = it; stepError = null })
                        Spacer(modifier = Modifier.height(10.dp))
                        NumericField("Current Emergency & Cash Savings Balance", emergencyBalanceText, { emergencyBalanceText = it; stepError = null })
                        stepError?.let { err ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    4 -> {
                        Text(
                            text = "Step 4: Monthly Investments",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "Allocate toward compounding assets (Mutual Funds, Stocks, ETFs, Gold, Real Estate).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        NumericField("Monthly Investment Allocation", monthlyInvestmentsText, { monthlyInvestmentsText = it; stepError = null })
                        Spacer(modifier = Modifier.height(10.dp))
                        NumericField("Current Investment Portfolio Value", investmentBalanceText, { investmentBalanceText = it; stepError = null })
                        stepError?.let { err ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    5 -> {
                        Text(
                            text = "Step 5: Disposable Income",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "Income − Commitments − Savings − Investments",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (disposableIncome >= 0) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.errorContainer
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Disposable Income",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = formatCurrency(disposableIncome, currency),
                                    style = MonoFigureLarge,
                                    color = if (disposableIncome >= 0) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    }
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider()
                                Spacer(modifier = Modifier.height(10.dp))
                                FormulaLine("Income", formatCurrency(totalIncome, currency))
                                FormulaLine("− Commitments", formatCurrency(totalCommitments, currency))
                                FormulaLine("− Savings", formatCurrency(monthlySavings, currency))
                                FormulaLine("− Investments", formatCurrency(monthlyInvestments, currency))
                            }
                        }

                        if (disposableIncome < 0.0) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.Warning,
                                        contentDescription = "Negative disposable income",
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Outflows exceed monthly income by ${formatCurrency(-disposableIncome, currency)}. Consider lowering monthly investment/savings targets or trimming fixed commitments first.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }

                        if (existingCashFlows.size > 6) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Note: Applying the wizard replaces your ${existingCashFlows.size} itemized Cash Flow rows with these 6 summary rows. Expenses, Goals, and Future Buys remain untouched.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (step > 1) {
                        OutlinedButton(onClick = { stepError = null; step-- }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Back")
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    if (step < 5) {
                        Button(
                            onClick = {
                                val err = when (step) {
                                    1 -> {
                                        val hrs = workHoursText.toLongOrNull()
                                        when {
                                            salary > 1_000_000_000.0 || otherIncome > 1_000_000_000.0 ->
                                                "Monthly income items cannot exceed 1,000,000,000."
                                            hrs == null || hrs !in 1L..744L ->
                                                "Enter monthly work hours between 1 and 744."
                                            else -> null
                                        }
                                    }
                                    2 -> {
                                        if (fixedExp > 1_000_000_000.0 || debtEmi > 1_000_000_000.0 || debtBalance > 10_000_000_000.0) {
                                            "Enter valid limits (monthly <= 1B, remaining balance <= 10B)."
                                        } else null
                                    }
                                    3 -> {
                                        if (monthlySavings > 1_000_000_000.0 || emergencyBalance > 10_000_000_000.0) {
                                            "Enter valid limits (monthly <= 1B, balance <= 10B)."
                                        } else null
                                    }
                                    4 -> {
                                        if (monthlyInvestments > 1_000_000_000.0 || investmentBalance > 10_000_000_000.0) {
                                            "Enter valid limits (monthly <= 1B, balance <= 10B)."
                                        } else null
                                    }
                                    else -> null
                                }
                                if (err != null) {
                                    stepError = err
                                } else {
                                    stepError = null
                                    step++
                                }
                            },
                            modifier = Modifier.testTag("wizard_next_button")
                        ) {
                            Text("Next Step")
                        }
                    } else {
                        Button(
                            onClick = {
                                onComplete(
                                    salary,
                                    otherIncome,
                                    fixedExp,
                                    debtEmi,
                                    debtBalance,
                                    monthlySavings,
                                    emergencyBalance,
                                    monthlyInvestments,
                                    investmentBalance,
                                    workHours,
                                    currency
                                )
                            },
                            modifier = Modifier.testTag("wizard_finish_button")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = "Finish setup")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Launch Budget Guru")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NumericField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            if (input.isEmpty() || input.matches(DECIMAL_INPUT_REGEX)) {
                onValueChange(input)
            }
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun SummaryBanner(title: String, value: String, subtitle: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun FormulaLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(value, style = MonoFigureSmall)
    }
}

private fun formatEditableAmount(amount: Double): String {
    if (amount <= 0.0) return "0"
    val asLong = amount.toLong()
    return if (amount == asLong.toDouble()) asLong.toString()
    else String.format(java.util.Locale.US, "%.2f", amount).trimEnd('0').trimEnd('.')
}
