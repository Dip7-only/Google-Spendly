package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.ai.configureAppCheck
import com.example.data.legal.LegalDocumentType
import com.example.data.legal.SupportInquiryType
import com.example.data.update.UpdateCheckState
import com.example.domain.model.AiHubTab
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import com.example.ui.screens.AboutSpendlyScreen
import com.example.ui.screens.AddEditTransactionSheet
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AppUpdateScreen
import com.example.ui.screens.AutoTrackInboxScreen
import com.example.ui.screens.BackupPassphraseDialog
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.CsvImportPreviewDialog
import com.example.ui.screens.EmiLoansScreen
import com.example.ui.screens.ExportDataCenterScreen
import com.example.ui.screens.FinanceHubScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LegalDocumentScreen
import com.example.ui.screens.LocalBackupRestoreScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.ManageFinancialDataScreen
import com.example.ui.screens.MonthlyRecapScreen
import com.example.ui.screens.PermissionManagerScreen
import com.example.ui.screens.PrivacyLegalHubScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SecuritySettingsScreen
import com.example.ui.screens.SettingsCategory
import com.example.ui.screens.SettingsCategoryDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SubscriptionsBillsScreen
import com.example.ui.screens.SupportCenterScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.WalletsScreen
import com.example.ui.screens.WealthToolsScreen
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.LocalSpendlyStrings
import com.example.ui.theme.SpendlyTheme
import com.example.ui.theme.stringsForLanguage
import com.example.ui.viewmodel.AppUpdateViewModel
import com.example.ui.viewmodel.SpendlyAiViewModel
import com.example.ui.viewmodel.SpendlyMainViewModel
import com.example.ui.viewmodel.SpendlySecurityViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Serializable object HomeRoute
@Serializable object FinanceHubRoute
@Serializable object ReportsRoute
@Serializable object BudgetsRoute
@Serializable object SettingsRoute
@Serializable object TransactionsRoute
@Serializable object MonthlyRecapRoute
@Serializable object WalletsRoute
@Serializable object CalendarRoute
@Serializable object EmiLoansRoute
@Serializable object SubscriptionsBillsRoute
@Serializable object WealthToolsRoute
@Serializable object AutoTrackRoute
@Serializable object PermissionManagerRoute
@Serializable object BackupRestoreRoute
@Serializable object SecuritySettingsRoute
@Serializable object AppUpdateRoute
@Serializable object ExportDataRoute
@Serializable object ManageFinancialDataRoute
@Serializable object PrivacyLegalHubRoute
@Serializable object AboutSpendlyRoute
@Serializable data class LegalDocumentRoute(val docTypeName: String)
@Serializable data class SupportCenterRoute(
    val inquiryTypeName: String = SupportInquiryType.GENERAL_SUPPORT.name,
    val focusFaqFirst: Boolean = false
)
@Serializable data class SettingsCategoryRoute(val categoryName: String)
@Serializable data class AiAssistantRoute(val initialTabName: String = AiHubTab.CHAT.name)

private data class NavDestinationItem<T : Any>(
    val route: T,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        // Ensure standard Android screenshots work across all screens and dialogs
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            val viewModel: SpendlyMainViewModel = viewModel(factory = SpendlyMainViewModel.Factory)
            val aiViewModel: SpendlyAiViewModel = viewModel(factory = SpendlyAiViewModel.Factory)
            val securityViewModel: SpendlySecurityViewModel = viewModel(factory = SpendlySecurityViewModel.Factory)
            val appUpdateViewModel: AppUpdateViewModel = viewModel(factory = AppUpdateViewModel.Factory)
            SpendlyRootApp(
                viewModel = viewModel,
                aiViewModel = aiViewModel,
                securityViewModel = securityViewModel,
                appUpdateViewModel = appUpdateViewModel
            )
        }
    }
}

