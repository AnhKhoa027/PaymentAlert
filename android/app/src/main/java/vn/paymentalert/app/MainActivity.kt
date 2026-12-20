package vn.paymentalert.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.app.ui.screens.BanksScreen
import vn.paymentalert.app.ui.screens.DiagnosticsScreen
import vn.paymentalert.app.ui.screens.HomeScreen
import vn.paymentalert.app.ui.screens.OnboardingScreen
import vn.paymentalert.app.ui.screens.OrderMatchScreen
import vn.paymentalert.app.ui.screens.QrScreen
import vn.paymentalert.app.ui.screens.SettingsScreen
import vn.paymentalert.app.ui.screens.StatisticsScreen
import vn.paymentalert.app.ui.screens.SubscriptionScreen
import vn.paymentalert.app.ui.screens.TransactionsScreen
import vn.paymentalert.app.ui.theme.PaymentAlertTheme

private enum class AppRoute {
    HOME,
    TRANSACTIONS,
    STATISTICS,
    SETTINGS,
    BANKS,
    DIAGNOSTICS,
    ORDER_MATCH,
    SUBSCRIPTION,
    QR,
}

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val toast by viewModel.toastMessage.collectAsStateWithLifecycle()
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
                if (!state.prefs.onboardingCompleted) {
                    OnboardingScreen(
                        onAcceptConsent = { viewModel.completeOnboarding(consentGranted = true) },
                        onDeclineConsent = { viewModel.completeOnboarding(consentGranted = false) },
                    )
                } else {
                    PaymentAlertShell(
                        state = state,
                        viewModel = viewModel,
                        snackbarHostState = snackbarHostState,
                    )
                }
            }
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
    val showBottomBar = route in setOf(AppRoute.HOME, AppRoute.TRANSACTIONS, AppRoute.STATISTICS, AppRoute.SETTINGS)
    val navigateToDetails: (AppRoute) -> Unit = { destination ->
        previousRoute = route
        route = destination
    }
    val goBack: () -> Unit = { route = previousRoute }
    BackHandler(enabled = !showBottomBar, onBack = goBack)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = route == AppRoute.HOME,
                        onClick = { route = AppRoute.HOME },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Trang chủ") },
                        label = { Text("Trang chủ") },
                    )
                    NavigationBarItem(
                        selected = route == AppRoute.TRANSACTIONS,
                        onClick = { route = AppRoute.TRANSACTIONS },
                        icon = { Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null) },
                        label = { Text("Giao dịch") },
                    )
                    NavigationBarItem(
                        selected = route == AppRoute.STATISTICS,
                        onClick = { route = AppRoute.STATISTICS },
                        icon = { Icon(Icons.Default.BarChart, contentDescription = "Thống kê") },
                        label = { Text("Thống kê") },
                    )
                    NavigationBarItem(
                        selected = route == AppRoute.SETTINGS,
                        onClick = { route = AppRoute.SETTINGS },
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Cài đặt") },
                        label = { Text("Cài đặt") },
                    )
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (route) {
                AppRoute.HOME -> HomeScreen(
                    state = state,
                    viewModel = viewModel,
                    onNavigateDiagnostics = { navigateToDetails(AppRoute.DIAGNOSTICS) },
                    onNavigateBanks = { navigateToDetails(AppRoute.BANKS) },
                    onNavigateOrderMatch = { navigateToDetails(AppRoute.ORDER_MATCH) },
                    onNavigateSubscription = { navigateToDetails(AppRoute.SUBSCRIPTION) },
                )
                AppRoute.TRANSACTIONS -> TransactionsScreen(state = state, viewModel = viewModel)
                AppRoute.STATISTICS -> StatisticsScreen(state = state)
                AppRoute.SETTINGS -> SettingsScreen(
                    state = state,
                    viewModel = viewModel,
                    onNavigateBanks = { navigateToDetails(AppRoute.BANKS) },
                    onNavigateDiagnostics = { navigateToDetails(AppRoute.DIAGNOSTICS) },
                    onNavigateSubscription = { navigateToDetails(AppRoute.SUBSCRIPTION) },
                    onNavigateQr = { navigateToDetails(AppRoute.QR) },
                )
                AppRoute.BANKS -> BanksScreen(state = state, viewModel = viewModel, onBack = goBack)
                AppRoute.DIAGNOSTICS -> DiagnosticsScreen(state = state, viewModel = viewModel, onBack = goBack)
                AppRoute.ORDER_MATCH -> OrderMatchScreen(
                    viewModel = viewModel, masked = state.prefs.privacyModeEnabled, onBack = goBack,
                )
                AppRoute.SUBSCRIPTION -> SubscriptionScreen(state = state, viewModel = viewModel, onBack = goBack)
                AppRoute.QR -> QrScreen(state.prefs, viewModel, goBack)
            }
        }
    }
}
