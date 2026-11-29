package com.example.ui.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.SpendlyApplication
import com.example.data.ai.AiCallResult
import com.example.data.ai.AiStreamChunk
import com.example.data.ai.FinancialContextBuilder
import com.example.data.ai.SpendlyAiEngine
import com.example.data.repository.SpendlyRepository
import com.example.domain.model.AiChatMessage
import com.example.domain.model.AiChatRole
import com.example.domain.model.AiHubTab
import com.example.domain.model.AiMonthlyRecapAnalysis
import com.example.domain.model.AiReportNarrative
import com.example.domain.model.Category
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import kotlinx.coroutines.Job
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class SpendlyAiViewModel(
    private val repository: SpendlyRepository,
    private val aiEngine: SpendlyAiEngine
) : ViewModel() {

    private val _aiState = MutableStateFlow(SpendlyAiUiState())
    val aiState: StateFlow<SpendlyAiUiState> = _aiState.asStateFlow()

    val isOnlineFlow: StateFlow<Boolean> = aiEngine.observeNetworkAvailable()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = aiEngine.isNetworkAvailable()
        )

    private var chatJob: Job? = null

    fun selectTab(tab: AiHubTab) {
        _aiState.update { it.copy(activeTab = tab) }
    }

    fun isOnline(): Boolean = isOnlineFlow.value

    fun sendChatMessage(rawPrompt: String, appState: SpendlyUiState) {
        val text = rawPrompt.trim()
        if (text.isBlank()) return
        if (!canUseAi(appState)) return
        val snapshot = appState.financialSnapshot ?: return

        chatJob?.cancel()
        val userMsg = AiChatMessage(
            id = UUID.randomUUID().toString(),
            role = AiChatRole.USER,
            text = text
        )
        val assistantId = UUID.randomUUID().toString()
        val placeholderMsg = AiChatMessage(
            id = assistantId,
            role = AiChatRole.ASSISTANT,
            text = "",
            isStreaming = true
        )

        val priorHistory = _aiState.value.chatMessages
        _aiState.update {
            it.copy(
                chatMessages = priorHistory + userMsg + placeholderMsg,
                isChatStreaming = true,
                lastChatError = null
            )
        }

        chatJob = viewModelScope.launch {
            aiEngine.streamChatReply(
                userMessage = text,
                history = priorHistory,
                snapshot = snapshot,
                language = appState.settings.aiLanguage
            ).collect { chunk ->
                when (chunk) {
                    is AiStreamChunk.Delta -> {
                        _aiState.update { state ->
                            state.copy(
                                chatMessages = state.chatMessages.map { m ->
                                    if (m.id == assistantId) m.copy(text = chunk.accumulatedText, isStreaming = true)
                                    else m
                                }
                            )
                        }
                    }

                    is AiStreamChunk.Completed -> {
                        _aiState.update { state ->
                            state.copy(
                                isChatStreaming = false,
                                chatMessages = state.chatMessages.map { m ->
                                    if (m.id == assistantId) {
                                        m.copy(
                                            text = chunk.cleanText,
                                            isStreaming = false,
                                            followUpSuggestions = chunk.followUps
                                        )
                                    } else m
                                }
                            )
                        }
                    }

                    is AiStreamChunk.Error -> {
                        _aiState.update { state ->
                            state.copy(
                                isChatStreaming = false,
                                lastChatError = chunk.message,
                                chatMessages = state.chatMessages.map { m ->
                                    if (m.id == assistantId) {
                                        m.copy(
                                            text = chunk.message,
                                            isStreaming = false,
                                            isError = true
                                        )
                                    } else m
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    fun retryLastQuestion(appState: SpendlyUiState) {
        val lastUser = _aiState.value.chatMessages.lastOrNull { it.role == AiChatRole.USER } ?: return
        // Remove trailing error bubble before retrying
        _aiState.update { state ->
            val trimmed = if (state.chatMessages.lastOrNull()?.isError == true) {
                state.chatMessages.dropLast(2)
            } else state.chatMessages
            state.copy(chatMessages = trimmed, lastChatError = null)
        }
        sendChatMessage(lastUser.text, appState)
    }

    fun clearChatHistory() {
        chatJob?.cancel()
        _aiState.update {
            it.copy(
                chatMessages = emptyList(),
                isChatStreaming = false,
                lastChatError = null
            )
        }
    }

    fun clearAllAiState() {
        chatJob?.cancel()
        _aiState.value = SpendlyAiUiState(activeTab = _aiState.value.activeTab)
    }

    fun loadSmartInsights(appState: SpendlyUiState) {
        if (!canUseAi(appState)) return
        val snapshot = appState.financialSnapshot ?: return
        viewModelScope.launch {
            _aiState.update { it.copy(insightsState = AiLoadState.Loading) }
            when (val res = aiEngine.generateSmartInsights(snapshot, appState.settings.aiLanguage)) {
                is AiCallResult.Success -> _aiState.update { it.copy(insightsState = AiLoadState.Success(res.data)) }
                is AiCallResult.Error -> _aiState.update {
                    it.copy(insightsState = AiLoadState.Error(res.message, res.isOffline))
                }
            }
        }
    }

    fun generateBudgetPlan(appState: SpendlyUiState) {
        if (!canUseAi(appState)) return
        val snapshot = appState.financialSnapshot ?: return
        viewModelScope.launch {
            _aiState.update { it.copy(budgetPlanState = AiLoadState.Loading) }
            when (
                val res = aiEngine.generateBudgetPlan(
                    snapshot = snapshot,
                    categories = appState.categories,
                    currency = appState.settings.currency,
                    language = appState.settings.aiLanguage
                )
            ) {
                is AiCallResult.Success -> _aiState.update { it.copy(budgetPlanState = AiLoadState.Success(res.data)) }
                is AiCallResult.Error -> _aiState.update {
                    it.copy(budgetPlanState = AiLoadState.Error(res.message, res.isOffline))
                }
            }
        }
    }

    fun acceptOverallBudgetProposal(appState: SpendlyUiState, editedLimitMinor: Long? = null, onSaved: () -> Unit = {}) {
        val current = (_aiState.value.budgetPlanState as? AiLoadState.Success)?.data ?: return
        val limit = (editedLimitMinor ?: current.overallSuggestedMinor).coerceAtLeast(100L)
        val monthKey = DateUtils.monthKey(appState.selectedMonth)
        viewModelScope.launch {
            repository.upsertBudget(monthKey, null, limit)
            _aiState.update {
                it.copy(
                    budgetPlanState = AiLoadState.Success(
                        current.copy(overallSuggestedMinor = limit, overallAccepted = true)
                    )
                )
            }
            onSaved()
        }
    }

    fun rejectOverallBudgetProposal() {
        val current = (_aiState.value.budgetPlanState as? AiLoadState.Success)?.data ?: return
        _aiState.update {
            it.copy(budgetPlanState = AiLoadState.Success(current.copy(overallAccepted = false)))
        }
    }

    fun acceptCategoryBudgetProposal(
        appState: SpendlyUiState,
        categoryId: Long?,
        editedLimitMinor: Long? = null,
        onSaved: () -> Unit = {}
    ) {
        if (categoryId == null) return
        val current = (_aiState.value.budgetPlanState as? AiLoadState.Success)?.data ?: return
        val target = current.categoryProposals.firstOrNull { it.categoryId == categoryId } ?: return
        val limit = (editedLimitMinor ?: target.suggestedLimitMinor).coerceAtLeast(100L)
        val monthKey = DateUtils.monthKey(appState.selectedMonth)
        viewModelScope.launch {
            repository.upsertBudget(monthKey, categoryId, limit)
            _aiState.update { state ->
                val updatedList = current.categoryProposals.map { prop ->
                    if (prop.categoryId == categoryId) {
                        prop.copy(suggestedLimitMinor = limit, accepted = true)
                    } else prop
                }
                state.copy(budgetPlanState = AiLoadState.Success(current.copy(categoryProposals = updatedList)))
            }
            onSaved()
        }
    }

    fun rejectCategoryBudgetProposal(categoryId: Long?) {
        if (categoryId == null) return
        val current = (_aiState.value.budgetPlanState as? AiLoadState.Success)?.data ?: return
        _aiState.update { state ->
            val updatedList = current.categoryProposals.map { prop ->
                if (prop.categoryId == categoryId) prop.copy(accepted = false) else prop
            }
            state.copy(budgetPlanState = AiLoadState.Success(current.copy(categoryProposals = updatedList)))
        }
    }

    fun generateSavingsCoaching(appState: SpendlyUiState) {
        if (!canUseAi(appState)) return
        val snapshot = appState.financialSnapshot ?: return
        viewModelScope.launch {
            _aiState.update { it.copy(savingsCoachState = AiLoadState.Loading) }
            when (
                val res = aiEngine.generateSavingsCoaching(
                    snapshot = snapshot,
                    goals = appState.savingsGoals,
                    currency = appState.settings.currency,
                    language = appState.settings.aiLanguage
                )
            ) {
                is AiCallResult.Success -> _aiState.update { it.copy(savingsCoachState = AiLoadState.Success(res.data)) }
                is AiCallResult.Error -> _aiState.update {
                    it.copy(savingsCoachState = AiLoadState.Error(res.message, res.isOffline))
                }
            }
        }
    }

    fun parseNaturalTransaction(rawInput: String, appState: SpendlyUiState) {
        val text = rawInput.trim()
        if (text.isBlank()) return
        if (!canUseAi(appState)) return
        viewModelScope.launch {
            _aiState.update { it.copy(txDraftState = AiLoadState.Loading) }
            when (
                val res = aiEngine.parseNaturalTransaction(
                    rawInput = text,
                    categories = appState.categories,
                    existingTransactions = appState.allTransactions,
                    currency = appState.settings.currency,
                    language = appState.settings.aiLanguage
                )
            ) {
                is AiCallResult.Success -> _aiState.update { it.copy(txDraftState = AiLoadState.Success(res.data)) }
                is AiCallResult.Error -> _aiState.update {
                    it.copy(txDraftState = AiLoadState.Error(res.message, res.isOffline))
                }
            }
        }
    }

    fun clearTransactionDraft() {
        _aiState.update { it.copy(txDraftState = AiLoadState.Idle) }
    }

    fun scanReceiptBitmap(bitmap: Bitmap, appState: SpendlyUiState) {
        if (!canUseAi(appState)) {
            _aiState.update {
                it.copy(receiptScanState = AiLoadState.Error("Enable Spendly AI & consent in Settings or AI Hub to scan receipts."))
            }
            return
        }
        viewModelScope.launch {
            _aiState.update { it.copy(receiptScanState = AiLoadState.Loading) }
            when (
                val res = aiEngine.scanReceiptImage(
                    bitmap = bitmap,
                    categories = appState.categories,
                    currency = appState.settings.currency,
                    language = appState.settings.aiLanguage
                )
            ) {
                is AiCallResult.Success -> _aiState.update { it.copy(receiptScanState = AiLoadState.Success(res.data)) }
                is AiCallResult.Error -> _aiState.update {
                    it.copy(receiptScanState = AiLoadState.Error(res.message, res.isOffline))
                }
            }
        }
    }

    fun clearReceiptScan() {
        _aiState.update { it.copy(receiptScanState = AiLoadState.Idle) }
    }

    fun generateReportNarrative(appState: SpendlyUiState) {
        if (!canUseAi(appState)) return
        val report = appState.analyticsReport ?: return
        val contextText = FinancialContextBuilder.buildReportPromptContext(report, appState.settings.currency)
        viewModelScope.launch {
            _aiState.update { it.copy(reportNarrativeState = AiLoadState.Loading) }
            when (
                val res = aiEngine.generateReportNarrative(
                    periodLabel = report.periodLabel,
                    reportContextText = contextText,
                    language = appState.settings.aiLanguage
                )
            ) {
                is AiCallResult.Success -> _aiState.update {
                    it.copy(reportNarrativeState = AiLoadState.Success(res.data))
                }
                is AiCallResult.Error -> _aiState.update {
                    it.copy(reportNarrativeState = AiLoadState.Error(res.message, res.isOffline))
                }
            }
        }
    }

    fun currentReportNarrative(): AiReportNarrative? {
        return (_aiState.value.reportNarrativeState as? AiLoadState.Success)?.data
    }

    /**
     * Automatically generates & persists AI analysis for a completed month ONLY (never for incomplete months),
     * when not yet cached in Room, AI + Consent are enabled, and network is available.
     */
    fun maybeAutoGenerateCompletedMonthRecap(appState: SpendlyUiState) {
        val recap = appState.monthlyRecapReport ?: return
        if (!recap.isCompletedMonth) return
        if (!canUseAi(appState) || !aiEngine.isNetworkAvailable()) return
        if (recap.transactionCount == 0) return
        if (appState.savedMonthlyRecaps.containsKey(recap.monthKey)) return
        if (_aiState.value.monthlyRecapAiState is AiLoadState.Loading) return

        generateMonthlyRecap(appState = appState, isManual = false)
    }

    fun generateMonthlyRecap(appState: SpendlyUiState, isManual: Boolean = true) {
        val recap = appState.monthlyRecapReport ?: return
        if (!canUseAi(appState)) return
        viewModelScope.launch {
            _aiState.update { it.copy(monthlyRecapAiState = AiLoadState.Loading) }
            when (
                val res = aiEngine.generateMonthlyRecapAnalysis(
                    recap = recap,
                    currency = appState.settings.currency,
                    language = appState.settings.aiLanguage,
                    isManualGeneration = isManual
                )
            ) {
                is AiCallResult.Success -> {
                    repository.saveMonthlyRecapAnalysis(res.data)
                    _aiState.update { it.copy(monthlyRecapAiState = AiLoadState.Success(res.data)) }
                }
                is AiCallResult.Error -> {
                    _aiState.update {
                        it.copy(monthlyRecapAiState = AiLoadState.Error(res.message, res.isOffline))
                    }
                }
            }
        }
    }

    fun clearMonthlyRecapTransientState() {
        _aiState.update { it.copy(monthlyRecapAiState = AiLoadState.Idle) }
    }

    fun currentMonthlyRecapAnalysis(appState: SpendlyUiState): AiMonthlyRecapAnalysis? {
        val monthKey = appState.monthlyRecapReport?.monthKey ?: return null
        val inMemory = (_aiState.value.monthlyRecapAiState as? AiLoadState.Success)?.data
            ?.takeIf { it.monthKey == monthKey }
        return inMemory ?: appState.savedMonthlyRecaps[monthKey]
    }

    fun applySuggestedNextMonthBudget(
        recapMonth: YearMonth,
        suggestedLimitMinor: Long,
        onApplied: () -> Unit
    ) {
        if (suggestedLimitMinor <= 0L) return
        val nextMonthKey = DateUtils.monthKey(recapMonth.plusMonths(1))
        viewModelScope.launch {
            repository.upsertBudget(nextMonthKey, null, suggestedLimitMinor)
            onApplied()
        }
    }

    fun suggestCategoryLocally(
        note: String,
        type: TransactionType,
        categories: List<Category>
    ): Category? {
        val lower = note.lowercase()
        val typed = categories.filter { it.type == type }
        val keywordPairs = listOf(
            listOf("food", "grocer", "dinner", "lunch", "breakfast", "tea", "coffee", "zomato", "swiggy", "খাবার", "বাজার", "চা") to "Food",
            listOf("uber", "ola", "bus", "train", "metro", "fuel", "petrol", "auto", "cab", "ভাড়া", "গাড়ি", "অটো") to "Transport",
            listOf("shop", "amazon", "flipkart", "cloth", "shoe", "mall", "কেনাকাটা", "জামা") to "Shopping",
            listOf("doctor", "medicine", "pharmacy", "hospital", "clinic", "ওষুধ", "ডাক্তার") to "Health",
            listOf("book", "school", "college", "tuition", "course", "fee", "পড়া", "বই", "টিউশন") to "Education",
            listOf("electricity", "water", "wifi", "recharge", "bill", "rent", "gas", "বিল", "ভাড়া", "রিচার্জ") to "Bills",
            listOf("movie", "netflix", "spotify", "game", "cinema", "সিনেমা") to "Entertainment",
            listOf("flight", "hotel", "trip", "travel", "ভ্রমণ", "হোটেল") to "Travel",
            listOf("salary", "payroll", "wages", "বেতন") to "Salary",
            listOf("freelance", "client", "project", "ফ্রিল্যান্স") to "Freelance"
        )
        for ((words, catName) in keywordPairs) {
            if (words.any { lower.contains(it) }) {
                typed.firstOrNull { it.name.equals(catName, ignoreCase = true) }?.let { return it }
            }
        }
        return null
    }

    private fun canUseAi(appState: SpendlyUiState): Boolean {
        return appState.settings.aiEnabled && appState.settings.aiConsentGranted
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SpendlyApplication
                SpendlyAiViewModel(
                    repository = app.container.repository,
                    aiEngine = app.container.aiEngine
                )
            }
        }
    }
}
