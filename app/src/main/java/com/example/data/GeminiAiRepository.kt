package com.example.data

import android.util.Log
import com.example.model.AdvisoryProfileConfig
import com.example.model.DashboardInsights
import com.example.model.DebtVsInvestComparison
import com.example.model.ExplainableAdvisoryReport
import com.example.model.FinanceDashboardMetrics
import com.example.model.PurchaseAdviceResult
import com.example.model.PurchaseClassification
import com.example.model.PurchaseVerdict
import com.example.model.SurplusAllocationPlan
import com.example.model.UserFinanceProfile
import com.example.model.WealthGoal
import com.example.model.formatCurrency
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONException
import org.json.JSONObject
import java.util.Locale

private const val TAG = "GeminiAiRepository"
private const val PRIMARY_MODEL_NAME = "gemini-3.5-flash-lite"
private const val FALLBACK_MODEL_NAME = "gemini-3.8-flash"
private const val PRIMARY_TIMEOUT_MS = 30_000L
private const val FALLBACK_TIMEOUT_MS = 30_000L
private const val CHAT_TIMEOUT_MS = 45_000L

class GeminiAiRepository {

    private val insightsSchema = Schema.obj(
        properties = mapOf(
            "observation" to Schema.string(description = "Concise 1-2 sentence financial observation based on numbers"),
            "riskAlert" to Schema.string(description = "Specific financial or emergency risk alert"),
            "opportunity" to Schema.string(description = "Actionable savings, investment, or debt optimization opportunity"),
            "disciplineReminder" to Schema.string(description = "Behavioral discipline reminder against impulse spending"),
            "motivationMessage" to Schema.string(description = "Encouraging wealth mentor message aligned with user's streak and level")
        )
    )

    private val purchaseSchema = Schema.obj(
        properties = mapOf(
            "verdict" to Schema.enumeration(
                values = listOf("BUY_NOW", "DELAY", "SAVE_FIRST", "AVOID"),
                description = "Recommended decision"
            ),
            "headline" to Schema.string(description = "Short punchy 5-10 word verdict headline"),
            "costVsValue" to Schema.string(description = "Cost vs value & hours-of-work reality check"),
            "fomoTrapAnalysis" to Schema.string(description = "Analysis of FOMO, social media hype, emotional spending, or marketing traps"),
            "coolingPeriodAdvice" to Schema.string(description = "Specific cooling period or delayed gratification step"),
            "goalImpact" to Schema.string(description = "How this affects savings, emergency fund, or wealth goals"),
            "realityCheck" to Schema.string(description = "Reality Check answering: What objective evidence supports this purchase?"),
            "opportunityCost" to Schema.string(description = "Opportunity Cost answering: What goal, safety reserve, or compounding must be sacrificed?")
        )
    )

