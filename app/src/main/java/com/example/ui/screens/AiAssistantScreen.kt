package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AiChatMessage
import com.example.domain.model.AiChatRole
import com.example.domain.model.AiHubTab
import com.example.domain.model.AiLanguage
import com.example.domain.model.SavingsGoal
import com.example.ui.components.SpendlyCard
import com.example.ui.components.SpendlyGradientButton
import com.example.ui.components.SpendlyHeaderBrandPill
import com.example.ui.components.SpendlySymbolBadge
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.viewmodel.SpendlyAiUiState
import com.example.ui.viewmodel.SpendlyUiState

private val StarterAiQuestions = listOf(
    "How much did I spend this month?",
    "How much money did I save?",
    "Which category has the highest expenses?",
    "Compare this month with last month",
    "Am I staying within my budget?",
    "এই মাসে আমার কত খরচ হয়েছে?",
    "কোন খাতে সবচেয়ে বেশি খরচ হচ্ছে?"
)

@Composable
fun AiAssistantScreen(
    appState: SpendlyUiState,
    aiState: SpendlyAiUiState,
    isOnline: Boolean,
    onBack: () -> Unit,
    onSelectTab: (AiHubTab) -> Unit,
    onSetAiEnabled: (Boolean) -> Unit,
    onGrantConsent: (Boolean) -> Unit,
    onSetAiLanguage: (AiLanguage) -> Unit,
    onSendChat: (String) -> Unit,
    onRetryChat: () -> Unit,
    onClearChat: () -> Unit,
    onRefreshInsights: () -> Unit,
    onGenerateBudgetPlan: () -> Unit,
    onAcceptOverallBudget: (Long?) -> Unit,
    onRejectOverallBudget: () -> Unit,
    onAcceptCategoryBudget: (Long?, Long?) -> Unit,
    onRejectCategoryBudget: (Long?) -> Unit,
    onRefreshCoaching: () -> Unit,
    onSaveSavingsGoal: (SavingsGoal) -> Unit,
    onDeleteSavingsGoal: (Long) -> Unit,
    onMessage: (String) -> Unit,
    onOpenMonthlyRecap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val settings = appState.settings

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("ai_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    SpendlyHeaderBrandPill(
                        symbolSize = 22.dp,
                        wordmarkHeight = 12.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "AI",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = spendlyColors.mintGreen,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                // Recap shortcut + Language quick switcher + Clear Chat
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onOpenMonthlyRecap,
                        shape = RoundedCornerShape(14.dp),
                        color = spendlyColors.primaryGreen.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("ai_open_monthly_recap")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Monthly Recap",
                                tint = spendlyColors.mintGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Recap",
                                style = MaterialTheme.typography.labelMedium,
                                color = spendlyColors.mintGreen
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            val next = when (settings.aiLanguage) {
                                AiLanguage.AUTO -> AiLanguage.ENGLISH
                                AiLanguage.ENGLISH -> AiLanguage.BENGALI
                                AiLanguage.BENGALI -> AiLanguage.AUTO
                            }
                            onSetAiLanguage(next)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = spendlyColors.secondarySurface,
                        border = BorderStroke(1.dp, spendlyColors.cardBorder),
                        modifier = Modifier.testTag("ai_language_chip")
                    ) {
                        Text(
                            text = when (settings.aiLanguage) {
                                AiLanguage.AUTO -> "EN/বাংলা"
                                AiLanguage.ENGLISH -> "EN"
                                AiLanguage.BENGALI -> "বাংলা"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = spendlyColors.mintGreen,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    if (aiState.activeTab == AiHubTab.CHAT && aiState.chatMessages.isNotEmpty()) {
                        IconButton(
                            onClick = onClearChat,
                            modifier = Modifier.testTag("ai_clear_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear conversation",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Offline Banner
            AnimatedVisibility(visible = !isOnline) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = MaterialTheme.shapes.small,
                    color = spendlyColors.warning.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, spendlyColors.warning.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = "Offline",
                            tint = spendlyColors.warning,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "You're offline. Normal expense tracking works offline; Spendly AI needs internet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Consent & Enable Gate
            if (!settings.aiEnabled) {
                AiDisabledGateCard(
                    onEnable = { onSetAiEnabled(true) },
                    modifier = Modifier.padding(16.dp)
                )
                return@Column
            }

            if (!settings.aiConsentGranted) {
                AiConsentGateCard(
                    onAcceptConsent = { onGrantConsent(true) },
                    modifier = Modifier.padding(16.dp)
                )
                return@Column
            }

            // AI Hub Sub-tabs
            ScrollableTabRow(
                selectedTabIndex = aiState.activeTab.ordinal,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = spendlyColors.primaryGreen,
                edgePadding = 12.dp,
                divider = {}
            ) {
                AiHubTab.entries.forEach { tab ->
                    val selected = aiState.activeTab == tab
                    Tab(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        text = {
                            Text(
                                text = tab.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) spendlyColors.mintGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        modifier = Modifier.testTag("ai_tab_${tab.name.lowercase()}")
                    )
                }
            }

            when (aiState.activeTab) {
                AiHubTab.CHAT -> AiChatTabContent(
                    messages = aiState.chatMessages,
                    isStreaming = aiState.isChatStreaming,
                    isOnline = isOnline,
                    onSend = onSendChat,
                    onRetry = onRetryChat,
                    onCopyMessage = { text ->
                        onMessage("Copied Spendly AI response")
                    },
                    modifier = Modifier.weight(1f)
                )

                AiHubTab.INSIGHTS -> AiSmartInsightsTab(
                    appState = appState,
                    aiState = aiState,
                    isOnline = isOnline,
                    onAnalyze = onRefreshInsights,
                    modifier = Modifier.weight(1f)
                )

                AiHubTab.PLANNER -> AiBudgetPlannerTab(
                    appState = appState,
                    aiState = aiState,
                    isOnline = isOnline,
                    onGenerate = onGenerateBudgetPlan,
                    onAcceptOverall = onAcceptOverallBudget,
                    onRejectOverall = onRejectOverallBudget,
                    onAcceptCategory = onAcceptCategoryBudget,
                    onRejectCategory = onRejectCategoryBudget,
                    modifier = Modifier.weight(1f)
                )

                AiHubTab.COACH -> AiSavingsCoachTab(
                    appState = appState,
                    aiState = aiState,
                    isOnline = isOnline,
                    onRefreshCoaching = onRefreshCoaching,
                    onSaveGoal = onSaveSavingsGoal,
                    onDeleteGoal = onDeleteSavingsGoal,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiChatTabContent(
    messages: List<AiChatMessage>,
    isStreaming: Boolean,
    isOnline: Boolean,
    onSend: (String) -> Unit,
    onRetry: () -> Unit,
    onCopyMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    var inputText by remember { mutableStateOf("") }

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    SpendlyCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SpendlySymbolBadge(
                                containerSize = 42.dp,
                                symbolPadding = 7.dp,
                                cornerRadius = 12.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Ask Spendly AI anything",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Grounded in your real records • English & বাংলা",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StarterAiQuestions.forEach { q ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onSend(q) },
                                    label = { Text(q, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = spendlyColors.secondarySurface,
                                        labelColor = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                AiChatBubble(
                    message = msg,
                    onCopy = {
                        clipboard.setText(AnnotatedString(msg.text))
                        onCopyMessage(msg.text)
                    },
                    onRetry = onRetry,
                    onFollowUpClick = onSend
                )
            }
        }

        // Quick question strip when conversation is active
        if (messages.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(StarterAiQuestions.take(4)) { q ->
                    Surface(
                        onClick = { if (!isStreaming) onSend(q) },
                        shape = RoundedCornerShape(16.dp),
                        color = spendlyColors.secondarySurface,
                        border = BorderStroke(1.dp, spendlyColors.cardBorder)
                    ) {
                        Text(
                            text = q,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Input Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, spendlyColors.cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { if (it.length <= 400) inputText = it },
                    placeholder = {
                        Text(
                            text = if (isOnline) "Ask in English or বাংলা..." else "Offline — reconnect to chat",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    maxLines = 3,
                    singleLine = false,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank() && !isStreaming) {
                                val q = inputText
                                inputText = ""
                                onSend(q)
                            }
                        }
                    ),
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = spendlyColors.primaryGreen,
                        unfocusedBorderColor = spendlyColors.cardBorder,
                        focusedContainerColor = spendlyColors.secondarySurface,
                        unfocusedContainerColor = spendlyColors.secondarySurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_chat_input")
                )
                Spacer(Modifier.width(8.dp))
                val canSend = inputText.isNotBlank() && !isStreaming
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            brush = spendlyColors.emeraldGradient,
                            alpha = if (canSend) 1f else 0.35f
                        )
                        .clickable(enabled = canSend) {
                            val q = inputText
                            inputText = ""
                            onSend(q)
                        }
                        .testTag("ai_send_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isStreaming) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF031A12)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send to Spendly AI",
                            tint = Color(0xFF031A12)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiChatBubble(
    message: AiChatMessage,
    onCopy: () -> Unit,
    onRetry: () -> Unit,
    onFollowUpClick: (String) -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    val isUser = message.role == AiChatRole.USER

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = when {
                message.isError -> spendlyColors.expense.copy(alpha = 0.14f)
                isUser -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    message.isError -> spendlyColors.expense.copy(alpha = 0.45f)
                    isUser -> spendlyColors.primaryGreen.copy(alpha = 0.45f)
                    else -> spendlyColors.cardBorder
                }
            ),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (!isUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (message.isError) Icons.Rounded.ErrorOutline else Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = if (message.isError) spendlyColors.expense else spendlyColors.primaryGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Spendly AI",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (message.isError) spendlyColors.expense else spendlyColors.mintGreen
                            )
                        }
                        if (!message.isStreaming && !message.isError && message.text.isNotBlank()) {
                            IconButton(
                                onClick = onCopy,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy response",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }

                if (message.isStreaming && message.text.isBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SpendlySymbolBadge(
                            containerSize = 24.dp,
                            symbolPadding = 3.dp,
                            cornerRadius = 6.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = spendlyColors.primaryGreen
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Analyzing your financial summary...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (message.isError) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onRetry, contentPadding = PaddingValues(0.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Retry")
                    }
                }
            }
        }

        if (!isUser && message.followUpSuggestions.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                message.followUpSuggestions.forEach { sug ->
                    Surface(
                        onClick = { onFollowUpClick(sug) },
                        shape = RoundedCornerShape(14.dp),
                        color = spendlyColors.secondarySurface,
                        border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.3f))
                    ) {
                        Text(
                            text = sug,
                            style = MaterialTheme.typography.labelSmall,
                            color = spendlyColors.mintGreen,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiConsentGateCard(
    onAcceptConsent: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    SpendlyCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = spendlyColors.primaryGreen)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "Privacy & AI Consent",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "You control what Spendly AI accesses",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "• Only summarized financial totals, category breakdowns, budgets, and savings goals are sent securely to Gemini via Firebase AI Logic.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "• Your PIN, biometrics, encryption keys, passwords, and bank credentials are NEVER shared.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "• You can pause AI features or revoke consent anytime in Profile & Settings.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        SpendlyGradientButton(
            text = "Allow & Open Spendly AI",
            icon = Icons.Rounded.AutoAwesome,
            onClick = onAcceptConsent,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ai_grant_consent_button")
        )
    }
}

@Composable
private fun AiDisabledGateCard(
    onEnable: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    SpendlyCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = spendlyColors.primaryGreen)
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Spendly AI is Currently Paused",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "AI insights, chat, and smart planning are turned off in your privacy settings. Offline expense tracking remains fully active.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        OutlinedButton(
            onClick = onEnable,
            border = BorderStroke(1.dp, spendlyColors.primaryGreen),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Re-enable Spendly AI", color = spendlyColors.mintGreen)
        }
    }
}
