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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TAG = "GeminiAiRepository"
private const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
private const val PRIMARY_TIMEOUT_MS = 30_000L
private const val FALLBACK_TIMEOUT_MS = 30_000L
private const val CHAT_TIMEOUT_MS = 45_000L
private const val VERIFY_TIMEOUT_MS = 20_000L
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

sealed class AiConnectionException(
    val userTitle: String,
    val userGuidance: String,
    val requiresReattachSetup: Boolean,
    message: String,
    cause: Throwable? = null
) : Exception(message, cause) {

    class MissingKey : AiConnectionException(
        userTitle = "Personal AI Not Connected",
        userGuidance = "Attach your own free Google AI Studio key so Budget Guru runs on your account instead of any developer plan.",
        requiresReattachSetup = true,
        message = "No personal Gemini API key is attached yet."
    )

    class InvalidOrRevokedKey(detail: String) : AiConnectionException(
        userTitle = "API Key Invalid or Rejected",
        userGuidance = "Your key was rejected, expired, or lacks Generative Language API access. Create or paste a fresh key from Google AI Studio.",
        requiresReattachSetup = true,
        message = detail
    )

    class QuotaOrBillingExhausted(detail: String) : AiConnectionException(
        userTitle = "AI Quota or Rate Limit Reached",
        userGuidance = "Your personal AI key hit its rate limit or quota. Switch to Gemini 3.5 Flash-Lite, wait a minute, or attach another key.",
        requiresReattachSetup = true,
        message = detail
    )

    class ModelUnavailable(detail: String) : AiConnectionException(
        userTitle = "Selected AI Model Unavailable",
        userGuidance = "This Gemini model isn't enabled for your key right now. Switch to Gemini 3.5 Flash-Lite or re-test your connection.",
        requiresReattachSetup = true,
        message = detail
    )

    class NetworkOrTimeout(detail: String, cause: Throwable? = null) : AiConnectionException(
        userTitle = "AI Connection Timed Out",
        userGuidance = "Could not reach Google AI servers. Check internet connectivity and retry, or open AI Setup to test your key.",
        requiresReattachSetup = false,
        message = detail,
        cause = cause
    )
}

data class AiVerificationResult(
    val modelOption: UserAiModelOption,
    val latencyMs: Long
)

