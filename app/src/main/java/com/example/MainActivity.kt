package com.example

import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.data.update.UpdateCheckState
import com.example.domain.model.AiHubTab
import com.example.domain.model.OnboardingStage
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import com.example.ui.components.SpendlySymbolBadge
import com.example.ui.screens.AccountProfileScreen
import com.example.ui.screens.AddEditTransactionSheet
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AppUpdateScreen
import com.example.ui.screens.AutoTrackInboxScreen
import com.example.ui.screens.BackupPassphraseDialog
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.ChangeSixDigitPinDialog
import com.example.ui.screens.EmiLoansScreen
import com.example.ui.screens.FinanceHubScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.MonthlyRecapScreen
import com.example.ui.screens.PermissionManagerScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SecuritySettingsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpendlyOnboardingHost
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SubscriptionsBillsScreen
import com.example.ui.screens.SyncStatusScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.WalletsScreen
import com.example.ui.screens.WealthToolsScreen
import com.example.ui.screens.findFragmentActivity
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.LocalSpendlyStrings
import com.example.ui.theme.SpendlyBackground
import com.example.ui.theme.SpendlyTheme
import com.example.ui.theme.stringsForLanguage
import com.example.ui.viewmodel.AppUpdateViewModel
import com.example.ui.viewmodel.SpendlyAiViewModel
import com.example.ui.viewmodel.SpendlyAuthSyncViewModel
import com.example.ui.viewmodel.SpendlyMainViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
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
@Serializable object AccountProfileRoute
@Serializable object PermissionManagerRoute
@Serializable object SyncStatusRoute
@Serializable object BackupRestoreRoute
@Serializable object SecuritySettingsRoute
@Serializable object AppUpdateRoute
@Serializable data class AiAssistantRoute(val initialTabName: String = AiHubTab.CHAT.name)

private data class NavDestinationItem<T : Any>(
    val route: T,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : FragmentActivity() {
    private val oauthCallbackFlow = MutableSharedFlow<Uri>(extraBufferCapacity = 4)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        dispatchOAuthIntent(intent)
        setContent {
            val viewModel: SpendlyMainViewModel = viewModel(factory = SpendlyMainViewModel.Factory)
            val aiViewModel: SpendlyAiViewModel = viewModel(factory = SpendlyAiViewModel.Factory)
            val authSyncViewModel: SpendlyAuthSyncViewModel = viewModel(factory = SpendlyAuthSyncViewModel.Factory)
            val appUpdateViewModel: AppUpdateViewModel = viewModel(factory = AppUpdateViewModel.Factory)
            SpendlyRootApp(
                viewModel = viewModel,
                aiViewModel = aiViewModel,
                authSyncViewModel = authSyncViewModel,
                appUpdateViewModel = appUpdateViewModel,
                oauthCallbackFlow = oauthCallbackFlow
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchOAuthIntent(intent)
    }

    private fun dispatchOAuthIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "com.aistudio.spendly.kpxmvr" && data.host == "auth-callback") {
            oauthCallbackFlow.tryEmit(data)
        }
    }
}