@Composable
fun SpendlyRootApp(
    viewModel: SpendlyMainViewModel,
    aiViewModel: SpendlyAiViewModel,
    securityViewModel: SpendlySecurityViewModel,
    appUpdateViewModel: AppUpdateViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val aiState by aiViewModel.aiState.collectAsStateWithLifecycle()
    val securityState by securityViewModel.uiState.collectAsStateWithLifecycle()
    val updateState by appUpdateViewModel.uiState.collectAsStateWithLifecycle()
    val isOnline by aiViewModel.isOnlineFlow.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showSplash by remember { mutableStateOf(true) }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Optional Auto-Lock on background/foreground (active only if user manually enabled PIN Lock & Auto-Lock)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> securityViewModel.onAppBackgrounded()
                Lifecycle.Event.ON_START -> securityViewModel.onAppForegrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(securityViewModel) {
        securityViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(appUpdateViewModel) {
        appUpdateViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val localizedStrings = remember(state.settings.appLanguage) {
        stringsForLanguage(state.settings.appLanguage)
    }

    SpendlyTheme(themePreference = state.settings.theme) {
        CompositionLocalProvider(LocalSpendlyStrings provides localizedStrings) {
            if (showSplash) {
                SplashScreen(onSplashFinished = { showSplash = false })
                return@CompositionLocalProvider
            }

            // Direct access to Dashboard by default (App Lock is OFF unless user manually enabled 6-digit PIN)
            if (state.settings.pinLockEnabled && securityState.isLocked) {
                LockScreen(
                    biometricEnabled = state.settings.biometricEnabled,
                    errorMessage = securityState.pinError,
                    lockoutUntilMillis = securityState.pinLockoutUntilMillis,
                    onSubmitPin = securityViewModel::verifyPinToUnlock,
                    onBiometricSuccess = securityViewModel::unlockWithFingerprint,
                    onFingerprintEnrollmentInvalidated = securityViewModel::onFingerprintEnrollmentInvalidated
                )
                return@CompositionLocalProvider
            }

            val spendlyColors = LocalSpendlyColors.current
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentDestination = backStackEntry?.destination

            var showAddEditSheet by remember { mutableStateOf(false) }
            var editingTransaction by remember { mutableStateOf<TransactionRecord?>(null) }
            var initialTxType by remember { mutableStateOf(TransactionType.EXPENSE) }
            var initialTxEpochDay by remember { mutableStateOf<Long?>(null) }

            val navItems = remember(localizedStrings) {
                listOf(
                    NavDestinationItem(HomeRoute, localizedStrings.navHome, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
                    NavDestinationItem(FinanceHubRoute, localizedStrings.navFinance, Icons.Rounded.AccountBalance, Icons.Outlined.AccountBalance, "nav_finance"),
                    NavDestinationItem(ReportsRoute, localizedStrings.navReports, Icons.Rounded.Assessment, Icons.Outlined.Assessment, "nav_reports"),
                    NavDestinationItem(SettingsRoute, localizedStrings.navProfile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
                )
            }

            fun navigateToTab(route: Any) {
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            fun navigateSubScreen(route: Any) {
                navController.navigate(route) {
                    launchSingleTop = true
                }
            }

            fun openAddSheet(
                type: TransactionType = TransactionType.EXPENSE,
                epochDay: Long? = null
            ) {
                editingTransaction = null
                initialTxType = type
                initialTxEpochDay = epochDay
                showAddEditSheet = true
            }

            fun openAiHub(tab: AiHubTab = AiHubTab.CHAT) {
                aiViewModel.selectTab(tab)
                navController.navigate(AiAssistantRoute(tab.name)) {
                    launchSingleTop = true
                }
            }

            fun openMonthlyRecap() {
                navigateSubScreen(MonthlyRecapRoute)
            }

            val showBottomNav = currentDestination?.hasRoute(HomeRoute::class) == true ||
                currentDestination?.hasRoute(FinanceHubRoute::class) == true ||
                currentDestination?.hasRoute(ReportsRoute::class) == true ||
                currentDestination?.hasRoute(SettingsRoute::class) == true ||
                currentDestination == null

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.padding(bottom = if (!useRail && showBottomNav) 86.dp else 8.dp)
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = innerPadding.calculateTopPadding(),
                                bottom = if (!useRail && showBottomNav) 0.dp else innerPadding.calculateBottomPadding()
                            )
                    ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                header = {
                                    Spacer(Modifier.height(12.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .background(spendlyColors.emeraldGradient)
                                            .clickable { openAddSheet(TransactionType.EXPENSE) }
                                            .testTag("nav_add_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Add transaction",
                                            tint = Color(0xFF031A12),
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                }
                            ) {
                                navItems.forEach { item ->
                                    val selected = currentDestination?.hasRoute(item.route::class) == true
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateToTab(item.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = spendlyColors.mintGreen,
                                            selectedTextColor = spendlyColors.mintGreen,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                                if (state.settings.aiEnabled) {
                                    val aiSelected = currentDestination?.hasRoute(AiAssistantRoute::class) == true
                                    NavigationRailItem(
                                        selected = aiSelected,
                                        onClick = { openAiHub(AiHubTab.CHAT) },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = localizedStrings.spendlyAi
                                            )
                                        },
                                        label = { Text(localizedStrings.spendlyAi) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = spendlyColors.mintGreen,
                                            selectedTextColor = spendlyColors.mintGreen,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_ai_rail")
                                    )
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = HomeRoute,
                            enterTransition = { fadeIn(animationSpec = tween(170)) },
                            exitTransition = { fadeOut(animationSpec = tween(140)) },
                            popEnterTransition = { fadeIn(animationSpec = tween(170)) },
                            popExitTransition = { fadeOut(animationSpec = tween(140)) },
                            modifier = Modifier.weight(1f)
                        ) {
                            composable<HomeRoute> {
                                HomeScreen(
                                    state = state,
                                    onShiftMonth = viewModel::shiftSelectedMonth,
                                    onSelectMember = viewModel::selectDashboardMember,
                                    onLockNow = securityViewModel::lockManually,
                                    onAddTransactionClick = { type -> openAddSheet(type) },
                                    onEditTransaction = { tx ->
                                        editingTransaction = tx
                                        initialTxType = tx.type
                                        initialTxEpochDay = tx.dateEpochDay
                                        showAddEditSheet = true
                                    },
                                    onDeleteTransaction = viewModel::deleteTransaction,
                                    onNavigateToTransactions = { navigateSubScreen(TransactionsRoute) },
                                    onNavigateToBudgets = { navigateSubScreen(BudgetsRoute) },
                                    onOpenAiHub = { tab -> openAiHub(tab) },
                                    onOpenMonthlyRecap = ::openMonthlyRecap,
                                    onOpenWallets = { navigateSubScreen(WalletsRoute) },
                                    onOpenCalendar = { navigateSubScreen(CalendarRoute) },
                                    onOpenAutoTrack = { navigateSubScreen(AutoTrackRoute) },
                                    onOpenFinanceHub = { navigateToTab(FinanceHubRoute) }
                                )
                            }

                            composable<FinanceHubRoute> {
                                FinanceHubScreen(
                                    state = state,
                                    onOpenWallets = { navigateSubScreen(WalletsRoute) },
                                    onOpenBudgets = { navigateSubScreen(BudgetsRoute) },
                                    onOpenEmiLoans = { navigateSubScreen(EmiLoansRoute) },
                                    onOpenSubscriptionsBills = { navigateSubScreen(SubscriptionsBillsRoute) },
                                    onOpenCalendar = { navigateSubScreen(CalendarRoute) },
                                    onOpenWealthTools = { navigateSubScreen(WealthToolsRoute) },
                                    onOpenAutoTrack = { navigateSubScreen(AutoTrackRoute) },
                                    onOpenAiHub = { openAiHub(AiHubTab.CHAT) },
                                    onOpenMonthlyRecap = ::openMonthlyRecap,
                                    onOpenTransactions = { navigateSubScreen(TransactionsRoute) }
                                )
                            }

                            composable<WalletsRoute> {
                                WalletsScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onSaveWallet = viewModel::saveWallet,
                                    onDeleteWallet = viewModel::deleteWallet,
                                    onAddTransfer = viewModel::addWalletTransfer,
                                    onDeleteTransfer = viewModel::deleteWalletTransfer
                                )
                            }

                            composable<CalendarRoute> {
                                CalendarScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onShiftMonth = viewModel::shiftCalendarMonth,
                                    onAddOnDate = { epochDay ->
                                        openAddSheet(TransactionType.EXPENSE, epochDay)
                                    },
                                    onEditTransaction = { item ->
                                        editingTransaction = item.transaction
                                        initialTxType = item.transaction.type
                                        initialTxEpochDay = item.transaction.dateEpochDay
                                        showAddEditSheet = true
                                    }
                                )
                            }

                            composable<EmiLoansRoute> {
                                EmiLoansScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onSaveLoan = viewModel::saveEmiLoan,
                                    onRecordPayment = { loanId, amountMinor, isPrepayment, walletId, logTx, note ->
                                        viewModel.recordEmiPayment(
                                            loanId = loanId,
                                            amountMinor = amountMinor,
                                            paidDateEpochDay = DateUtils.todayEpochDay(),
                                            isEarlyPrepayment = isPrepayment,
                                            walletId = walletId,
                                            logAsExpenseTransaction = logTx,
                                            note = note
                                        )
                                    },
                                    onToggleCompleted = viewModel::toggleEmiCompleted,
                                    onDeleteLoan = viewModel::deleteEmiLoan
                                )
                            }

                            composable<SubscriptionsBillsRoute> {
                                SubscriptionsBillsScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onSaveSubscription = viewModel::saveSubscription,
                                    onPaySubscription = viewModel::paySubscription,
                                    onDeleteSubscription = viewModel::deleteSubscription,
                                    onSaveBill = viewModel::saveRecurringBill,
                                    onPayBill = viewModel::payRecurringBill,
                                    onDeleteBill = viewModel::deleteRecurringBill
                                )
                            }

                            composable<WealthToolsRoute> {
                                WealthToolsScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onSaveDebt = viewModel::saveDebtRecord,
                                    onSettleDebt = viewModel::settleDebtAmount,
                                    onDeleteDebt = viewModel::deleteDebtRecord,
                                    onCommitSplit = viewModel::commitSplitExpense
                                )
                            }

                            composable<AutoTrackRoute> {
                                AutoTrackInboxScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onSetAutoTrackingEnabled = viewModel::setAutoTrackingEnabled,
                                    onSetAutoApproveHighConfidence = viewModel::setAutoApproveHighConfidence,
                                    onParseManualMessage = viewModel::parseAndIngestManualMessage,
                                    onApprovePending = viewModel::approvePendingAutoTransaction,
                                    onDismissPending = viewModel::dismissPendingAutoTransaction
                                )
                            }

                            composable<ReportsRoute> {
                                ReportsScreen(
                                    state = state,
                                    aiNarrativeState = aiState.reportNarrativeState,
                                    aiEnabled = state.settings.aiEnabled,
                                    aiConsentGranted = state.settings.aiConsentGranted,
                                    onGenerateAiReport = { aiViewModel.generateReportNarrative(state) },
                                    onGrantAiConsent = { viewModel.setAiConsentGranted(true) },
                                    onSelectPeriod = viewModel::selectReportPeriod,
                                    onShiftPeriod = viewModel::shiftReportPeriod,
                                    onSelectMember = viewModel::selectReportMember,
                                    onDefaultExportConfig = viewModel::defaultExportConfigForCurrentReport,
                                    onWritePreparedExport = { cfg, fmt, out ->
                                        viewModel.writePreparedExportToStream(cfg, fmt, out, aiViewModel.currentReportNarrative())
                                    },
                                    onGenerateShareExportFile = { cfg, fmt ->
                                        viewModel.generatePreparedExportCacheFile(cfg, fmt, aiViewModel.currentReportNarrative())
                                    },
                                    onOpenExportCenter = { navigateSubScreen(ExportDataRoute) },
                                    onNavigateToHistory = { navigateSubScreen(TransactionsRoute) },
                                    onEditTransaction = { tx ->
                                        editingTransaction = tx
                                        initialTxType = tx.type
                                        initialTxEpochDay = tx.dateEpochDay
                                        showAddEditSheet = true
                                    },
                                    onMessage = viewModel::notifyMessage,
                                    onOpenMonthlyRecap = ::openMonthlyRecap
                                )
                            }

                            composable<BudgetsRoute> {
                                BudgetsScreen(
                                    state = state,
                                    onShiftMonth = viewModel::shiftSelectedMonth,
                                    onSaveBudget = viewModel::saveBudget,
                                    onDeleteBudget = viewModel::deleteBudget,
                                    onSaveSavingsGoal = viewModel::saveSavingsGoal,
                                    onDeleteSavingsGoal = viewModel::deleteSavingsGoal,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<SettingsRoute> {
                                val updateSubtitle = when (val cs = updateState.checkState) {
                                    is UpdateCheckState.UpdateAvailable -> "Update available: v${cs.release.versionName}"
                                    is UpdateCheckState.UpToDate -> "v${updateState.installedVersionName} • Up to date"
                                    is UpdateCheckState.Checking -> "Checking GitHub Releases..."
                                    else -> "v${updateState.installedVersionName} • Check Releases"
                                }
                                SettingsScreen(
                                    state = state,
                                    appUpdateSubtitle = updateSubtitle,
                                    onOpenCategory = { cat -> navigateSubScreen(SettingsCategoryRoute(cat.name)) },
                                    onOpenExportData = { navigateSubScreen(ExportDataRoute) },
                                    onOpenBackupRestore = { navigateSubScreen(BackupRestoreRoute) },
                                    onOpenManageData = { navigateSubScreen(ManageFinancialDataRoute) },
                                    onOpenSecuritySettings = { navigateSubScreen(SecuritySettingsRoute) },
                                    onOpenPermissionManager = { navigateSubScreen(PermissionManagerRoute) },
                                    onOpenPrivacyLegalHub = { navigateSubScreen(PrivacyLegalHubRoute) },
                                    onOpenLegalDocument = { doc -> navigateSubScreen(LegalDocumentRoute(doc.name)) },
                                    onOpenHelpFaq = {
                                        navigateSubScreen(
                                            SupportCenterRoute(
                                                inquiryTypeName = SupportInquiryType.GENERAL_SUPPORT.name,
                                                focusFaqFirst = true
                                            )
                                        )
                                    },
                                    onOpenContactSupport = {
                                        navigateSubScreen(
                                            SupportCenterRoute(
                                                inquiryTypeName = SupportInquiryType.GENERAL_SUPPORT.name,
                                                focusFaqFirst = false
                                            )
                                        )
                                    },
                                    onOpenReportProblem = {
                                        navigateSubScreen(
                                            SupportCenterRoute(
                                                inquiryTypeName = SupportInquiryType.BUG_REPORT.name,
                                                focusFaqFirst = false
                                            )
                                        )
                                    },
                                    onOpenAppUpdates = { navigateSubScreen(AppUpdateRoute) },
                                    onOpenAboutSpendly = { navigateSubScreen(AboutSpendlyRoute) },
                                    onOpenAutoTrack = { navigateSubScreen(AutoTrackRoute) },
                                    onOpenAiAssistant = { openAiHub(AiHubTab.CHAT) },
                                    onAddMember = viewModel::addFamilyMember,
                                    onUpdateMember = viewModel::updateFamilyMember,
                                    onDeleteMember = viewModel::deleteFamilyMember
                                )
                            }

                            composable<SettingsCategoryRoute> { backStack ->
                                val args = backStack.toRoute<SettingsCategoryRoute>()
                                val category = SettingsCategory.entries.firstOrNull { it.name == args.categoryName }
                                    ?: SettingsCategory.PREFERENCES
                                val updateSubtitle = when (val cs = updateState.checkState) {
                                    is UpdateCheckState.UpdateAvailable -> "Update available: v${cs.release.versionName}"
                                    is UpdateCheckState.UpToDate -> "v${updateState.installedVersionName} • Up to date"
                                    is UpdateCheckState.Checking -> "Checking GitHub Releases..."
                                    else -> "v${updateState.installedVersionName} • Check Releases"
                                }
                                SettingsCategoryDetailScreen(
                                    category = category,
                                    state = state,
                                    appUpdateSubtitle = updateSubtitle,
                                    onBack = { navController.popBackStack() },
                                    onOpenExportData = { navigateSubScreen(ExportDataRoute) },
                                    onOpenBackupRestore = { navigateSubScreen(BackupRestoreRoute) },
                                    onOpenManageData = { navigateSubScreen(ManageFinancialDataRoute) },
                                    onOpenSecuritySettings = { navigateSubScreen(SecuritySettingsRoute) },
                                    onOpenPermissionManager = { navigateSubScreen(PermissionManagerRoute) },
                                    onOpenPrivacyLegalHub = { navigateSubScreen(PrivacyLegalHubRoute) },
                                    onOpenLegalDocument = { doc -> navigateSubScreen(LegalDocumentRoute(doc.name)) },
                                    onOpenHelpFaq = {
                                        navigateSubScreen(
                                            SupportCenterRoute(
                                                inquiryTypeName = SupportInquiryType.GENERAL_SUPPORT.name,
                                                focusFaqFirst = true
                                            )
                                        )
                                    },
                                    onOpenContactSupport = {
                                        navigateSubScreen(
                                            SupportCenterRoute(
                                                inquiryTypeName = SupportInquiryType.GENERAL_SUPPORT.name,
                                                focusFaqFirst = false
                                            )
                                        )
                                    },
                                    onOpenReportProblem = {
                                        navigateSubScreen(
                                            SupportCenterRoute(
                                                inquiryTypeName = SupportInquiryType.BUG_REPORT.name,
                                                focusFaqFirst = false
                                            )
                                        )
                                    },
                                    onOpenAppUpdates = { navigateSubScreen(AppUpdateRoute) },
                                    onOpenAboutSpendly = { navigateSubScreen(AboutSpendlyRoute) },
                                    onSetCurrency = viewModel::setCurrency,
                                    onSetTheme = viewModel::setTheme,
                                    onSetAppLanguage = viewModel::setAppLanguage,
                                    onSetDefaultMonthlyBudget = viewModel::setDefaultMonthlyBudget,
                                    onSetBudgetAlertThreshold = viewModel::setBudgetAlertThreshold,
                                    onSetNotificationsEnabled = viewModel::setNotificationsEnabled,
                                    onSetNotificationPreferences = viewModel::setNotificationPreferences,
                                    onSetAiEnabled = viewModel::setAiEnabled,
                                    onSetAiConsentGranted = viewModel::setAiConsentGranted,
                                    onSetAiLanguage = viewModel::setAiLanguage,
                                    onClearAiCache = aiViewModel::clearAllAiState,
                                    onOpenAiAssistant = { openAiHub(AiHubTab.CHAT) },
                                    onOpenAutoTrack = { navigateSubScreen(AutoTrackRoute) },
                                    onAddMember = viewModel::addFamilyMember,
                                    onUpdateMember = viewModel::updateFamilyMember,
                                    onDeleteMember = viewModel::deleteFamilyMember,
                                    onAddCategory = viewModel::addCategory,
                                    onDeleteCategory = viewModel::deleteCategory,
                                    onSetPin = { pin -> securityViewModel.enablePin(pin) },
                                    onDisablePin = viewModel::disablePin,
                                    onSetBiometricEnabled = securityViewModel::setFingerprintEnabled,
                                    onSetAutoLockOnBackground = securityViewModel::setAutoLockOnBackground,
                                    onLockNow = securityViewModel::lockManually,
                                    onMessage = viewModel::notifyMessage
                                )
                            }

                            composable<ExportDataRoute> {
                                ExportDataCenterScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onWritePreparedExport = { cfg, fmt, out ->
                                        viewModel.writePreparedExportToStream(cfg, fmt, out, aiViewModel.currentReportNarrative())
                                    },
                                    onGenerateShareExportFile = { cfg, fmt ->
                                        viewModel.generatePreparedExportCacheFile(cfg, fmt, aiViewModel.currentReportNarrative())
                                    },
                                    onBuildCategoriesCsv = viewModel::buildCategoriesCsv,
                                    onBuildBudgetsCsv = viewModel::buildBudgetsCsv,
                                    onStartCsvImport = viewModel::startCsvPreview,
                                    onMessage = viewModel::notifyMessage
                                )
                            }

                            composable<ManageFinancialDataRoute> {
                                ManageFinancialDataScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onMeasureCacheBytes = viewModel::measureTemporaryCacheBytes,
                                    onClearTemporaryCache = viewModel::clearTemporaryCache,
                                    onClearAiCache = aiViewModel::clearAllAiState,
                                    onDeleteSelectedTransactions = viewModel::deleteSelectedTransactions,
                                    onClearAllData = viewModel::clearAllData
                                )
                            }

                            composable<PrivacyLegalHubRoute> {
                                PrivacyLegalHubScreen(
                                    settings = state.settings,
                                    onBack = { navController.popBackStack() },
                                    onOpenDocument = { doc -> navigateSubScreen(LegalDocumentRoute(doc.name)) },
                                    onAcceptPrivacyPolicy = viewModel::acceptPrivacyPolicy,
                                    onSetAiConsentGranted = viewModel::setAiConsentGranted,
                                    onSetAutoTrackingEnabled = viewModel::setAutoTrackingEnabled,
                                    onWithdrawOptionalConsents = viewModel::withdrawOptionalConsents,
                                    onOpenExportData = { navigateSubScreen(ExportDataRoute) },
                                    onOpenManageData = { navigateSubScreen(ManageFinancialDataRoute) }
                                )
                            }

                            composable<LegalDocumentRoute> { backStack ->
                                val args = backStack.toRoute<LegalDocumentRoute>()
                                val docType = LegalDocumentType.entries.firstOrNull { it.name == args.docTypeName }
                                    ?: LegalDocumentType.PRIVACY_POLICY
                                LegalDocumentScreen(
                                    docType = docType,
                                    settings = state.settings,
                                    onBack = { navController.popBackStack() },
                                    onAcceptPrivacyPolicy = viewModel::acceptPrivacyPolicy,
                                    onSetAiConsentGranted = viewModel::setAiConsentGranted,
                                    onSetAutoTrackingEnabled = viewModel::setAutoTrackingEnabled,
                                    onMessage = viewModel::notifyMessage
                                )
                            }

                            composable<AboutSpendlyRoute> {
                                AboutSpendlyScreen(
                                    onBack = { navController.popBackStack() },
                                    onOpenLegalDocument = { doc -> navigateSubScreen(LegalDocumentRoute(doc.name)) },
                                    onOpenSupport = { inquiry ->
                                        navigateSubScreen(
                                            SupportCenterRoute(
                                                inquiryTypeName = inquiry.name,
                                                focusFaqFirst = false
                                            )
                                        )
                                    },
                                    onOpenAppUpdates = { navigateSubScreen(AppUpdateRoute) }
                                )
                            }

                            composable<SupportCenterRoute> { backStack ->
                                val args = backStack.toRoute<SupportCenterRoute>()
                                val inquiryType = SupportInquiryType.entries.firstOrNull { it.name == args.inquiryTypeName }
                                    ?: SupportInquiryType.GENERAL_SUPPORT
                                SupportCenterScreen(
                                    initialInquiryType = inquiryType,
                                    focusFaqFirst = args.focusFaqFirst,
                                    isOnline = isOnline,
                                    onBack = { navController.popBackStack() },
                                    onOpenPrivacyPolicy = {
                                        navigateSubScreen(LegalDocumentRoute(LegalDocumentType.PRIVACY_POLICY.name))
                                    },
                                    onMessage = viewModel::notifyMessage
                                )
                            }

                            composable<PermissionManagerRoute> {
                                PermissionManagerScreen(
                                    notificationAskedBefore = state.settings.notificationPermissionAsked,
                                    onNotificationAsked = securityViewModel::markNotificationPermissionAsked,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<BackupRestoreRoute> {
                                var pendingPass by remember { mutableStateOf<String?>(null) }
                                var showExportPassDialog by remember { mutableStateOf(false) }
                                var pendingImportText by remember { mutableStateOf<String?>(null) }

                                val exportLauncher = rememberLauncherForActivityResult(
                                    contract = ActivityResultContracts.CreateDocument("application/octet-stream")
                                ) { uri ->
                                    val pass = pendingPass ?: ""
                                    pendingPass = null
                                    if (uri != null) {
                                        scope.launch {
                                            viewModel.createBackupContent(pass).onSuccess { text ->
                                                runCatching {
                                                    context.contentResolver.openOutputStream(uri)?.use { out ->
                                                        out.write(text.toByteArray(Charsets.UTF_8))
                                                    } ?: error("Storage stream unavailable")
                                                }.onSuccess {
                                                    val label = if (pass.isNotBlank()) {
                                                        "AES-256-GCM encrypted backup file saved"
                                                    } else {
                                                        "Plain JSON backup file saved"
                                                    }
                                                    viewModel.recordBackupOutcome(true, label)
                                                    viewModel.notifyMessage(label)
                                                }.onFailure { err ->
                                                    val msg = "Failed to write backup file: ${err.localizedMessage ?: "Storage error"}"
                                                    viewModel.recordBackupOutcome(false, msg)
                                                    viewModel.notifyMessage(msg)
                                                }
                                            }.onFailure { err ->
                                                val msg = "Backup failed: ${err.localizedMessage ?: "Unknown error"}"
                                                viewModel.recordBackupOutcome(false, msg)
                                                viewModel.notifyMessage(msg)
                                            }
                                        }
                                    }
                                }

                                val importLauncher = rememberLauncherForActivityResult(
                                    contract = ActivityResultContracts.OpenDocument()
                                ) { uri ->
                                    if (uri != null) {
                                        runCatching {
                                            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                                        }.onSuccess { content ->
                                            if (!content.isNullOrBlank()) pendingImportText = content
                                            else viewModel.notifyMessage("Backup file is empty")
                                        }.onFailure {
                                            viewModel.notifyMessage("Could not read backup file")
                                        }
                                    }
                                }

                                LocalBackupRestoreScreen(
                                    settings = state.settings,
                                    onBack = { navController.popBackStack() },
                                    onToggleAutoLocalBackup = viewModel::setAutoBackupEnabled,
                                    onRunLocalSnapshotNow = viewModel::triggerAutoBackupNow,
                                    onExportLocalFileBackup = { showExportPassDialog = true },
                                    onImportLocalFileBackup = { importLauncher.launch(arrayOf("*/*")) },
                                    onListLocalSnapshots = viewModel::listLocalAutoBackups,
                                    onRestoreLocalSnapshot = { file, replace ->
                                        runCatching { file.readText(Charsets.UTF_8) }
                                            .onSuccess { raw ->
                                                viewModel.restoreBackup(raw, "", replace) {}
                                            }
                                            .onFailure { err ->
                                                viewModel.notifyMessage("Could not read snapshot: ${err.localizedMessage ?: "IO error"}")
                                            }
                                    }
                                )

                                if (showExportPassDialog) {
                                    BackupPassphraseDialog(
                                        title = "Export Encrypted Backup",
                                        subtitle = "Enter a passphrase to encrypt with AES-256-GCM, or leave blank for plain JSON.",
                                        showReplaceOption = false,
                                        onConfirm = { pass, _ ->
                                            showExportPassDialog = false
                                            pendingPass = pass
                                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                            exportLauncher.launch("SPENDLY_Backup_$stamp.spendly")
                                        },
                                        onDismiss = { showExportPassDialog = false }
                                    )
                                }

                                pendingImportText?.let { rawContent ->
                                    BackupPassphraseDialog(
                                        title = "Restore Backup File",
                                        subtitle = "Enter the backup passphrase if encrypted. Safe Merge mode is enabled by default to prevent accidental overwriting.",
                                        showReplaceOption = true,
                                        onConfirm = { pass, replace ->
                                            pendingImportText = null
                                            viewModel.restoreBackup(rawContent, pass, replace) {}
                                        },
                                        onDismiss = { pendingImportText = null }
                                    )
                                }
                            }

                            composable<SecuritySettingsRoute> {
                                SecuritySettingsScreen(
                                    securityState = securityState,
                                    settings = state.settings,
                                    onBack = { navController.popBackStack() },
                                    onEnablePin = securityViewModel::enablePin,
                                    onChangePin = securityViewModel::changePin,
                                    onDisablePin = securityViewModel::disablePin,
                                    onToggleFingerprint = securityViewModel::setFingerprintEnabled,
                                    onToggleAutoLockOnBackground = securityViewModel::setAutoLockOnBackground,
                                    onSelectAutoLockTimeout = securityViewModel::setAutoLockTimeout,
                                    onLockNow = securityViewModel::lockManually
                                )
                            }

                            composable<AppUpdateRoute> {
                                AppUpdateScreen(
                                    uiState = updateState,
                                    onBack = { navController.popBackStack() },
                                    onCheckForUpdates = appUpdateViewModel::checkForUpdates,
                                    onOpenOfficialDownload = appUpdateViewModel::openOfficialDownload
                                )
                            }

                            composable<TransactionsRoute> {
                                TransactionsScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onUpdateFilter = viewModel::updateFilter,
                                    onClearFilters = viewModel::clearFilters,
                                    onEditTransaction = { tx ->
                                        editingTransaction = tx
                                        initialTxType = tx.type
                                        initialTxEpochDay = tx.dateEpochDay
                                        showAddEditSheet = true
                                    },
                                    onDeleteTransaction = viewModel::deleteTransaction,
                                    onAddTransactionClick = { openAddSheet(TransactionType.EXPENSE) }
                                )
                            }

                            composable<AiAssistantRoute> { backStack ->
                                val routeArgs = backStack.toRoute<AiAssistantRoute>()
                                LaunchedEffect(routeArgs.initialTabName) {
                                    val parsedTab = AiHubTab.entries.firstOrNull { it.name == routeArgs.initialTabName }
                                    if (parsedTab != null) {
                                        aiViewModel.selectTab(parsedTab)
                                    }
                                }
                                AiAssistantScreen(
                                    appState = state,
                                    aiState = aiState,
                                    isOnline = isOnline,
                                    onBack = { navController.popBackStack() },
                                    onSelectTab = aiViewModel::selectTab,
                                    onSetAiEnabled = viewModel::setAiEnabled,
                                    onGrantConsent = viewModel::setAiConsentGranted,
                                    onSetAiLanguage = viewModel::setAiLanguage,
                                    onSendChat = { msg -> aiViewModel.sendChatMessage(msg, state) },
                                    onRetryChat = { aiViewModel.retryLastQuestion(state) },
                                    onClearChat = aiViewModel::clearChatHistory,
                                    onRefreshInsights = { aiViewModel.loadSmartInsights(state) },
                                    onGenerateBudgetPlan = { aiViewModel.generateBudgetPlan(state) },
                                    onAcceptOverallBudget = { limit ->
                                        aiViewModel.acceptOverallBudgetProposal(state, limit) {
                                            viewModel.notifyMessage("Monthly budget updated")
                                        }
                                    },
                                    onRejectOverallBudget = aiViewModel::rejectOverallBudgetProposal,
                                    onAcceptCategoryBudget = { catId, limit ->
                                        aiViewModel.acceptCategoryBudgetProposal(state, catId, limit) {
                                            viewModel.notifyMessage("Category budget saved")
                                        }
                                    },
                                    onRejectCategoryBudget = aiViewModel::rejectCategoryBudgetProposal,
                                    onRefreshCoaching = { aiViewModel.generateSavingsCoaching(state) },
                                    onSaveSavingsGoal = viewModel::saveSavingsGoal,
                                    onDeleteSavingsGoal = viewModel::deleteSavingsGoal,
                                    onMessage = viewModel::notifyMessage,
                                    onOpenMonthlyRecap = ::openMonthlyRecap
                                )
                            }

                            composable<MonthlyRecapRoute> {
                                MonthlyRecapScreen(
                                    appState = state,
                                    aiState = aiState,
                                    isOnline = isOnline,
                                    onBack = { navController.popBackStack() },
                                    onSelectRecapMonth = viewModel::selectRecapMonth,
                                    onShiftRecapMonth = viewModel::shiftRecapMonth,
                                    onAutoCheckCompletedRecap = {
                                        aiViewModel.maybeAutoGenerateCompletedMonthRecap(state)
                                    },
                                    onClearTransientRecapState = aiViewModel::clearMonthlyRecapTransientState,
                                    onGenerateRecapAi = {
                                        aiViewModel.generateMonthlyRecap(state, isManual = true)
                                    },
                                    onGrantConsent = { viewModel.setAiConsentGranted(true) },
                                    onApplyNextMonthBudget = { month, limit ->
                                        aiViewModel.applySuggestedNextMonthBudget(month, limit) {
                                            viewModel.notifyMessage(
                                                "Budget applied to ${DateUtils.formatMonthYear(month.plusMonths(1))}"
                                            )
                                        }
                                    },
                                    onGeneratePdfFile = viewModel::generateMonthlyRecapPdfCacheFile,
                                    onWritePdfToStream = viewModel::writeMonthlyRecapPdfToStream,
                                    onGenerateImageFile = viewModel::generateMonthlyRecapImageCacheFile,
                                    onWriteImageToStream = viewModel::writeMonthlyRecapImageToStream,
                                    onMessage = viewModel::notifyMessage
                                )
                            }
                        }
                    }

                    // Floating Pill-Shaped Liquid Glass Bottom Navigation
                    if (!useRail && showBottomNav) {
                        SpendlyBottomNavigationBar(
                            items = navItems,
                            isSelected = { route -> currentDestination?.hasRoute(route::class) == true },
                            onSelectTab = ::navigateToTab,
                            onAddClick = { openAddSheet(TransactionType.EXPENSE) },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 18.dp, vertical = 12.dp)
                        )
                    }
                    }
                }
            }

            if (showAddEditSheet) {
                AddEditTransactionSheet(
                    editing = editingTransaction,
                    initialType = initialTxType,
                    initialEpochDay = initialTxEpochDay,
                    categories = state.categories,
                    members = state.members,
                    wallets = state.wallets,
                    currency = state.settings.currency,
                    defaultMemberId = state.selectedDashboardMemberId,
                    aiEnabled = state.settings.aiEnabled,
                    aiConsentGranted = state.settings.aiConsentGranted,
                    txDraftState = aiState.txDraftState,
                    receiptScanState = aiState.receiptScanState,
                    existingTransactions = state.allTransactions,
                    onParseNaturalInput = { raw -> aiViewModel.parseNaturalTransaction(raw, state) },
                    onClearAiDraft = aiViewModel::clearTransactionDraft,
                    onScanReceiptBitmap = { bmp -> aiViewModel.scanReceiptBitmap(bmp, state) },
                    onClearReceiptScan = aiViewModel::clearReceiptScan,
                    onSuggestCategoryLocally = { note, type ->
                        aiViewModel.suggestCategoryLocally(note, type, state.categories)
                    },
                    onGrantAiConsent = { viewModel.setAiConsentGranted(true) },
                    onSave = { tx ->
                        viewModel.saveTransaction(tx) {
                            showAddEditSheet = false
                            editingTransaction = null
                            initialTxEpochDay = null
                        }
                    },
                    onDelete = viewModel::deleteTransaction,
                    onAddCustomCategory = viewModel::addCategory,
                    onDismiss = {
                        aiViewModel.clearTransactionDraft()
                        aiViewModel.clearReceiptScan()
                        showAddEditSheet = false
                        editingTransaction = null
                        initialTxEpochDay = null
                    }
                )
            }

            if (state.csvImportState.isVisible) {
                CsvImportPreviewDialog(
                    rows = state.csvImportState.rows,
                    members = state.members,
                    currency = state.settings.currency,
                    onToggleSelect = viewModel::toggleCsvRowSelection,
                    onToggleType = viewModel::toggleCsvRowType,
                    onConfirmImport = viewModel::confirmCsvImport,
                    onDismiss = viewModel::dismissCsvImport
                )
            }
        }
    }
}