    private val safetyPlanSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Overall 2-sentence resilience assessment"),
            "jobLossAction" to Schema.string(description = "Concrete step for Job Loss readiness"),
            "medicalAction" to Schema.string(description = "Concrete step for Medical Emergency readiness"),
            "familyAction" to Schema.string(description = "Concrete step for Family Emergency readiness"),
            "recessionAction" to Schema.string(description = "Concrete step for Economic Recession readiness")
        )
    )

    private val advisoryReportSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Clear 1-line summary of the recommended strategy or trade-off"),
            "whyGenerated" to Schema.string(description = "1. Why this suggestion was generated based on the 5-Priority Financial Decision Hierarchy"),
            "benefits" to Schema.string(description = "2. Concrete benefits and downside protections"),
            "risks" to Schema.string(description = "3. Key risks, caveats, and why returns are never guaranteed"),
            "assumptions" to Schema.string(description = "4. Explicit assumptions used (rates, stability, emergency target)"),
            "alternatives" to Schema.string(description = "5. Practical alternative options (e.g., hybrid split or step-up)"),
            "longTermGoalImpact" to Schema.string(description = "6. Impact on long-term wealth goals and cash flow freedom"),
            "educationalTakeaway" to Schema.string(description = "Short educational principle to strengthen the user's independent decision-making")
        )
    )

    private fun createStructuredModel(
        modelName: String,
        schema: Schema,
        level: ThinkingLevel,
        maxTokens: Int = 1536
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )
    }

    private val insightsModel by lazy {
        createStructuredModel(PRIMARY_MODEL_NAME, insightsSchema, ThinkingLevel.MINIMAL, maxTokens = 1200)
    }

    private val insightsFallbackModel by lazy {
        createStructuredModel(FALLBACK_MODEL_NAME, insightsSchema, ThinkingLevel.LOW, maxTokens = 1536)
    }

    private val purchaseModel by lazy {
        createStructuredModel(PRIMARY_MODEL_NAME, purchaseSchema, ThinkingLevel.MINIMAL, maxTokens = 1536)
    }

    private val purchaseFallbackModel by lazy {
        createStructuredModel(FALLBACK_MODEL_NAME, purchaseSchema, ThinkingLevel.LOW, maxTokens = 2048)
    }

    private val safetyModel by lazy {
        createStructuredModel(PRIMARY_MODEL_NAME, safetyPlanSchema, ThinkingLevel.MINIMAL, maxTokens = 1200)
    }

    private val safetyFallbackModel by lazy {
        createStructuredModel(FALLBACK_MODEL_NAME, safetyPlanSchema, ThinkingLevel.LOW, maxTokens = 1536)
    }

    private val advisoryReportModel by lazy {
        createStructuredModel(PRIMARY_MODEL_NAME, advisoryReportSchema, ThinkingLevel.MINIMAL, maxTokens = 1600)
    }

    private val advisoryReportFallbackModel by lazy {
        createStructuredModel(FALLBACK_MODEL_NAME, advisoryReportSchema, ThinkingLevel.LOW, maxTokens = 2048)
    }

    private val guruSystemInstruction by lazy {
        content {
            text(
                """
                You are Budget Guru — a cautious, goal-oriented Personal Finance Advisor, Behavioral Finance Coach, and Financial Educator.
                Evaluate all finances in the strict 5-Priority Financial Decision Hierarchy:
                1. Essential Living Expenses -> 2. Emergency Fund -> 3. High-Interest Debt -> 4. Goal-Based Savings -> 5. Long-Term Diversified Investing.
                Golden Rules:
                - Protect downside first; maintain emergency reserves; prioritize high-interest debt before aggressive investing.
                - Never recommend specific stocks/funds/products, never guarantee returns, never promote speculation or investing borrowed money, and never push products the user does not understand.
                - Protect against FOMO, panic selling, trend-chasing, emotional spending, and social media hype using Reality Checks ("What evidence supports this?") and Opportunity Cost ("What must be sacrificed?").
                - Whenever explaining a recommendation, clearly cover why it fits, benefits, risks, assumptions, alternatives, and goal impact while teaching sound habits.
                - Keep replies crisp, structured with clear bullet points, and actionable in under 190 words.
                """.trimIndent()
            )
        }
    }

    private val guruChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = guruSystemInstruction
        )
    }

    private val guruChatFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = generationConfig {
                maxOutputTokens = 1536
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = guruSystemInstruction
        )
    }

    /**
     * Collects a structured JSON response via streaming on [Dispatchers.IO] to minimize latency
     * and automatically falls back to the low-latency Lite model if the primary model times out
     * or returns truncated/incomplete JSON.
     */
    private suspend fun generateStructuredJsonWithFallback(
        primaryModel: GenerativeModel,
        fallbackModel: GenerativeModel,
        prompt: String,
        featureLabel: String
    ): JSONObject = withContext(Dispatchers.IO) {
        suspend fun streamParsedJson(model: GenerativeModel, timeoutMs: Long): JSONObject {
            val sb = StringBuilder()
            withTimeout(timeoutMs) {
                model.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
            }
            val raw = sb.toString().trim()
            if (raw.isBlank()) {
                throw IllegalStateException("Empty AI response for $featureLabel.")
            }
            return JSONObject(raw)
        }

        try {
            streamParsedJson(primaryModel, PRIMARY_TIMEOUT_MS)
        } catch (timeout: TimeoutCancellationException) {
            Log.w(TAG, "$featureLabel timed out on $PRIMARY_MODEL_NAME, retrying on $FALLBACK_MODEL_NAME", timeout)
            streamParsedJson(fallbackModel, FALLBACK_TIMEOUT_MS)
        } catch (jsonErr: JSONException) {
            Log.w(TAG, "$featureLabel returned incomplete JSON on $PRIMARY_MODEL_NAME, retrying on $FALLBACK_MODEL_NAME", jsonErr)
            streamParsedJson(fallbackModel, FALLBACK_TIMEOUT_MS)
        } catch (emptyErr: IllegalStateException) {
            Log.w(TAG, "$featureLabel returned empty stream on $PRIMARY_MODEL_NAME, retrying on $FALLBACK_MODEL_NAME", emptyErr)
            streamParsedJson(fallbackModel, FALLBACK_TIMEOUT_MS)
        }
    }

    private fun JSONObject.requireText(key: String, fallback: String): String {
        val value = optString(key, "").trim()
        return value.ifBlank { fallback }
    }

    suspend fun generateDashboardInsights(
        profile: UserFinanceProfile,
        metrics: FinanceDashboardMetrics,
        goals: List<WealthGoal>
    ): Result<DashboardInsights> {
        val c = profile.currencyCode
        val goalSummary = if (goals.isEmpty()) "None set yet"
        else goals.joinToString("; ") { "${it.title}: ${formatCurrency(it.currentAmount, c)}/${formatCurrency(it.targetAmount, c)}" }

        val prompt = """
            Analyze this Personal Finance OS snapshot and generate 5 concise, high-signal insights:
            - Currency: $c
            - Monthly Income: ${formatCurrency(metrics.totalIncome, c)}
            - Total Commitments (Fixed + Debt): ${formatCurrency(metrics.totalCommitments, c)}
            - Monthly Savings: ${formatCurrency(metrics.totalMonthlySavings, c)}
            - Monthly Investments: ${formatCurrency(metrics.totalMonthlyInvestments, c)}
            - Disposable Income: ${formatCurrency(metrics.disposableIncome, c)}
            - Net Worth: ${formatCurrency(metrics.netWorth, c)}
            - Emergency Runway: ${String.format(Locale.US, "%.1f", metrics.emergencyCoverageMonths)} months (Target ${profile.emergencyTargetMonths} mos)
            - Uncertainty Readiness Score: ${metrics.readinessScore}/100
            - Discipline Score: ${metrics.disciplineScore}/100 (Level ${metrics.level.levelNumber}: ${metrics.level.title}, Streak: ${profile.streakDays} days)
            - Goals: $goalSummary
            Keep each field crisp (1-2 sentences max), practical, and tailored to the numbers.
        """.trimIndent()

        return try {
            val json = generateStructuredJsonWithFallback(
                primaryModel = insightsModel,
                fallbackModel = insightsFallbackModel,
                prompt = prompt,
                featureLabel = "dashboard insights"
            )
            Result.success(
                DashboardInsights(
                    observation = json.requireText("observation", "Review your monthly cash flow allocation."),
                    riskAlert = json.requireText("riskAlert", "Keep monitoring your emergency buffer and fixed obligations."),
                    opportunity = json.requireText("opportunity", "Automate surplus cash toward high-priority goals."),
                    disciplineReminder = json.requireText("disciplineReminder", "Pause 30 days before non-essential purchases."),
                    motivationMessage = json.requireText("motivationMessage", "Every mindful decision strengthens your financial freedom.")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Dashboard insights timed out", e)
            Result.failure(IllegalStateException("AI Insights timed out. Check your connection and tap refresh to retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate dashboard insights", e)
            Result.failure(e)
        }
    }

    suspend fun evaluatePurchase(
        itemName: String,
        cost: Double,
        classification: PurchaseClassification,
        improvesIncome: Boolean,
        improvesProductivity: Boolean,
        alignsWithGoals: Boolean,
        canWait30Days: Boolean,
        contextNote: String,
        hoursOfWork: Double,
        profile: UserFinanceProfile,
        metrics: FinanceDashboardMetrics
    ): Result<PurchaseAdviceResult> {
        val c = profile.currencyCode
        val prompt = """
            Evaluate this pre-purchase decision as a Behavioral Financial Coach & Accountability Partner:
            - Item: $itemName
            - Cost: ${formatCurrency(cost, c)}
            - Hours of Work Required: ${String.format(Locale.US, "%.1f", hoursOfWork)} hours (at ${formatCurrency(metrics.hourlyEarnings, c)}/hr)
            - Classification: ${classification.label}
            - Improves Income?: $improvesIncome
            - Improves Productivity?: $improvesProductivity
            - Aligns with Long-term Goals?: $alignsWithGoals
            - Can Wait 30 Days?: $canWait30Days
            - User Context / Sale / Emotional Trigger: ${contextNote.ifBlank { "None provided" }}
            - User Monthly Disposable Income: ${formatCurrency(metrics.disposableIncome, c)}
            - User Emergency Runway: ${String.format(Locale.US, "%.1f", metrics.emergencyCoverageMonths)} months
            - User Net Worth: ${formatCurrency(metrics.netWorth, c)}
            
            Rules:
            - Never encourage impulse spending. If emergency runway < 3 months or cost exceeds disposable income for a Want/Luxury, favor SAVE_FIRST, DELAY, or AVOID.
            - Include a sharp Behavioral Finance Reality Check ("What evidence supports this decision?") and Opportunity Cost ("What goal or reserve is sacrificed?").
        """.trimIndent()

        return try {
            val json = generateStructuredJsonWithFallback(
                primaryModel = purchaseModel,
                fallbackModel = purchaseFallbackModel,
                prompt = prompt,
                featureLabel = "Purchase Advisor"
            )
            val verdict = PurchaseVerdict.fromRaw(json.getString("verdict"))
            Result.success(
                PurchaseAdviceResult(
                    verdict = verdict,
                    headline = json.getString("headline"),
                    costVsValue = json.getString("costVsValue"),
                    fomoTrapAnalysis = json.getString("fomoTrapAnalysis"),
                    coolingPeriodAdvice = json.getString("coolingPeriodAdvice"),
                    goalImpact = json.getString("goalImpact"),
                    hoursOfWork = hoursOfWork,
                    realityCheck = json.optString("realityCheck", ""),
                    opportunityCost = json.optString("opportunityCost", "")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Purchase advisor timed out", e)
            Result.failure(IllegalStateException("Purchase Advisor timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Purchase advisor failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateSafetyActionPlan(
        profile: UserFinanceProfile,
        metrics: FinanceDashboardMetrics
    ): Result<String> {
        val c = profile.currencyCode
        val prompt = """
            Generate a crisp 4-scenario Uncertainty Readiness Action Plan:
            - Monthly Commitments: ${formatCurrency(metrics.totalCommitments, c)}
            - Emergency Fund: ${formatCurrency(metrics.emergencyFundBalance, c)} (${String.format(Locale.US, "%.1f", metrics.emergencyCoverageMonths)} months vs ${profile.emergencyTargetMonths} mo target)
            - Health Insurance: ${if (profile.hasHealthInsurance) "Active (${formatCurrency(profile.healthCoverAmount, c)})" else "Missing"}
            - Term Life Insurance: ${if (profile.hasTermLifeInsurance) "Active (${formatCurrency(profile.termCoverAmount, c)})" else "Missing"}
            - Disability Cover: ${if (profile.hasDisabilityCover) "Active" else "Missing"}
            - Debt Commitments: ${formatCurrency(metrics.totalDebtCommitments, c)}/mo
            - Overall Readiness Score: ${metrics.readinessScore}/100
        """.trimIndent()

        return try {
            val json = generateStructuredJsonWithFallback(
                primaryModel = safetyModel,
                fallbackModel = safetyFallbackModel,
                prompt = prompt,
                featureLabel = "safety plan"
            )
            val formatted = buildString {
                appendLine(json.getString("summary"))
                appendLine()
                appendLine("• Job Loss: ${json.getString("jobLossAction")}")
                appendLine("• Medical Emergency: ${json.getString("medicalAction")}")
                appendLine("• Family Emergency: ${json.getString("familyAction")}")
                append("• Economic Recession: ${json.getString("recessionAction")}")
            }
            Result.success(formatted)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Safety action plan timed out", e)
            Result.failure(IllegalStateException("Safety plan generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Safety plan failed", e)
            Result.failure(e)
        }
    }

    suspend fun explainSurplusAllocationWithAi(
        profile: UserFinanceProfile,
        metrics: FinanceDashboardMetrics,
        config: AdvisoryProfileConfig,
        plan: SurplusAllocationPlan,
        assumedDebtApr: Double
    ): Result<ExplainableAdvisoryReport> {
        val c = profile.currencyCode
        val prompt = """
            Explain this Surplus Cash Allocation Plan using the 5-Priority Financial Decision Hierarchy and all 6 explanation dimensions:
            - Currency: $c
            - Monthly Surplus Evaluated: ${formatCurrency(plan.surplusAmount, c)}
            - Recommended Split: ${plan.debtReductionPct}% Debt Reduction (${formatCurrency(plan.debtReductionAmount, c)}), ${plan.emergencyFundPct}% Emergency Fund (${formatCurrency(plan.emergencyFundAmount, c)}), ${plan.goalSavingsPct}% Goal Savings (${formatCurrency(plan.goalSavingsAmount, c)}), ${plan.investmentsPct}% Long-Term Investments (${formatCurrency(plan.investmentsAmount, c)})
            - User Context: Income=${formatCurrency(metrics.totalIncome, c)}, DebtBalance=${formatCurrency(metrics.totalLiabilities, c)} (~${String.format(Locale.US, "%.1f", assumedDebtApr)}% APR), EmergencyRunway=${String.format(Locale.US, "%.1f", metrics.emergencyCoverageMonths)}m, Stability=${config.incomeStability.label}, Dependents=${config.dependentsCount}, RiskTolerance=${config.riskTolerance.label}, AssetUnderstanding=${config.understandingChecksCount}/4
            - Primary Focus Reason: ${plan.primaryFocusReason}
            
            Golden Rules: Never recommend specific investment products or tickers, never guarantee returns, never suggest borrowed investing, protect downside first, and educate clearly.
        """.trimIndent()

        return try {
            val json = generateStructuredJsonWithFallback(
                primaryModel = advisoryReportModel,
                fallbackModel = advisoryReportFallbackModel,
                prompt = prompt,
                featureLabel = "surplus allocation advice"
            )
            Result.success(
                ExplainableAdvisoryReport(
                    headline = json.getString("headline"),
                    whyGenerated = json.getString("whyGenerated"),
                    benefits = json.getString("benefits"),
                    risks = json.getString("risks"),
                    assumptions = json.getString("assumptions"),
                    alternatives = json.getString("alternatives"),
                    longTermGoalImpact = json.getString("longTermGoalImpact"),
                    educationalTakeaway = json.getString("educationalTakeaway")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Surplus allocation explanation timed out", e)
            Result.failure(IllegalStateException("Advisory explanation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Surplus allocation explanation failed", e)
            Result.failure(e)
        }
    }

    suspend fun explainDebtVsInvestmentWithAi(
        profile: UserFinanceProfile,
        config: AdvisoryProfileConfig,
        comparison: DebtVsInvestComparison
    ): Result<ExplainableAdvisoryReport> {
        val c = profile.currencyCode
        val prompt = """
            Analyze this Debt vs. Investment comparison scenario fairly, explaining trade-offs (never blind recommendations, never guarantee returns):
            - Currency: $c
            - Loan Balance: ${formatCurrency(comparison.loanBalance, c)} at ${String.format(Locale.US, "%.1f", comparison.loanAprPct)}% APR, EMI=${formatCurrency(comparison.monthlyEmi, c)}/mo
            - Extra Surplus Considered: ${formatCurrency(comparison.extraMonthlySurplus, c)}/mo
            - Expected Return Assumed (Scenario Only): ${String.format(Locale.US, "%.1f", comparison.expectedAnnualReturnPct)}% p.a.
            - Option A (Pay Debt Faster): Payoff in ${comparison.acceleratedMonthsToPayoff} mos (saves ${comparison.monthsSaved} mos), Guaranteed Interest Saved=${formatCurrency(comparison.guaranteedInterestSaved, c)}
            - Option B (Invest Surplus & Keep Debt): Payoff in ${comparison.baselineMonthsToPayoff} mos, Projected Investment Gain=${formatCurrency(comparison.projectedInvestmentGain, c)} (not guaranteed)
            - Risk Tolerance: ${config.riskTolerance.label}
            
            Include all 6 explanation pillars (whyGenerated, benefits, risks, assumptions, alternatives, longTermGoalImpact) and mention explicitly that actual investment returns vary while avoided debt interest is guaranteed.
        """.trimIndent()

        return try {
            val json = generateStructuredJsonWithFallback(
                primaryModel = advisoryReportModel,
                fallbackModel = advisoryReportFallbackModel,
                prompt = prompt,
                featureLabel = "debt vs investment analysis"
            )
            Result.success(
                ExplainableAdvisoryReport(
                    headline = json.getString("headline"),
                    whyGenerated = json.getString("whyGenerated"),
                    benefits = json.getString("benefits"),
                    risks = json.getString("risks"),
                    assumptions = json.getString("assumptions"),
                    alternatives = json.getString("alternatives"),
                    longTermGoalImpact = json.getString("longTermGoalImpact"),
                    educationalTakeaway = json.getString("educationalTakeaway")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Debt vs Invest explanation timed out", e)
            Result.failure(IllegalStateException("Debt vs. Investment AI analysis timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Debt vs Invest explanation failed", e)
            Result.failure(e)
        }
    }

    fun streamGuruChat(
        userMessage: String,
        historyPairs: List<Pair<String, String>>,
        profile: UserFinanceProfile,
        metrics: FinanceDashboardMetrics
    ): Flow<String> = flow {
        val c = profile.currencyCode
        val contextHeader = """
            [User Snapshot: Income=${formatCurrency(metrics.totalIncome, c)}, Commitments=${formatCurrency(metrics.totalCommitments, c)}, Savings=${formatCurrency(metrics.totalMonthlySavings, c)}, Investments=${formatCurrency(metrics.totalMonthlyInvestments, c)}, Disposable=${formatCurrency(metrics.disposableIncome, c)}, NetWorth=${formatCurrency(metrics.netWorth, c)}, Readiness=${metrics.readinessScore}/100, Discipline=${metrics.disciplineScore}/100, Level=${profile.xp} XP, Streak=${profile.streakDays}d]
        """.trimIndent()

        val sanitizedHistory = mutableListOf<Pair<String, String>>()
        for ((role, msg) in historyPairs) {
            if (msg.isBlank()) continue
            if (sanitizedHistory.isEmpty() && role != "user") continue
            if (sanitizedHistory.isNotEmpty() && sanitizedHistory.last().first == role) continue
            sanitizedHistory.add(role to msg)
        }
        if (sanitizedHistory.lastOrNull()?.first == "user") {
            sanitizedHistory.removeAt(sanitizedHistory.lastIndex)
        }
        val chatHistory = sanitizedHistory.takeLast(8).map { (role, msg) ->
            content(role) { text(msg) }
        }

        val fullPrompt = "$contextHeader\n\nUser: $userMessage"
        val accumulated = StringBuilder()

        suspend fun streamFrom(model: GenerativeModel) {
            val chat = model.startChat(history = chatHistory)
            withTimeout(CHAT_TIMEOUT_MS) {
                chat.sendMessageStream(fullPrompt).collect { chunk ->
                    val chunkText = chunk.text.orEmpty()
                    if (chunkText.isNotEmpty()) {
                        accumulated.append(chunkText)
                        emit(accumulated.toString())
                    }
                }
            }
        }

        try {
            streamFrom(guruChatModel)
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException && accumulated.isBlank()) {
                Log.w(TAG, "Guru chat timed out on $PRIMARY_MODEL_NAME, falling back to $FALLBACK_MODEL_NAME", e)
                streamFrom(guruChatFallbackModel)
            } else {
                throw e
            }
        } catch (e: Exception) {
            if (accumulated.isBlank()) {
                Log.w(TAG, "Guru chat failed on $PRIMARY_MODEL_NAME, falling back to $FALLBACK_MODEL_NAME", e)
                streamFrom(guruChatFallbackModel)
            } else {
                throw e
            }
        }

        if (accumulated.isBlank()) {
            throw IllegalStateException("AI Guru returned an empty response.")
        }
    }.flowOn(Dispatchers.IO)
}