@Composable
fun SpendlyRootApp(
    viewModel: SpendlyMainViewModel,
    aiViewModel: SpendlyAiViewModel,
    authSyncViewModel: SpendlyAuthSyncViewModel,
    appUpdateViewModel: AppUpdateViewModel,
    oauthCallbackFlow: SharedFlow<Uri>
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val aiState by aiViewModel.aiState.collectAsStateWithLifecycle()
    val authState by authSyncViewModel.uiState.collectAsStateWithLifecycle()
    val updateState by appUpdateViewModel.uiState.collectAsStateWithLifecycle()
    val isOnline by aiViewModel.isOnlineFlow.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showSplash by remember { mutableStateOf(true) }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Apply or clear FLAG_SECURE when user toggles Privacy Screen
    LaunchedEffect(state.settings.secureScreenEnabled) {
        val window = context.findFragmentActivity()?.window ?: return@LaunchedEffect
        if (state.settings.secureScreenEnabled) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    // Handle OAuth browser fallback callbacks (PKCE deep link)
    LaunchedEffect(oauthCallbackFlow) {
        oauthCallbackFlow.collect { uri ->
            authSyncViewModel.handleOAuthCallbackUri(uri)
        }
    }

    // Auto-Lock on background/foreground honoring configurable AutoLockTimeout
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> authSyncViewModel.onAppBackgrounded()
                Lifecycle.Event.ON_START -> authSyncViewModel.onAppForegrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Automatic sync trigger whenever network connectivity returns
    DisposableEffect(context) {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                authSyncViewModel.onConnectivityRestored()
            }
        }
        val registered = runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm?.registerNetworkCallback(request, callback)
            true
        }.getOrDefault(false)
        onDispose {
            if (registered) {
                runCatching { cm?.unregisterNetworkCallback(callback) }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(authSyncViewModel) {
        authSyncViewModel.events.collect { message ->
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

            if (authState.isCheckingSession) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SpendlyBackground),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SpendlySymbolBadge(containerSize = 72.dp, symbolPadding = 12.dp, cornerRadius = 22.dp)
                        CircularProgressIndicator(color = LocalSpendlyColors.current.primaryGreen)
                        Text(
                            text = "Verifying session & security vault...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                return@CompositionLocalProvider
            }

            if (authState.onboardingStage != OnboardingStage.COMPLETE) {
                SpendlyOnboardingHost(
                    stage = authState.onboardingStage,
                    notificationAskedBefore = state.settings.notificationPermissionAsked,
                    isAuthBusy = authState.isAuthBusy,
                    authError = authState.authError,
                    onboardingPinError = authState.onboardingPinError,
                    fingerprintAvailability = authState.fingerprintAvailability,
                    onWelcomeNext = authSyncViewModel::advanceFromWelcome,
                    onNotificationAsked = authSyncViewModel::markNotificationPermissionAsked,
                    onPermissionsNext = authSyncViewModel::advanceFromPermissions,
                    onContinueWithGoogle = {
                        context.findFragmentActivity()?.let { act ->
                            authSyncViewModel.continueWithGoogle(act, isPinRecovery = false)
                        }
                    },
                    onContinueOffline = authSyncViewModel::continueOfflineLocalMode,
                    onSubmitPinCreate = authSyncViewModel::submitOnboardingPinCreate,
                    onBackToPinCreate = authSyncViewModel::backToPinCreate,
                    onSubmitPinConfirm = authSyncViewModel::submitOnboardingPinConfirm,
                    onCompleteFingerprint = authSyncViewModel::completeFingerprintOnboarding
                )
                return@CompositionLocalProvider
            }

            if (authState.isLocked) {
                LockScreen(
                    biometricEnabled = state.settings.biometricEnabled,
                    errorMessage = authState.pinError,
                    lockoutUntilMillis = authState.pinLockoutUntilMillis,
                    accountMode = authState.accountMode,
                    onSubmitPin = authSyncViewModel::verifyPinToUnlock,
                    onBiometricSuccess = authSyncViewModel::unlockWithFingerprint,
                    onFingerprintEnrollmentInvalidated = authSyncViewModel::onFingerprintEnrollmentInvalidated,
                    onForgotPinRecoverViaGoogle = {
                        context.findFragmentActivity()?.let { act ->
                            authSyncViewModel.continueWithGoogle(act, isPinRecovery = true)
                        }
                    }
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
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!useRail && showBottomNav) {
                            SpendlyBottomNavigationBar(
                                items = navItems,
                                isSelected = { route -> currentDestination?.hasRoute(route::class) == true },
                                onSelectTab = ::navigateToTab,
                                onAddClick = { openAddSheet(TransactionType.EXPENSE) }
                            )
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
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
                            modifier = Modifier.weight(1f)
                        ) {
                            composable<HomeRoute> {
                                HomeScreen(
                                    state = state,
                                    onShiftMonth = viewModel::shiftSelectedMonth,
                                    onSelectMember = viewModel::selectDashboardMember,
                                    onLockNow = authSyncViewModel::lockManually,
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
                                    onBuildCsv = viewModel::buildCsvExportContent,
                                    onBuildExcel = viewModel::buildExcelExportContent,
                                    onGeneratePdfFile = {
                                        viewModel.generateReportPdfCacheFile(aiViewModel.currentReportNarrative())
                                    },
                                    onWritePdfToStream = { out ->
                                        viewModel.writeReportPdfToStream(out, aiViewModel.currentReportNarrative())
                                    },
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
                                    is UpdateCheckState.UpdateAvailable -> "Update available: v${cs.release.versionName} • Tap to view release notes"
                                    is UpdateCheckState.UpToDate -> "v${updateState.installedVersionName} • Up to date"
                                    is UpdateCheckState.Checking -> "Checking official GitHub Releases..."
                                    else -> "v${updateState.installedVersionName} • Check official GitHub Releases"
                                }
                                SettingsScreen(
                                    state = state,
                                    authState = authState,
                                    onOpenAccountProfile = { navigateSubScreen(AccountProfileRoute) },
                                    onOpenSyncStatus = { navigateSubScreen(SyncStatusRoute) },
                                    onOpenBackupRestore = { navigateSubScreen(BackupRestoreRoute) },
                                    onOpenSecuritySettings = { navigateSubScreen(SecuritySettingsRoute) },
                                    onOpenPermissionManager = { navigateSubScreen(PermissionManagerRoute) },
                                    onOpenAppUpdates = { navigateSubScreen(AppUpdateRoute) },
                                    appUpdateSubtitle = updateSubtitle,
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
                                    onSetPin = viewModel::setPin,
                                    onDisablePin = viewModel::disablePin,
                                    onSetBiometricEnabled = authSyncViewModel::setFingerprintEnabled,
                                    onSetAutoLockOnBackground = viewModel::setAutoLockOnBackground,
                                    onSetSecureScreenEnabled = viewModel::setSecureScreenEnabled,
                                    onLockNow = authSyncViewModel::lockManually,
                                    onSetAutoBackupEnabled = viewModel::setAutoBackupEnabled,
                                    onTriggerAutoBackupNow = viewModel::triggerAutoBackupNow,
                                    onCreateBackupContent = viewModel::createBackupContent,
                                    onRestoreBackupContent = { content, pass, replace ->
                                        viewModel.restoreBackup(content, pass, replace) {}
                                    },
                                    onStartCsvImport = viewModel::startCsvPreview,
                                    onConfirmCsvImport = viewModel::confirmCsvImport,
                                    onToggleCsvRow = viewModel::toggleCsvRowSelection,
                                    onToggleCsvType = viewModel::toggleCsvRowType,
                                    onDismissCsvImport = viewModel::dismissCsvImport,
                                    onBuildAllCsv = viewModel::buildAllTransactionsCsv,
                                    onClearAllData = viewModel::clearAllData,
                                    onMessage = viewModel::notifyMessage
                                )
                            }

                            composable<AccountProfileRoute> {
                                var showChangePinFromProfile by remember { mutableStateOf(false) }
                                AccountProfileScreen(
                                    authState = authState,
                                    settings = state.settings,
                                    onBack = { navController.popBackStack() },
                                    onContinueWithGoogle = {
                                        context.findFragmentActivity()?.let { act ->
                                            authSyncViewModel.continueWithGoogle(act, isPinRecovery = false)
                                        }
                                    },
                                    onSyncNow = { authSyncViewModel.syncNow(silent = false) },
                                    onOpenChangePin = { showChangePinFromProfile = true },
                                    onToggleFingerprint = authSyncViewModel::setFingerprintEnabled,
                                    onLogout = { authSyncViewModel.logout(context) },
                                    onDeleteAccount = { cb -> authSyncViewModel.deleteAccount(context, cb) }
                                )
                                if (showChangePinFromProfile) {
                                    ChangeSixDigitPinDialog(
                                        onSubmit = authSyncViewModel::changePin,
                                        onDismiss = { showChangePinFromProfile = false }
                                    )
                                }
                            }

                            composable<PermissionManagerRoute> {
                                PermissionManagerScreen(
                                    notificationAskedBefore = state.settings.notificationPermissionAsked,
                                    onNotificationAsked = authSyncViewModel::markNotificationPermissionAsked,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable<SyncStatusRoute> {
                                SyncStatusScreen(
                                    authState = authState,
                                    onBack = { navController.popBackStack() },
                                    onSyncNow = { authSyncViewModel.syncNow(silent = false) },
                                    onContinueWithGoogle = {
                                        context.findFragmentActivity()?.let { act ->
                                            authSyncViewModel.continueWithGoogle(act, isPinRecovery = false)
                                        }
                                    },
                                    onResolveConflict = authSyncViewModel::resolveConflict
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
                                                    }
                                                }.onSuccess {
                                                    viewModel.notifyMessage("Local encrypted backup saved")
                                                }.onFailure {
                                                    viewModel.notifyMessage("Failed to write backup file")
                                                }
                                            }.onFailure {
                                                viewModel.notifyMessage("Backup failed: ${it.localizedMessage}")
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

                                BackupRestoreScreen(
                                    authState = authState,
                                    settings = state.settings,
                                    onBack = { navController.popBackStack() },
                                    onToggleAutoCloudBackup = authSyncViewModel::setAutoCloudBackupEnabled,
                                    onRunManualCloudBackup = authSyncViewModel::runManualCloudBackup,
                                    onRestoreFromCloud = authSyncViewModel::restoreFromCloud,
                                    onToggleAutoLocalBackup = viewModel::setAutoBackupEnabled,
                                    onRunLocalSnapshotNow = viewModel::triggerAutoBackupNow,
                                    onExportLocalFileBackup = { showExportPassDialog = true },
                                    onImportLocalFileBackup = { importLauncher.launch(arrayOf("*/*")) }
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
                                        subtitle = "Enter the backup passphrase if encrypted.",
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
                                    authState = authState,
                                    settings = state.settings,
                                    onBack = { navController.popBackStack() },
                                    onChangePin = authSyncViewModel::changePin,
                                    onToggleFingerprint = authSyncViewModel::setFingerprintEnabled,
                                    onToggleAutoLockOnBackground = viewModel::setAutoLockOnBackground,
                                    onSelectAutoLockTimeout = authSyncViewModel::setAutoLockTimeout,
                                    onToggleSecureScreen = viewModel::setSecureScreenEnabled,
                                    onLockNow = authSyncViewModel::lockManually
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
        }
    }
}

@Composable
private fun SpendlyBottomNavigationBar(
    items: List<NavDestinationItem<out Any>>,
    isSelected: (Any) -> Boolean,
    onSelectTab: (Any) -> Unit,
    onAddClick: () -> Unit
) {
    val spendlyColors = LocalSpendlyColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, spendlyColors.cardBorder),
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(74.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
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

            // Center prominent Emerald-to-Mint circular Add CTA
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onAddClick
                    )
                    .testTag("nav_add_button"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .shadow(8.dp, CircleShape, ambientColor = spendlyColors.primaryGreen, spotColor = spendlyColors.primaryGreen)
                        .clip(CircleShape)
                        .background(spendlyColors.emeraldGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add",
                        tint = Color(0xFF031A12),
                        modifier = Modifier.size(28.dp)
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

@Composable
private fun BottomNavSlot(
    item: NavDestinationItem<out Any>,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val tint = if (selected) spendlyColors.primaryGreen else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .height(64.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .testTag(item.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
            contentDescription = item.label,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = tint,
            maxLines = 1
        )
    }
}
