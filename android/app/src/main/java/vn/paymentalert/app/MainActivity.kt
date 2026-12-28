package vn.paymentalert.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.app.ui.EntryScreen
import vn.paymentalert.app.ui.entryScreen
import vn.paymentalert.app.ui.screens.BanksScreen
import vn.paymentalert.app.ui.screens.DiagnosticsScreen
import vn.paymentalert.app.ui.screens.HomeScreen
import vn.paymentalert.app.ui.screens.OnboardingScreen
import vn.paymentalert.app.ui.screens.WelcomeScreen
import vn.paymentalert.app.ui.screens.GuidedSetupScreen
import vn.paymentalert.app.ui.screens.OrderMatchScreen
import vn.paymentalert.app.ui.screens.QrScreen
import vn.paymentalert.app.ui.screens.SettingsScreen
import vn.paymentalert.app.ui.screens.SettingsPage
import vn.paymentalert.app.ui.screens.StatisticsScreen
import vn.paymentalert.app.ui.screens.SubscriptionScreen
import vn.paymentalert.app.ui.screens.TransactionsScreen
import vn.paymentalert.app.ui.theme.PaymentAlertTheme

private enum class AppRoute(val tabLabel: String? = null, val tabIcon: ImageVector? = null) {
    HOME("Trang chủ", Icons.Outlined.Home),
    TRANSACTIONS("Lịch sử", Icons.AutoMirrored.Outlined.ReceiptLong),
    STATISTICS("Thống kê", Icons.Outlined.BarChart),
    SETTINGS("Cài đặt", Icons.Outlined.Settings),
    BANKS,
    DIAGNOSTICS,
    ORDER_MATCH,
    SHIFT_HISTORY,
    SUBSCRIPTION,
    ACCOUNT,
    QR,
}

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_PaymentAlert)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val toast by viewModel.toastMessage.collectAsStateWithLifecycle()
            val signInBusy by viewModel.signInBusy.collectAsStateWithLifecycle()
            var preview by rememberSaveable { mutableStateOf(false) }
            val snackbarHostState = remember { SnackbarHostState() }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !state.prefs.darkThemeEnabled
                    isAppearanceLightNavigationBars = !state.prefs.darkThemeEnabled
                }
            }

            LaunchedEffect(toast) {
                val msg = toast
                if (!msg.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearMessage()
                }
            }

            PaymentAlertTheme(darkTheme = state.prefs.darkThemeEnabled) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    PaymentAlertEntry(state, signInBusy, preview, { preview = true }, snackbarHostState)
                }
            }
        }
    }

    @Composable
    private fun PaymentAlertEntry(
        state: vn.paymentalert.app.ui.MainUiState,
        signInBusy: Boolean,
        preview: Boolean,
        onPreview: () -> Unit,
        snackbarHostState: SnackbarHostState,
    ) {
        when (entryScreen(state.preferencesLoaded, state.prefs.onboardingCompleted, state.onboardingAccount,
            preview, state.setupStep, state.prefs.setupByAccount.isNotEmpty())) {
            EntryScreen.LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            EntryScreen.WELCOME -> Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
                WelcomeScreen(
                    modifier = Modifier.padding(padding),
                    signInBusy = signInBusy,
                    onSignIn = { viewModel.signIn(this) },
                    onPreview = onPreview,
                )
            }
            EntryScreen.CONSENT -> OnboardingScreen(
                onAcceptConsent = { viewModel.completeOnboarding(consentGranted = true) },
                onDeclineConsent = { viewModel.completeOnboarding(consentGranted = false) },
            )
            EntryScreen.SETUP -> Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
                state.setupStep?.let { GuidedSetupScreen(it, state, viewModel, Modifier.padding(padding)) }
            }
            EntryScreen.HOME -> PaymentAlertShell(
                state = state,
                viewModel = viewModel,
                snackbarHostState = snackbarHostState,
            )
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDiagnostics()
    }
}