class GeminiAiRepository(
    private val keyStore: UserAiKeyStore,
    private val currentUserId: String,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
) {

    private val insightsSchema: JSONObject by lazy {
        buildObjectSchema(
            mapOf(
                "observation" to stringSchema("Concise 1-2 sentence financial observation based on numbers"),
                "riskAlert" to stringSchema("Specific financial or emergency risk alert"),
                "opportunity" to stringSchema("Actionable savings, investment, or debt optimization opportunity"),
                "disciplineReminder" to stringSchema("Behavioral discipline reminder against impulse spending"),
                "motivationMessage" to stringSchema("Encouraging wealth mentor message aligned with user's streak and level")
            )
        )
    }

    private val purchaseSchema: JSONObject by lazy {
        buildObjectSchema(
            mapOf(
                "verdict" to enumSchema(listOf("BUY_NOW", "DELAY", "SAVE_FIRST", "AVOID"), "Recommended decision"),
                "headline" to stringSchema("Short punchy 5-10 word verdict headline"),
                "costVsValue" to stringSchema("Cost vs value & hours-of-work reality check"),
                "fomoTrapAnalysis" to stringSchema("Analysis of FOMO, social media hype, emotional spending, or marketing traps"),
                "coolingPeriodAdvice" to stringSchema("Specific cooling period or delayed gratification step"),
                "goalImpact" to stringSchema("How this affects savings, emergency fund, or wealth goals"),
                "realityCheck" to stringSchema("Reality Check answering: What objective evidence supports this purchase?"),
                "opportunityCost" to stringSchema("Opportunity Cost answering: What goal, safety reserve, or compounding must be sacrificed?")
            )
        )
    }

    private val safetyPlanSchema: JSONObject by lazy {
        buildObjectSchema(
            mapOf(
                "summary" to stringSchema("Overall 2-sentence resilience assessment"),
                "jobLossAction" to stringSchema("Concrete step for Job Loss readiness"),
                "medicalAction" to stringSchema("Concrete step for Medical Emergency readiness"),
                "familyAction" to stringSchema("Concrete step for Family Emergency readiness"),
                "recessionAction" to stringSchema("Concrete step for Economic Recession readiness")
            )
        )
    }

    private val advisoryReportSchema: JSONObject by lazy {
        buildObjectSchema(
            mapOf(
                "headline" to stringSchema("Clear 1-line summary of the recommended strategy or trade-off"),
                "whyGenerated" to stringSchema("1. Why this suggestion was generated based on the 5-Priority Financial Decision Hierarchy"),
                "benefits" to stringSchema("2. Concrete benefits and downside protections"),
                "risks" to stringSchema("3. Key risks, caveats, and why returns are never guaranteed"),
                "assumptions" to stringSchema("4. Explicit assumptions used (rates, stability, emergency target)"),
                "alternatives" to stringSchema("5. Practical alternative options (e.g., hybrid split or step-up)"),
                "longTermGoalImpact" to stringSchema("6. Impact on long-term wealth goals and cash flow freedom"),
                "educationalTakeaway" to stringSchema("Short educational principle to strengthen the user's independent decision-making")
            )
        )
    }

    private val guruSystemInstructionText = """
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

    suspend fun verifyAndAttachKey(
        rawApiKey: String,
        modelOption: UserAiModelOption
    ): Result<AiVerificationResult> = withContext(Dispatchers.IO) {
        val cleanedKey = UserAiKeyStore.sanitizeApiKey(rawApiKey)
        if (cleanedKey.length < 20) {
            return@withContext Result.failure(
                AiConnectionException.InvalidOrRevokedKey(
                    "That doesn't look like a complete Google AI Studio API key (usually starts with AIza...)."
                )
            )
        }
        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", "Reply with OK")))
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("maxOutputTokens", 128)
                    put("thinkingConfig", JSONObject().put("thinkingLevel", "MINIMAL"))
                }
            )
        }
        return@withContext try {
            val start = System.currentTimeMillis()
            withTimeout(VERIFY_TIMEOUT_MS) {
                try {
                    executeGenerateContent(
                        apiKey = cleanedKey,
                        modelId = modelOption.modelId,
                        payload = payload
                    )
                } catch (_: UnsupportedThinkingConfigException) {
                    val fallbackPayload = JSONObject(payload.toString()).apply {
                        getJSONObject("generationConfig").remove("thinkingConfig")
                    }
                    executeGenerateContent(
                        apiKey = cleanedKey,
                        modelId = modelOption.modelId,
                        payload = fallbackPayload
                    )
                }
            }
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            keyStore.saveCredentials(currentUserId, cleanedKey, modelOption, elapsed)
            Result.success(AiVerificationResult(modelOption = modelOption, latencyMs = elapsed))
        } catch (e: TimeoutCancellationException) {
            Result.failure(
                AiConnectionException.NetworkOrTimeout(
                    "Verification timed out while contacting Google AI. Check your internet and try again.",
                    e
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiConnectionException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(
                AiConnectionException.NetworkOrTimeout(
                    e.localizedMessage ?: "Failed to verify API key.",
                    e
                )
            )
        }
    }

    private fun requireApiKeyAndModel(): Pair<String, UserAiModelOption> {
        val key = keyStore.getApiKey(currentUserId)?.takeIf { it.isNotBlank() }
            ?: throw AiConnectionException.MissingKey()
        return key to keyStore.getModelOption(currentUserId)
    }

    private fun buildStructuredPayload(
        prompt: String,
        schema: JSONObject,
        thinkingLevel: String?,
        maxOutputTokens: Int
    ): JSONObject {
        val genConfig = JSONObject().apply {
            put("responseMimeType", "application/json")
            put("responseSchema", schema)
            put("maxOutputTokens", maxOutputTokens)
            if (!thinkingLevel.isNullOrBlank()) {
                put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))
            }
        }
        return JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                    }
                )
            )
            put("generationConfig", genConfig)
        }
    }

    private fun executeGenerateContent(
        apiKey: String,
        modelId: String,
        payload: JSONObject
    ): String {
        val url = "$GEMINI_BASE_URL/$modelId:generateContent"
        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val response = try {
            httpClient.newCall(request).execute()
        } catch (io: IOException) {
            throw AiConnectionException.NetworkOrTimeout(
                "Network error contacting Google AI: ${io.localizedMessage ?: "offline"}",
                io
            )
        }

        response.use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                if (resp.code == 400 && isThinkingConfigUnsupported(bodyStr)) {
                    throw UnsupportedThinkingConfigException(bodyStr)
                }
                throw classifyGeminiHttpError(resp.code, bodyStr)
            }
            val text = extractTextFromCandidateResponse(bodyStr)
            if (text.isBlank()) {
                throw IllegalStateException("Empty AI response for $modelId.")
            }
            return text
        }
    }

    private class UnsupportedThinkingConfigException(message: String) : Exception(message)

    private suspend fun generateStructuredJsonWithFallback(
        prompt: String,
        schema: JSONObject,
        primaryMaxTokens: Int,
        fallbackMaxTokens: Int,
        featureLabel: String
    ): JSONObject = withContext(Dispatchers.IO) {
        val (apiKey, primaryOption) = requireApiKeyAndModel()
        val fallbackOption = if (primaryOption == UserAiModelOption.FLASH_LITE) {
            UserAiModelOption.FLASH
        } else {
            UserAiModelOption.FLASH_LITE
        }

        suspend fun runAttempt(option: UserAiModelOption, timeoutMs: Long, maxTokens: Int): JSONObject {
            return withTimeout(timeoutMs) {
                val raw = try {
                    executeGenerateContent(
                        apiKey = apiKey,
                        modelId = option.modelId,
                        payload = buildStructuredPayload(prompt, schema, option.thinkingLevel, maxTokens)
                    )
                } catch (_: UnsupportedThinkingConfigException) {
                    executeGenerateContent(
                        apiKey = apiKey,
                        modelId = option.modelId,
                        payload = buildStructuredPayload(prompt, schema, null, maxTokens)
                    )
                }
                parseJsonObjectLenient(raw)
            }
        }

        try {
            runAttempt(primaryOption, PRIMARY_TIMEOUT_MS, primaryMaxTokens)
        } catch (keyErr: AiConnectionException.InvalidOrRevokedKey) {
            // Do not waste another call if key itself is invalid/revoked
            throw keyErr
        } catch (timeout: TimeoutCancellationException) {
            Log.w(TAG, "$featureLabel timed out on ${primaryOption.modelId}, retrying on ${fallbackOption.modelId}")
            runAttempt(fallbackOption, FALLBACK_TIMEOUT_MS, fallbackMaxTokens)
        } catch (quota: AiConnectionException.QuotaOrBillingExhausted) {
            Log.w(TAG, "$featureLabel hit quota on ${primaryOption.modelId}, trying ${fallbackOption.modelId}")
            runAttempt(fallbackOption, FALLBACK_TIMEOUT_MS, fallbackMaxTokens)
        } catch (unavail: AiConnectionException.ModelUnavailable) {
            Log.w(TAG, "$featureLabel model unavailable on ${primaryOption.modelId}, trying ${fallbackOption.modelId}")
            runAttempt(fallbackOption, FALLBACK_TIMEOUT_MS, fallbackMaxTokens)
        } catch (jsonErr: JSONException) {
            Log.w(TAG, "$featureLabel returned malformed JSON on ${primaryOption.modelId}, retrying on ${fallbackOption.modelId}")
            runAttempt(fallbackOption, FALLBACK_TIMEOUT_MS, fallbackMaxTokens)
        } catch (emptyErr: IllegalStateException) {
            Log.w(TAG, "$featureLabel returned empty output on ${primaryOption.modelId}, retrying on ${fallbackOption.modelId}")
            runAttempt(fallbackOption, FALLBACK_TIMEOUT_MS, fallbackMaxTokens)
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
                prompt = prompt,
                schema = insightsSchema,
                primaryMaxTokens = 1200,
                fallbackMaxTokens = 1536,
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
            Result.failure(AiConnectionException.NetworkOrTimeout("AI Insights timed out. Tap refresh to retry.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate dashboard insights: ${e.message}")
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
                prompt = prompt,
                schema = purchaseSchema,
                primaryMaxTokens = 1536,
                fallbackMaxTokens = 2048,
                featureLabel = "Purchase Advisor"
            )
            val verdict = PurchaseVerdict.fromRaw(json.optString("verdict", "DELAY"))
            Result.success(
                PurchaseAdviceResult(
                    verdict = verdict,
                    headline = json.requireText("headline", "Pause & evaluate before buying"),
                    costVsValue = json.requireText("costVsValue", "Compare cost against your hours of work."),
                    fomoTrapAnalysis = json.requireText("fomoTrapAnalysis", "Watch out for urgency or impulse triggers."),
                    coolingPeriodAdvice = json.requireText("coolingPeriodAdvice", "Wait 7 to 30 days before deciding."),
                    goalImpact = json.requireText("goalImpact", "Weigh this spend against your savings goals."),
                    hoursOfWork = hoursOfWork,
                    realityCheck = json.optString("realityCheck", ""),
                    opportunityCost = json.optString("opportunityCost", "")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Purchase advisor timed out", e)
            Result.failure(AiConnectionException.NetworkOrTimeout("Purchase Advisor timed out. Please try again.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Purchase advisor failed: ${e.message}")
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
                prompt = prompt,
                schema = safetyPlanSchema,
                primaryMaxTokens = 1200,
                fallbackMaxTokens = 1536,
                featureLabel = "safety plan"
            )
            val formatted = buildString {
                appendLine(json.requireText("summary", "Strengthen emergency reserves and core insurance coverage."))
                appendLine()
                appendLine("• Job Loss: ${json.requireText("jobLossAction", "Build 6 months of core expenses in liquid reserves.")}")
                appendLine("• Medical Emergency: ${json.requireText("medicalAction", "Verify active health insurance coverage limits.")}")
                appendLine("• Family Emergency: ${json.requireText("familyAction", "Ensure accessible emergency cash and nominee clarity.")}")
                append("• Economic Recession: ${json.requireText("recessionAction", "Keep fixed commitments low and maintain steady savings.")}")
            }
            Result.success(formatted)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Safety action plan timed out", e)
            Result.failure(AiConnectionException.NetworkOrTimeout("Safety plan generation timed out. Please try again.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Safety plan failed: ${e.message}")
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
                prompt = prompt,
                schema = advisoryReportSchema,
                primaryMaxTokens = 1600,
                fallbackMaxTokens = 2048,
                featureLabel = "surplus allocation advice"
            )
            Result.success(json.toExplainableReport())
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Surplus allocation explanation timed out", e)
            Result.failure(AiConnectionException.NetworkOrTimeout("Advisory explanation timed out. Please try again.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Surplus allocation explanation failed: ${e.message}")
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
                prompt = prompt,
                schema = advisoryReportSchema,
                primaryMaxTokens = 1600,
                fallbackMaxTokens = 2048,
                featureLabel = "debt vs investment analysis"
            )
            Result.success(json.toExplainableReport())
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Debt vs Invest explanation timed out", e)
            Result.failure(AiConnectionException.NetworkOrTimeout("Debt vs. Investment AI analysis timed out. Please try again.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Debt vs Invest explanation failed: ${e.message}")
            Result.failure(e)
        }
    }

    fun streamGuruChat(
        userMessage: String,
        historyPairs: List<Pair<String, String>>,
        profile: UserFinanceProfile,
        metrics: FinanceDashboardMetrics
    ): Flow<String> = flow {
        val (apiKey, primaryOption) = requireApiKeyAndModel()
        val fallbackOption = if (primaryOption == UserAiModelOption.FLASH_LITE) {
            UserAiModelOption.FLASH
        } else {
            UserAiModelOption.FLASH_LITE
        }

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

        val contentsArray = JSONArray()
        sanitizedHistory.takeLast(8).forEach { (role, msg) ->
            contentsArray.put(
                JSONObject().apply {
                    put("role", role)
                    put("parts", JSONArray().put(JSONObject().put("text", msg)))
                }
            )
        }
        contentsArray.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", "$contextHeader\n\nUser: $userMessage")))
            }
        )

        val accumulated = StringBuilder()

        suspend fun streamFromModel(option: UserAiModelOption, includeThinkingConfig: Boolean = true) {
            val payload = JSONObject().apply {
                put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", guruSystemInstructionText))))
                put("contents", contentsArray)
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("maxOutputTokens", if (option == UserAiModelOption.FLASH_LITE) 1024 else 1536)
                        if (includeThinkingConfig) {
                            put("thinkingConfig", JSONObject().put("thinkingLevel", option.thinkingLevel))
                        }
                    }
                )
            }

            val url = "$GEMINI_BASE_URL/${option.modelId}:streamGenerateContent?alt=sse"
            val request = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            withTimeout(CHAT_TIMEOUT_MS) {
                val response = try {
                    httpClient.newCall(request).execute()
                } catch (io: IOException) {
                    throw AiConnectionException.NetworkOrTimeout(
                        "Network error contacting Google AI: ${io.localizedMessage ?: "offline"}",
                        io
                    )
                }

                response.use { resp ->
                    if (!resp.isSuccessful) {
                        val errBody = resp.body?.string().orEmpty()
                        if (includeThinkingConfig && resp.code == 400 && isThinkingConfigUnsupported(errBody)) {
                            throw UnsupportedThinkingConfigException(errBody)
                        }
                        throw classifyGeminiHttpError(resp.code, errBody)
                    }
                    val body = resp.body ?: throw IllegalStateException("Empty SSE stream.")
                    body.byteStream().bufferedReader().use { reader ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val line = reader.readLine() ?: break
                            if (!line.startsWith("data:")) continue
                            val dataJson = line.removePrefix("data:").trim()
                            if (dataJson.isBlank() || dataJson == "[DONE]") continue
                            val chunkText = extractTextFromCandidateResponse(dataJson)
                            if (chunkText.isNotEmpty()) {
                                accumulated.append(chunkText)
                                emit(accumulated.toString())
                            }
                        }
                    }
                }
            }
        }

        suspend fun streamWithThinkingFallback(option: UserAiModelOption) {
            try {
                streamFromModel(option, includeThinkingConfig = true)
            } catch (_: UnsupportedThinkingConfigException) {
                streamFromModel(option, includeThinkingConfig = false)
            }
        }

        try {
            streamWithThinkingFallback(primaryOption)
        } catch (keyErr: AiConnectionException.InvalidOrRevokedKey) {
            throw keyErr
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException && accumulated.isBlank()) {
                Log.w(TAG, "Guru chat timed out on ${primaryOption.modelId}, falling back to ${fallbackOption.modelId}")
                streamWithThinkingFallback(fallbackOption)
            } else {
                throw e
            }
        } catch (e: AiConnectionException.QuotaOrBillingExhausted) {
            if (accumulated.isBlank()) {
                Log.w(TAG, "Guru chat hit quota on ${primaryOption.modelId}, trying ${fallbackOption.modelId}")
                streamWithThinkingFallback(fallbackOption)
            } else {
                throw e
            }
        } catch (e: AiConnectionException.ModelUnavailable) {
            if (accumulated.isBlank()) {
                Log.w(TAG, "Guru chat model unavailable on ${primaryOption.modelId}, trying ${fallbackOption.modelId}")
                streamWithThinkingFallback(fallbackOption)
            } else {
                throw e
            }
        }

        if (accumulated.isBlank()) {
            throw AiConnectionException.NetworkOrTimeout("AI Guru returned an empty response. Please try again.")
        }
    }.flowOn(Dispatchers.IO)

    private fun JSONObject.toExplainableReport(): ExplainableAdvisoryReport = ExplainableAdvisoryReport(
        headline = requireText("headline", "Transparent Strategy Breakdown"),
        whyGenerated = requireText("whyGenerated", "Aligned with your 5-Priority Financial Decision Hierarchy."),
        benefits = requireText("benefits", "Balances downside protection with steady wealth progress."),
        risks = requireText("risks", "Actual returns and inflation outcomes may vary."),
        assumptions = requireText("assumptions", "Assumes steady monthly cash flow and emergency buffer."),
        alternatives = requireText("alternatives", "Consider splitting extra surplus across debt and reserves."),
        longTermGoalImpact = requireText("longTermGoalImpact", "Improves long-term cash flow resilience."),
        educationalTakeaway = requireText("educationalTakeaway", "Protect downside first before taking market risk.")
    )

    companion object {
        private fun stringSchema(description: String): JSONObject = JSONObject().apply {
            put("type", "STRING")
            put("description", description)
        }

        private fun enumSchema(values: List<String>, description: String): JSONObject = JSONObject().apply {
            put("type", "STRING")
            put("enum", JSONArray(values))
            put("description", description)
        }

        private fun buildObjectSchema(properties: Map<String, JSONObject>): JSONObject {
            val propsJson = JSONObject()
            val requiredArr = JSONArray()
            properties.forEach { (key, schema) ->
                propsJson.put(key, schema)
                requiredArr.put(key)
            }
            return JSONObject().apply {
                put("type", "OBJECT")
                put("properties", propsJson)
                put("required", requiredArr)
            }
        }

        internal fun extractTextFromCandidateResponse(jsonBody: String): String {
            return try {
                val root = JSONObject(jsonBody)
                val candidates = root.optJSONArray("candidates") ?: return ""
                if (candidates.length() == 0) return ""
                val first = candidates.optJSONObject(0) ?: return ""
                val content = first.optJSONObject("content") ?: return ""
                val parts = content.optJSONArray("parts") ?: return ""
                buildString {
                    for (i in 0 until parts.length()) {
                        val part = parts.optJSONObject(i) ?: continue
                        if (part.optBoolean("thought", false)) continue
                        append(part.optString("text", ""))
                    }
                }
            } catch (_: Exception) {
                ""
            }
        }

        internal fun extractJsonObjectString(rawText: String): String {
            var trimmed = rawText.trim()
            if (trimmed.startsWith("```")) {
                trimmed = trimmed.removePrefix("```json").removePrefix("```").trim()
                if (trimmed.endsWith("```")) {
                    trimmed = trimmed.removeSuffix("```").trim()
                }
            }
            val start = trimmed.indexOf('{')
            val end = trimmed.lastIndexOf('}')
            return if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
        }

        internal fun parseJsonObjectLenient(rawText: String): JSONObject {
            return JSONObject(extractJsonObjectString(rawText))
        }

        internal fun isThinkingConfigUnsupported(responseBody: String): Boolean {
            val lower = responseBody.lowercase(Locale.US)
            return lower.contains("thinking") &&
                (lower.contains("unknown name") || lower.contains("not supported") || lower.contains("invalid"))
        }

        internal fun classifyGeminiHttpError(httpCode: Int, responseBody: String): AiConnectionException {
            val (status, message) = try {
                val errObj = JSONObject(responseBody).optJSONObject("error")
                val s = errObj?.optString("status", "").orEmpty()
                val m = errObj?.optString("message", "").orEmpty()
                s to m
            } catch (_: Exception) {
                "" to responseBody.take(240)
            }
            val combined = "$status $message".lowercase(Locale.US)
            val displayMsg = message.ifBlank { "Google AI returned HTTP $httpCode" }

            return when {
                httpCode == 429 ||
                    combined.contains("resource_exhausted") ||
                    combined.contains("quota") ||
                    combined.contains("rate limit") -> {
                    AiConnectionException.QuotaOrBillingExhausted(displayMsg)
                }
                httpCode == 401 ||
                    httpCode == 403 ||
                    combined.contains("api_key_invalid") ||
                    combined.contains("api key not valid") ||
                    combined.contains("permission_denied") ||
                    combined.contains("api_key_service_blocked") ||
                    combined.contains("unauthenticated") ||
                    (httpCode == 400 && (
                        combined.contains("api key") ||
                            combined.contains("api_key") ||
                            combined.contains("expired") ||
                            combined.contains("revoked")
                        )) -> {
                    AiConnectionException.InvalidOrRevokedKey(displayMsg)
                }
                httpCode == 404 ||
                    (httpCode == 400 && combined.contains("model") && combined.contains("not found")) -> {
                    AiConnectionException.ModelUnavailable(displayMsg)
                }
                httpCode in 500..599 -> {
                    AiConnectionException.NetworkOrTimeout("Google AI service is temporarily busy (HTTP $httpCode). Please try again.")
                }
                else -> {
                    AiConnectionException.NetworkOrTimeout(displayMsg)
                }
            }
        }
    }
}
