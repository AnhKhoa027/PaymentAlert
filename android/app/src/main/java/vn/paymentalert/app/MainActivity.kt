package vn.paymentalert.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.paymentalert.app.ui.MainViewModel
import vn.paymentalert.app.ui.screens.BanksScreen
import vn.paymentalert.app.ui.screens.DiagnosticsScreen
import vn.paymentalert.app.ui.screens.HomeScreen
import vn.paymentalert.app.ui.screens.OnboardingScreen
import vn.paymentalert.app.ui.screens.OrderMatchScreen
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
    var route by remember { mutableStateOf(AppRoute.HOME) }
    val showBottomBar = route in setOf(AppRoute.HOME, AppRoute.TRANSACTIONS, AppRoute.STATISTICS, AppRoute.SETTINGS)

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
                        icon = { Icon(Icons.Default.ReceiptLong, contentDescription = "Giao dịch") },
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
                    onNavigateDiagnostics = { route = AppRoute.DIAGNOSTICS },
                    onNavigateBanks = { route = AppRoute.BANKS },
                    onNavigateOrderMatch = { route = AppRoute.ORDER_MATCH },
                    onNavigateSubscription = { route = AppRoute.SUBSCRIPTION },
                )
                AppRoute.TRANSACTIONS -> TransactionsScreen(state = state, viewModel = viewModel)
                AppRoute.STATISTICS -> StatisticsScreen(state = state)
                AppRoute.SETTINGS -> SettingsScreen(
                    state = state,
                    viewModel = viewModel,
                    onNavigateBanks = { route = AppRoute.BANKS },
                    onNavigateDiagnostics = { route = AppRoute.DIAGNOSTICS },
                    onNavigateSubscription = { route = AppRoute.SUBSCRIPTION },
                )
                AppRoute.BANKS -> BanksScreen(state = state, viewModel = viewModel, onBack = { route = AppRoute.HOME })
                AppRoute.DIAGNOSTICS -> DiagnosticsScreen(state = state, viewModel = viewModel, onBack = { route = AppRoute.HOME })
                AppRoute.ORDER_MATCH -> OrderMatchScreen(viewModel = viewModel, onBack = { route = AppRoute.HOME })
                AppRoute.SUBSCRIPTION -> SubscriptionScreen(state = state, viewModel = viewModel, onBack = { route = AppRoute.SETTINGS })
            }
        }
    }
}