@Composable
private fun PaymentAlertShell(
    state: vn.paymentalert.app.ui.MainUiState,
    viewModel: MainViewModel,
    snackbarHostState: SnackbarHostState,
) {
    var route by rememberSaveable { mutableStateOf(AppRoute.HOME) }
    var previousRoute by rememberSaveable { mutableStateOf(AppRoute.HOME) }
    var planFromAccount by rememberSaveable { mutableStateOf(false) }
    val holder = rememberSaveableStateHolder()
    var shiftHistoryId by rememberSaveable { mutableStateOf<String?>(null) }
    var settingsPage by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    val showBottomBar = route.tabLabel != null && (route != AppRoute.SETTINGS || settingsPage == null)
    val navigateToDetails: (AppRoute) -> Unit = { destination ->
        previousRoute = route
        route = destination
    }
    val goBack: () -> Unit = {
        if (route == AppRoute.SUBSCRIPTION && planFromAccount) {
            route = AppRoute.ACCOUNT
            planFromAccount = false
        } else route = previousRoute
    }
    BackHandler(enabled = route.tabLabel == null, onBack = goBack)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) PaymentAlertBottomNavigation(route) { route = it }
        },
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            holder.SaveableStateProvider(route.name) {
                when (route) {
                    AppRoute.HOME -> HomeScreen(
                        state = state,
                        viewModel = viewModel,
                        onSetup = { navigateToDetails(if (state.onboardingAccount) AppRoute.DIAGNOSTICS else AppRoute.ACCOUNT) },
                        onOrderMatch = { navigateToDetails(AppRoute.ORDER_MATCH) },
                        onSubscription = { navigateToDetails(AppRoute.SUBSCRIPTION) },
                        onQr = { navigateToDetails(AppRoute.QR) },
                        onHistory = { route = AppRoute.TRANSACTIONS },
                        onAccount = { navigateToDetails(AppRoute.ACCOUNT) },
                    )
                    AppRoute.TRANSACTIONS -> TransactionsScreen(state = state, viewModel = viewModel)
                    AppRoute.STATISTICS -> StatisticsScreen(state = state)
                    AppRoute.SETTINGS -> SettingsScreen(
                        state = state,
                        viewModel = viewModel,
                        page = settingsPage,
                        onPage = { settingsPage = it },
                        onNavigateBanks = { navigateToDetails(AppRoute.BANKS) },
                        onNavigateDiagnostics = { navigateToDetails(AppRoute.DIAGNOSTICS) },
                        onNavigateSubscription = { navigateToDetails(AppRoute.SUBSCRIPTION) },
                        onNavigateQr = { navigateToDetails(AppRoute.QR) },
                        onNavigateAccount = { navigateToDetails(AppRoute.ACCOUNT) },
                        onNavigateMatch = { navigateToDetails(AppRoute.ORDER_MATCH) },
                        onNavigateShiftHistory = { sessionId ->
                            shiftHistoryId = sessionId
                            navigateToDetails(AppRoute.SHIFT_HISTORY)
                        },
                        onNavigateHome = { route = AppRoute.HOME },
                        onNavigateTransactions = { route = AppRoute.TRANSACTIONS },
                    )
                    AppRoute.BANKS -> BanksScreen(state = state, viewModel = viewModel, onBack = goBack)
                    AppRoute.DIAGNOSTICS -> DiagnosticsScreen(state = state, viewModel = viewModel, onBack = goBack)
                    AppRoute.ORDER_MATCH -> OrderMatchScreen(
                        viewModel = viewModel, masked = state.prefs.privacyModeEnabled, onBack = goBack,
                    )
                    AppRoute.SHIFT_HISTORY -> shiftHistoryId?.let {
                        TransactionsScreen(state, viewModel, sessionId = it, onBack = goBack)
                    }
                    AppRoute.SUBSCRIPTION -> SubscriptionScreen(state = state, viewModel = viewModel, onBack = goBack)
                    AppRoute.ACCOUNT -> SubscriptionScreen(state = state, viewModel = viewModel, onBack = goBack, accountOnly = true,
                        onPlan = {
                            planFromAccount = true
                            route = AppRoute.SUBSCRIPTION
                        })
                    AppRoute.QR -> QrScreen(state.prefs, viewModel, goBack)
                }
            }
        }
    }
}

@Composable
private fun PaymentAlertBottomNavigation(current: AppRoute, onSelect: (AppRoute) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().background(colors.surface).windowInsetsPadding(WindowInsets.navigationBars)) {
        HorizontalDivider(color = colors.outlineVariant)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 69.dp).padding(horizontal = 14.dp).selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppRoute.entries.forEach { tab ->
                val label = tab.tabLabel ?: return@forEach
                val icon = checkNotNull(tab.tabIcon)
                val selected = current == tab
                val tint = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant
                Column(
                    Modifier.weight(1f).heightIn(min = 68.dp).selectable(
                        selected = selected, onClick = { onSelect(tab) }, role = Role.Tab,
                    ).padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
                ) {
                    Box(
                        Modifier.size(52.dp, 32.dp).then(
                            if (selected) Modifier.background(colors.secondaryContainer, RoundedCornerShape(13.dp)) else Modifier,
                        ),
                        contentAlignment = Alignment.Center,
                    ) { Icon(icon, null, Modifier.size(22.dp), tint = tint) }
                    Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, color = tint)
                }
            }
        }
    }
}