@Composable
private fun SpendlyBottomNavigationBar(
    items: List<NavDestinationItem<out Any>>,
    isSelected: (Any) -> Boolean,
    onSelectTab: (Any) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val addInteraction = remember { MutableInteractionSource() }
    val addPressed by addInteraction.collectIsPressedAsState()
    val addScale by animateFloatAsState(
        targetValue = if (addPressed) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "add_pill_scale"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .shadow(
                elevation = if (spendlyColors.isDark) 16.dp else 14.dp,
                shape = RoundedCornerShape(34.dp),
                ambientColor = Color.Black.copy(alpha = 0.28f),
                spotColor = Color.Black.copy(alpha = 0.25f)
            )
            .testTag("floating_pill_bottom_nav"),
        shape = RoundedCornerShape(34.dp),
        color = spendlyColors.navPillBackground,
        border = BorderStroke(1.dp, spendlyColors.navPillBorderBrush)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(spendlyColors.glassSpecularSheen)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val leftItems = items.take(2)
                val rightItems = items.drop(2)

                leftItems.forEach { item ->
                    BottomNavSlot(
                        item = item,
                        selected = isSelected(item.route),
                        onClick = { onSelectTab(item.route) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Prominent Central Emerald Circular Add Button
                Box(
                    modifier = Modifier
                        .weight(0.95f)
                        .clickable(
                            interactionSource = addInteraction,
                            indication = null,
                            onClick = onAddClick
                        )
                        .testTag("nav_add_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .scale(addScale)
                            .shadow(
                                elevation = 8.dp,
                                shape = CircleShape,
                                ambientColor = spendlyColors.primaryGreen,
                                spotColor = spendlyColors.primaryGreen
                            )
                            .clip(CircleShape)
                            .background(spendlyColors.emeraldGradient),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add transaction",
                            tint = Color(0xFF031A12),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                rightItems.forEach { item ->
                    BottomNavSlot(
                        item = item,
                        selected = isSelected(item.route),
                        onClick = { onSelectTab(item.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomNavSlot(
    item: NavDestinationItem<out Any>,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val pillBg by animateColorAsState(
        targetValue = if (selected) spendlyColors.navActivePill else Color.Transparent,
        animationSpec = tween(220),
        label = "nav_pill_bg"
    )
    val contentTint by animateColorAsState(
        targetValue = if (selected) spendlyColors.primaryGreen else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "nav_pill_tint"
    )

    Column(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(pillBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp)
            .testTag(item.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
            contentDescription = item.label,
            tint = contentTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentTint,
            maxLines = 1
        )
    }
}
