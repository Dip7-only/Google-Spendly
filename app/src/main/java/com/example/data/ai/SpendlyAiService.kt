package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.domain.model.AiBudgetPlanResult
import com.example.domain.model.AiCategoryBudgetProposal
import com.example.domain.model.AiChatMessage
import com.example.domain.model.AiChatRole
import com.example.domain.model.AiLanguage
import com.example.domain.model.AiMonthlyRecapAnalysis
import com.example.domain.model.AiReportNarrative
import com.example.domain.model.AiSavingsCoachingResult
import com.example.domain.model.AiSmartInsightsResult
import com.example.domain.model.AiTransactionDraft
import com.example.domain.model.Category
import com.example.domain.model.CurrencyOption
import com.example.domain.model.MonthlyRecapReport
import com.example.domain.model.PaymentMethod
import com.example.domain.model.ReceiptScanResult
import com.example.domain.model.SavingsGoal
import com.example.domain.model.TransactionType
import com.example.domain.model.TransactionWithDetails
import com.example.domain.util.DateUtils
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.time.LocalDate
import java.util.concurrent.ConcurrentLinkedDeque
import kotlin.math.roundToLong

sealed interface AiCallResult<out T> {
    data class Success<T>(val data: T) : AiCallResult<T>
    data class Error(val message: String, val isOffline: Boolean = false) : AiCallResult<Nothing>
}

sealed interface AiStreamChunk {
    data class Delta(val accumulatedText: String) : AiStreamChunk
    data class Completed(val cleanText: String, val followUps: List<String>) : AiStreamChunk
    data class Error(val message: String, val isOffline: Boolean = false) : AiStreamChunk
}

interface SpendlyAiEngine {
    val modelName: String
    fun isNetworkAvailable(): Boolean
    fun streamChatReply(
        userMessage: String,
        history: List<AiChatMessage>,
        snapshot: FinancialSnapshotSummary,
        language: AiLanguage
    ): Flow<AiStreamChunk>

    suspend fun generateSmartInsights(
        snapshot: FinancialSnapshotSummary,
        language: AiLanguage
    ): AiCallResult<AiSmartInsightsResult>

    suspend fun generateBudgetPlan(
        snapshot: FinancialSnapshotSummary,
        categories: List<Category>,
        currency: CurrencyOption,
        language: AiLanguage
    ): AiCallResult<AiBudgetPlanResult>

    suspend fun generateSavingsCoaching(
        snapshot: FinancialSnapshotSummary,
        goals: List<SavingsGoal>,
        currency: CurrencyOption,
        language: AiLanguage
    ): AiCallResult<AiSavingsCoachingResult>

    suspend fun parseNaturalTransaction(
        rawInput: String,
        categories: List<Category>,
        existingTransactions: List<TransactionWithDetails>,
        currency: CurrencyOption,
        language: AiLanguage
    ): AiCallResult<AiTransactionDraft>

    suspend fun generateReportNarrative(
        periodLabel: String,
        reportContextText: String,
        language: AiLanguage
    ): AiCallResult<AiReportNarrative>

    suspend fun generateMonthlyRecapAnalysis(
        recap: MonthlyRecapReport,
        currency: CurrencyOption,
        language: AiLanguage,
        isManualGeneration: Boolean
    ): AiCallResult<AiMonthlyRecapAnalysis>

    suspend fun scanReceiptImage(
        bitmap: Bitmap,
        categories: List<Category>,
        currency: CurrencyOption,
        language: AiLanguage
    ): AiCallResult<ReceiptScanResult>

    fun observeNetworkAvailable(): Flow<Boolean> = flow { emit(isNetworkAvailable()) }
}

class AiRateLimiter(
    private val minCooldownMillis: Long = 1_200L,
    private val maxRequestsPerMinute: Int = 20
) {
    private val timestamps = ConcurrentLinkedDeque<Long>()

    @Synchronized
    fun checkAndRecord(nowMillis: Long = System.currentTimeMillis()): String? {
        while (timestamps.peekFirst()?.let { nowMillis - it > 60_000L } == true) {
            timestamps.pollFirst()
        }
        val last = timestamps.peekLast()
        if (last != null && nowMillis - last < minCooldownMillis) {
            return "Please wait a moment before sending another AI request."
        }
        if (timestamps.size >= maxRequestsPerMinute) {
            return "Rate limit reached ($maxRequestsPerMinute requests/minute). Please wait briefly before trying again."
        }
        timestamps.addLast(nowMillis)
        return null
    }
}

class FirebaseSpendlyAiService(
    private val context: Context,
    override val modelName: String = DEFAULT_MODEL
) : SpendlyAiEngine {

    private val rateLimiter = AiRateLimiter()

    private val chatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    """
                    You are Spendly AI, the intelligent personal & family budgeting assistant inside SPENDLY.
                    Strict rules:
                    1. GROUNDING: Use ONLY the verified numbers provided in the user's on-device financial snapshot. Never invent, extrapolate, or guess transaction figures. If data is missing or zero, say so honestly.
                    2. RESPONSIBILITY: Provide educational budgeting & savings insights only. Never guarantee future savings or investment returns, never recommend risky investments (crypto, margin, stocks), and never claim to make financial decisions or connect to banks/UPI apps.
                    3. CLARITY: Distinguish "Calculated Facts" from "AI Suggestions" when giving advice.
                    4. BILINGUAL SUPPORT: Fluently understand and respond in English or Bengali (বাংলা). Always match the language requested or used by the user.
                    5. FOLLOW-UPS: End every chat response with a final line formatted exactly as:
                       FOLLOWUPS: ["short question 1", "short question 2"]
                       Keep follow-up questions in the same language as your reply.
                    """.trimIndent()
                )
            }
        )
    }

    private val insightsSchema = Schema.obj(
        properties = mapOf(
            "healthScoreLabel" to Schema.string("Short status label such as Healthy, Needs Attention, Balanced, or Over Budget"),
            "summary" to Schema.string("2-3 sentence financial summary grounded strictly in verified figures"),
            "highSpendingHighlights" to Schema.array(Schema.string(), "Up to 3 observations about top spending categories"),
            "unusualPatterns" to Schema.array(Schema.string(), "Up to 3 unusual patterns or month-over-month jumps"),
            "recurringExpenses" to Schema.array(Schema.string(), "Up to 3 recurring expense observations"),
            "unnecessarySpendingFlags" to Schema.array(Schema.string(), "Up to 3 areas to review for potential savings"),
            "savingSuggestions" to Schema.array(Schema.string(), "Up to 3 realistic, actionable saving suggestions"),
            "disclaimer" to Schema.string("Short note distinguishing calculated facts from educational suggestions")
        )
    )

    private val insightsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = insightsSchema
            }
        )
    }

    private val budgetPlanSchema = Schema.obj(
        properties = mapOf(
            "overallSuggestedMinor" to Schema.integer("Recommended total monthly expense budget in minor currency units (paise/cents, i.e. 100x whole units)"),
            "overallRationale" to Schema.string("Why this overall monthly limit fits their real income and spending history"),
            "suggestedMonthlySavingsGoalMinor" to Schema.integer("Suggested realistic monthly savings target in minor units"),
            "readinessNote" to Schema.string("Assessment of whether the user's current budgets are sufficient"),
            "categoryProposals" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "categoryName" to Schema.string("Exact category name from the provided list"),
                        "suggestedLimitMinor" to Schema.integer("Suggested monthly limit in minor units (100x whole currency)"),
                        "rationale" to Schema.string("Short reason grounded in past spend")
                    )
                ),
                description = "Recommended monthly category budgets for top expense categories"
            )
        )
    )

    private val budgetModel by lazy {
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = budgetPlanSchema
            }
        )
    }

    private val savingsCoachSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string("Encouraging factual summary of current savings and goal progress"),
            "weeklySavingsReport" to Schema.string("Weekly savings pacing assessment based on recent 7-day vs monthly numbers"),
            "goalProjections" to Schema.array(Schema.string(), "Estimated timeline and remaining amount for each goal"),
            "realisticAdjustments" to Schema.array(Schema.string(), "Practical spending reductions based on actual categories"),
            "disclaimer" to Schema.string("Short educational note avoiding guarantees")
        )
    )

    private val coachModel by lazy {
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = savingsCoachSchema
            }
        )
    }

    private val txDraftSchema = Schema.obj(
        properties = mapOf(
            "type" to Schema.enumeration(listOf("EXPENSE", "INCOME"), "Whether this is an EXPENSE or INCOME"),
            "amountWhole" to Schema.double("Numeric transaction amount in main currency units (e.g. 450.0 for ₹450)"),
            "categoryName" to Schema.string("Best matching category name from the provided category list"),
            "paymentMethod" to Schema.enumeration(
                PaymentMethod.entries.map { it.name },
                "Best matching PaymentMethod enum name"
            ),
            "cleanNote" to Schema.string("Clean concise description/merchant note for the transaction"),
            "daysAgo" to Schema.integer("0 for today, 1 for yesterday, etc."),
            "recurringHint" to Schema.string("Optional hint if this sounds like a recurring bill/subscription, else empty", nullable = true),
            "confidenceNote" to Schema.string("Brief confirmation prompt for the user")
        )
    )

    private val txParserModel by lazy {
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = txDraftSchema
            }
        )
    }

    private val reportNarrativeSchema = Schema.obj(
        properties = mapOf(
            "executiveSummary" to Schema.string("2-3 sentence report overview referencing exact figures"),
            "keyComparisons" to Schema.array(Schema.string(), "2-3 period and category comparison points"),
            "actionableTakeaways" to Schema.array(Schema.string(), "2-3 clear recommendations based on the report")
        )
    )

    private val reportModel by lazy {
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = reportNarrativeSchema
            }
        )
    }

    private val monthlyRecapSchema = Schema.obj(
        properties = mapOf(
            "monthlyOverview" to Schema.string("Concise 2-3 sentence summary grounded strictly in verified month totals and score"),
            "spendingBehaviorAnalysis" to Schema.string("Analysis of spending cadence, category balance, and day-to-day behavior"),
            "positiveHabits" to Schema.array(Schema.string(), "Up to 3 positive financial habits observed from the actual data"),
            "areasForImprovement" to Schema.array(Schema.string(), "Up to 3 constructive, non-judgmental areas to improve"),
            "unusualObservations" to Schema.array(Schema.string(), "Up to 3 unusual spikes or category outliers compared with prior month"),
            "savingSuggestions" to Schema.array(Schema.string(), "Up to 3 realistic personalized saving actions"),
            "nextMonthSuggestedBudgetMinor" to Schema.integer("Recommended overall monthly expense budget for next month in minor units (100x whole currency)"),
            "nextMonthBudgetRationale" to Schema.string("Clear explanation for why this next-month budget fits their actual cashflow"),
            "disclaimer" to Schema.string("Short statement separating calculated ledger facts from AI suggestions")
        )
    )

    private val monthlyRecapModel by lazy {
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = monthlyRecapSchema
            }
        )
    }

    private val receiptScanSchema = Schema.obj(
        properties = mapOf(
            "merchant" to Schema.string("Store, restaurant, or vendor name printed on the receipt"),
            "totalAmountWhole" to Schema.double("Final grand total paid on the receipt in whole currency units (e.g. 540.50)"),
            "isoDate" to Schema.string("Receipt date in YYYY-MM-DD format if visible, else empty string", nullable = true),
            "categoryName" to Schema.string("Best matching expense category name from the provided list"),
            "paymentMethod" to Schema.enumeration(
                PaymentMethod.entries.map { it.name },
                "Best matching payment method shown on receipt, else OTHER"
            ),
            "itemsSummary" to Schema.string("Short comma-separated summary of main line items (max 80 chars)"),
            "confidenceNote" to Schema.string("Brief note on scan clarity or anything user should verify")
        )
    )

    private val receiptScanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = receiptScanSchema
            }
        )
    }

    override fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    override fun observeNetworkAvailable(): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(false)
            close()
            return@callbackFlow
        }
        trySend(isNetworkAvailable())
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(isNetworkAvailable())
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                trySend(networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { cm.registerNetworkCallback(request, callback) }
        awaitClose {
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }.distinctUntilChanged()

    override fun streamChatReply(
        userMessage: String,
        history: List<AiChatMessage>,
        snapshot: FinancialSnapshotSummary,
        language: AiLanguage
    ): Flow<AiStreamChunk> = flow {
        if (!isNetworkAvailable()) {
            emit(AiStreamChunk.Error("You're offline. Normal expense tracking still works; reconnect to ask Spendly AI.", isOffline = true))
            return@flow
        }
        rateLimiter.checkAndRecord()?.let { limitMsg ->
            emit(AiStreamChunk.Error(limitMsg))
            return@flow
        }

        val sanitizedMsg = FinancialContextBuilder.sanitizeText(userMessage)
        val sdkHistory = history
            .filter { !it.isError && !it.isStreaming && it.text.isNotBlank() }
            .takeLast(10)
            .map { msg ->
                content(role = if (msg.role == AiChatRole.USER) "user" else "model") {
                    text(msg.text)
                }
            }

        val contextualPrompt = """
            LANGUAGE PREFERENCE: ${language.instructionHint}
            
            ${snapshot.promptText}
            
            USER QUESTION:
            $sanitizedMsg
        """.trimIndent()

        val accumulated = StringBuilder()
        try {
            withTimeout(60_000L) {
                val chat = chatModel.startChat(history = sdkHistory)
                chat.sendMessageStream(contextualPrompt).collect { chunk ->
                    val delta = chunk.text.orEmpty()
                    if (delta.isNotEmpty()) {
                        accumulated.append(delta)
                        emit(AiStreamChunk.Delta(stripTrailingFollowUpsMarker(accumulated.toString())))
                    }
                }
            }
            val fullText = accumulated.toString().trim()
            if (fullText.isBlank()) {
                emit(AiStreamChunk.Error("Spendly AI returned an empty response. Please try again."))
            } else {
                val (clean, followUps) = parseFollowUps(fullText)
                emit(AiStreamChunk.Completed(clean, followUps))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Chat timed out", e)
            emit(AiStreamChunk.Error("Spendly AI timed out after 60 seconds. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat generation failed", e)
            emit(AiStreamChunk.Error(friendlyErrorMessage(e)))
        }
    }

    override suspend fun generateSmartInsights(
        snapshot: FinancialSnapshotSummary,
        language: AiLanguage
    ): AiCallResult<AiSmartInsightsResult> {
        guardCall()?.let { return it }
        val prompt = """
            Analyze this verified personal/family financial snapshot and return structured insights.
            Language rule: ${language.instructionHint}
            Rules: Never invent figures not in the snapshot. Clearly note if a category or month has limited data. Never recommend risky investments.
            
            ${snapshot.promptText}
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) { insightsModel.generateContent(prompt) }
            val json = JSONObject(response.text ?: error("Empty AI response"))
            AiCallResult.Success(
                AiSmartInsightsResult(
                    healthScoreLabel = json.optString("healthScoreLabel", snapshot.healthScoreLabel),
                    summary = json.optString("summary", ""),
                    highSpendingHighlights = json.optStringList("highSpendingHighlights"),
                    unusualPatterns = json.optStringList("unusualPatterns"),
                    recurringExpenses = json.optStringList("recurringExpenses"),
                    unnecessarySpendingFlags = json.optStringList("unnecessarySpendingFlags"),
                    savingSuggestions = json.optStringList("savingSuggestions"),
                    disclaimer = json.optString(
                        "disclaimer",
                        "Educational guidance based strictly on your recorded transactions."
                    )
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Smart insights timed out", e)
            AiCallResult.Error("Insights analysis timed out. Please retry.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Smart insights failed", e)
            AiCallResult.Error(friendlyErrorMessage(e))
        }
    }

    override suspend fun generateBudgetPlan(
        snapshot: FinancialSnapshotSummary,
        categories: List<Category>,
        currency: CurrencyOption,
        language: AiLanguage
    ): AiCallResult<AiBudgetPlanResult> {
        guardCall()?.let { return it }
        val expenseCategories = categories.filter { it.type == TransactionType.EXPENSE }
        val categoryNames = expenseCategories.joinToString(", ") { it.name }

        val prompt = """
            Suggest a realistic monthly budget plan and category limits in minor units (100 minor units = 1 ${currency.code}).
            Language rule for rationale/notes: ${language.instructionHint}
            Available expense category names (MUST use exact names from this list): $categoryNames
            Rules:
            - Suggest an overallSuggestedMinor and up to 6 categoryProposals.
            - Base limits on real income, past spending, and reasonable buffer.
            - Do not claim the budget has already been applied; the user will review and accept/edit/reject each suggestion.
            
            ${snapshot.promptText}
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) { budgetModel.generateContent(prompt) }
            val json = JSONObject(response.text ?: error("Empty AI response"))
            val proposalsArr = json.optJSONArray("categoryProposals")
            val proposals = buildList {
                if (proposalsArr != null) {
                    for (i in 0 until proposalsArr.length()) {
                        val obj = proposalsArr.getJSONObject(i)
                        val name = obj.optString("categoryName", "")
                        val matchedCat = expenseCategories.firstOrNull {
                            it.name.equals(name, ignoreCase = true)
                        }
                        val limit = obj.optLong("suggestedLimitMinor", 0L).coerceAtLeast(0L)
                        if (matchedCat != null && limit > 0L) {
                            add(
                                AiCategoryBudgetProposal(
                                    categoryId = matchedCat.id,
                                    categoryName = matchedCat.name,
                                    currentSpentMinor = snapshot.categoryCurrentSpendMap[matchedCat.id] ?: 0L,
                                    suggestedLimitMinor = limit,
                                    rationale = obj.optString("rationale", "")
                                )
                            )
                        }
                    }
                }
            }
            AiCallResult.Success(
                AiBudgetPlanResult(
                    overallSuggestedMinor = json.optLong("overallSuggestedMinor", 0L).coerceAtLeast(0L),
                    overallRationale = json.optString("overallRationale", ""),
                    suggestedMonthlySavingsGoalMinor = json.optLong("suggestedMonthlySavingsGoalMinor", 0L).coerceAtLeast(0L),
                    readinessNote = json.optString("readinessNote", ""),
                    categoryProposals = proposals
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Budget plan timed out", e)
            AiCallResult.Error("Budget planner timed out. Please retry.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Budget plan failed", e)
            AiCallResult.Error(friendlyErrorMessage(e))
        }
    }

    override suspend fun generateSavingsCoaching(
        snapshot: FinancialSnapshotSummary,
        goals: List<SavingsGoal>,
        currency: CurrencyOption,
        language: AiLanguage
    ): AiCallResult<AiSavingsCoachingResult> {
        guardCall()?.let { return it }
        val prompt = """
            Act as Spendly Savings Coach.
            Language rule: ${language.instructionHint}
            Analyze the user's real savings progress, weekly pace, and active savings goals (${goals.size} goals).
            For each goal, calculate remaining amount and estimate months needed using their monthlyTargetMinor or actual monthly net savings (state clearly if income/savings is too low or zero to project).
            Never guarantee outcomes or suggest risky investments.
            
            ${snapshot.promptText}
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) { coachModel.generateContent(prompt) }
            val json = JSONObject(response.text ?: error("Empty AI response"))
            AiCallResult.Success(
                AiSavingsCoachingResult(
                    summary = json.optString("summary", ""),
                    weeklySavingsReport = json.optString("weeklySavingsReport", ""),
                    goalProjections = json.optStringList("goalProjections"),
                    realisticAdjustments = json.optStringList("realisticAdjustments"),
                    disclaimer = json.optString(
                        "disclaimer",
                        "Estimates are educational projections based on your recorded savings pace."
                    )
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Savings coaching timed out", e)
            AiCallResult.Error("Savings Coach timed out. Please retry.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Savings coaching failed", e)
            AiCallResult.Error(friendlyErrorMessage(e))
        }
    }

    override suspend fun parseNaturalTransaction(
        rawInput: String,
        categories: List<Category>,
        existingTransactions: List<TransactionWithDetails>,
        currency: CurrencyOption,
        language: AiLanguage
    ): AiCallResult<AiTransactionDraft> {
        guardCall()?.let { return it }
        val sanitized = FinancialContextBuilder.sanitizeText(rawInput)
        val catDescriptions = categories.joinToString("; ") { "${it.name} (${it.type.name})" }
        val prompt = """
            Parse this natural-language English or Bengali financial entry into a structured transaction draft.
            Language rule for cleanNote & confidenceNote: ${language.instructionHint}
            Active currency: ${currency.code} (${currency.symbol}).
            Available categories: $catDescriptions
            Payment methods: ${PaymentMethod.entries.joinToString(", ") { it.name }}
            User input: "$sanitized"
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) { txParserModel.generateContent(prompt) }
            val json = JSONObject(response.text ?: error("Empty AI response"))
            val typeStr = json.optString("type", "EXPENSE")
            val txType = runCatching { TransactionType.valueOf(typeStr) }.getOrDefault(TransactionType.EXPENSE)
            val amountWhole = json.optDouble("amountWhole", 0.0).coerceAtLeast(0.0)
            val amountMinor = (amountWhole * 100.0).roundToLong()

            val catName = json.optString("categoryName", "")
            val matchingCats = categories.filter { it.type == txType }
            val matchedCat = matchingCats.firstOrNull { it.name.equals(catName, ignoreCase = true) }
                ?: matchingCats.firstOrNull { catName.contains(it.name, ignoreCase = true) }
                ?: matchingCats.firstOrNull { it.name.startsWith("Other", ignoreCase = true) }
                ?: matchingCats.first()

            val methodStr = json.optString("paymentMethod", "OTHER")
            val method = runCatching { PaymentMethod.valueOf(methodStr) }.getOrElse {
                FinancialContextBuilder.detectPaymentMethodFromText(sanitized)
            }
            val daysAgo = json.optInt("daysAgo", 0).coerceIn(0, 365)
            val epochDay = LocalDate.now().minusDays(daysAgo.toLong()).toEpochDay()
            val cleanNote = json.optString("cleanNote", sanitized).ifBlank { sanitized }
            val dupWarning = FinancialContextBuilder.checkDuplicateCandidate(
                amountMinor = amountMinor,
                type = txType,
                categoryId = matchedCat.id,
                epochDay = epochDay,
                existingTransactions = existingTransactions
            )

            AiCallResult.Success(
                AiTransactionDraft(
                    rawInput = sanitized,
                    type = txType,
                    amountMinor = amountMinor,
                    suggestedCategoryId = matchedCat.id,
                    suggestedCategoryName = matchedCat.name,
                    suggestedPaymentMethod = method,
                    suggestedNote = cleanNote,
                    suggestedEpochDay = epochDay,
                    possibleDuplicateWarning = dupWarning,
                    recurringHint = json.optString("recurringHint", "").takeIf { it.isNotBlank() && it != "null" },
                    confidenceNote = json.optString("confidenceNote", "Review details before saving.")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Transaction parser timed out", e)
            AiCallResult.Error("Smart entry timed out. Please enter fields manually or retry.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Transaction parser failed", e)
            AiCallResult.Error(friendlyErrorMessage(e))
        }
    }

    override suspend fun generateReportNarrative(
        periodLabel: String,
        reportContextText: String,
        language: AiLanguage
    ): AiCallResult<AiReportNarrative> {
        guardCall()?.let { return it }
        val prompt = """
            Generate a concise financial report narrative for the verified report figures below.
            Language rule: ${language.instructionHint}
            Rules: Use only exact numbers from the report. Distinguish calculated facts from suggestions.
            
            $reportContextText
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) { reportModel.generateContent(prompt) }
            val json = JSONObject(response.text ?: error("Empty AI response"))
            AiCallResult.Success(
                AiReportNarrative(
                    periodLabel = periodLabel,
                    executiveSummary = json.optString("executiveSummary", ""),
                    keyComparisons = json.optStringList("keyComparisons"),
                    actionableTakeaways = json.optStringList("actionableTakeaways")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Report narrative timed out", e)
            AiCallResult.Error("AI report generation timed out. Please retry.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Report narrative failed", e)
            AiCallResult.Error(friendlyErrorMessage(e))
        }
    }

    override suspend fun generateMonthlyRecapAnalysis(
        recap: MonthlyRecapReport,
        currency: CurrencyOption,
        language: AiLanguage,
        isManualGeneration: Boolean
    ): AiCallResult<AiMonthlyRecapAnalysis> {
        guardCall()?.let { return it }
        val prompt = """
            Analyze this verified monthly financial summary for Spendly Monthly Recap (${recap.monthLabel}).
            Currency: ${currency.code} (${currency.symbol}). Use 100 minor units = 1 ${currency.code} for nextMonthSuggestedBudgetMinor.
            Language rule: ${language.instructionHint}
            Strict Rules:
            1. Use ONLY verified numbers from the recap data below. Never invent missing figures or fabricate expenses.
            2. Clearly distinguish calculated metrics from educational AI suggestions.
            3. Never judge the user by raw income size alone; evaluate ratios, adherence, consistency, and progress.
            4. Never recommend risky investments (crypto, margin, speculative stocks).
            ${if (!recap.isCompletedMonth) "5. Note clearly that ${recap.monthLabel} is still in progress (manual preview)." else ""}
            
            ${recap.promptContextText}
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) { monthlyRecapModel.generateContent(prompt) }
            val json = JSONObject(response.text ?: error("Empty AI response"))
            AiCallResult.Success(
                AiMonthlyRecapAnalysis(
                    monthKey = recap.monthKey,
                    monthlyOverview = json.optString("monthlyOverview", ""),
                    spendingBehaviorAnalysis = json.optString("spendingBehaviorAnalysis", ""),
                    positiveHabits = json.optStringList("positiveHabits"),
                    areasForImprovement = json.optStringList("areasForImprovement"),
                    unusualObservations = json.optStringList("unusualObservations"),
                    savingSuggestions = json.optStringList("savingSuggestions"),
                    nextMonthSuggestedBudgetMinor = json.optLong("nextMonthSuggestedBudgetMinor", 0L).coerceAtLeast(0L),
                    nextMonthBudgetRationale = json.optString("nextMonthBudgetRationale", ""),
                    generatedAtMillis = System.currentTimeMillis(),
                    isManualGeneration = isManualGeneration,
                    disclaimer = json.optString(
                        "disclaimer",
                        "Calculated numbers reflect recorded transactions only. AI recommendations are advisory."
                    )
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Monthly recap AI timed out", e)
            AiCallResult.Error("Monthly recap AI analysis timed out. Please retry.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Monthly recap AI failed", e)
            AiCallResult.Error(friendlyErrorMessage(e))
        }
    }

    override suspend fun scanReceiptImage(
        bitmap: Bitmap,
        categories: List<Category>,
        currency: CurrencyOption,
        language: AiLanguage
    ): AiCallResult<ReceiptScanResult> {
        guardCall()?.let { return it }
        val expenseCategories = categories.filter { it.type == TransactionType.EXPENSE }
        val catNames = expenseCategories.joinToString(", ") { it.name }
        val scaledBitmap = scaleBitmapForVision(bitmap)

        val promptContent = content {
            image(scaledBitmap)
            text(
                """
                Extract receipt expense details from this image for SPENDLY.
                Active currency: ${currency.code} (${currency.symbol}).
                Available expense categories (use an exact name from this list): $catNames
                Language rule for itemsSummary and confidenceNote: ${language.instructionHint}
                Rules:
                - Read ONLY the actual merchant, grand total, date, and items visible on the receipt.
                - If any field is blurry or unreadable, return 0 for amount or explain in confidenceNote. Never fabricate totals.
                """.trimIndent()
            )
        }

        return try {
            val response = withTimeout(60_000L) { receiptScanModel.generateContent(promptContent) }
            val json = JSONObject(response.text ?: error("Empty receipt scan response"))
            val merchant = json.optString("merchant", "").trim().ifBlank { "Scanned Receipt" }
            val totalWhole = json.optDouble("totalAmountWhole", 0.0).coerceAtLeast(0.0)
            val totalMinor = (totalWhole * 100.0).roundToLong()

            val isoDate = json.optString("isoDate", "").trim()
            val epochDay = runCatching {
                if (isoDate.matches(Regex("""\d{4}-\d{2}-\d{2}"""))) {
                    LocalDate.parse(isoDate).toEpochDay()
                } else {
                    DateUtils.todayEpochDay()
                }
            }.getOrDefault(DateUtils.todayEpochDay())

            val catName = json.optString("categoryName", "")
            val matchedCat = expenseCategories.firstOrNull { it.name.equals(catName, ignoreCase = true) }
                ?: expenseCategories.firstOrNull { catName.contains(it.name, ignoreCase = true) }
                ?: expenseCategories.firstOrNull { it.name.startsWith("Other", ignoreCase = true) }
                ?: expenseCategories.first()

            val method = runCatching {
                PaymentMethod.valueOf(json.optString("paymentMethod", "OTHER"))
            }.getOrDefault(PaymentMethod.OTHER)

            AiCallResult.Success(
                ReceiptScanResult(
                    merchant = merchant.take(48),
                    totalAmountMinor = totalMinor,
                    dateEpochDay = epochDay,
                    suggestedCategoryId = matchedCat.id,
                    suggestedCategoryName = matchedCat.name,
                    suggestedPaymentMethod = method,
                    itemsSummary = json.optString("itemsSummary", "").take(90),
                    confidenceNote = json.optString("confidenceNote", "Verify scanned total and category before saving.")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Receipt scan timed out", e)
            AiCallResult.Error("Receipt scan timed out. Please retry with a clearer photo.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Receipt scan failed", e)
            AiCallResult.Error(friendlyErrorMessage(e))
        } finally {
            if (scaledBitmap !== bitmap && !scaledBitmap.isRecycled) {
                scaledBitmap.recycle()
            }
        }
    }

    private fun scaleBitmapForVision(src: Bitmap, maxDim: Int = 1280): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxDim) return src
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun guardCall(): AiCallResult.Error? {
        if (!isNetworkAvailable()) {
            return AiCallResult.Error(
                "You're offline. Offline tracking & local reports continue working normally; reconnect for Spendly AI.",
                isOffline = true
            )
        }
        rateLimiter.checkAndRecord()?.let { msg ->
            return AiCallResult.Error(msg)
        }
        return null
    }

    private fun friendlyErrorMessage(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        return when {
            raw.contains("403") || raw.contains("App Check", ignoreCase = true) ->
                "AI verification failed (App Check). Please check your network and try again."
            raw.contains("429") || raw.contains("quota", ignoreCase = true) ->
                "AI service is temporarily busy. Please wait a minute and retry."
            raw.contains("Unable to resolve host", ignoreCase = true) || raw.contains("network", ignoreCase = true) ->
                "Network unavailable. Spendly AI requires an active internet connection."
            else -> raw.ifBlank { "Unable to reach Spendly AI right now. Please try again." }
        }
    }

    private fun stripTrailingFollowUpsMarker(text: String): String {
        val idx = text.lastIndexOf("FOLLOWUPS:")
        return if (idx >= 0) text.substring(0, idx).trim() else text
    }

    private fun parseFollowUps(rawText: String): Pair<String, List<String>> {
        val idx = rawText.lastIndexOf("FOLLOWUPS:")
        if (idx < 0) return rawText to emptyList()
        val body = rawText.substring(0, idx).trim()
        val tail = rawText.substring(idx + "FOLLOWUPS:".length).trim()
        val suggestions = runCatching {
            val arr = org.json.JSONArray(tail)
            (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }.take(3)
        }.getOrDefault(emptyList())
        return body to suggestions
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            arr.optString(i).takeIf { it.isNotBlank() }
        }
    }

    companion object {
        private const val TAG = "SpendlyAiService"
        const val DEFAULT_MODEL = "gemini-3.8-flash"
    }
}
