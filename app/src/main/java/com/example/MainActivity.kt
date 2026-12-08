package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pingo.data.preferences.AppPreferences
import com.example.pingo.notification.NotificationHelper
import com.example.pingo.presentation.history.HistoryViewModel
import com.example.pingo.presentation.navigation.PingoAppRoot
import com.example.pingo.presentation.network.NetworkViewModel
import com.example.pingo.presentation.ping.PingViewModel
import com.example.pingo.presentation.settings.SettingsViewModel
import com.example.ui.theme.PingoTheme

/**
 * اکتیویتی اصلی برنامه پینگو
 * پشتیبانی از Edge-to-Edge، درخواست مجوز اعلان در اندروید ۱۳+،
 * باز کردن مستقیم نتایج از طریق اعلان و اعمال پوسته فارسی راست‌به‌چپ
 */
class MainActivity : ComponentActivity() {

    private var deepLinkSessionIdState by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        val appContainer = (application as PingoApplication).container

        setContent {
            val appPrefs by appContainer.pingRepository.appPreferencesFlow
                .collectAsStateWithLifecycle(initialValue = AppPreferences())

            var hasNotificationPermission by remember {
                mutableStateOf(appContainer.notificationHelper.hasNotificationPermission())
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                hasNotificationPermission = granted || appContainer.notificationHelper.hasNotificationPermission()
            }

            val requestNotificationPermission: () -> Unit = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            val pingViewModel: PingViewModel = viewModel(
                factory = PingViewModel.Factory(applicationContext, appContainer.pingRepository)
            )
            val historyViewModel: HistoryViewModel = viewModel(
                factory = HistoryViewModel.Factory(appContainer.pingRepository)
            )
            val networkViewModel: NetworkViewModel = viewModel(
                factory = NetworkViewModel.Factory(applicationContext, appContainer.pingRepository)
            )
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.Factory(applicationContext, appContainer.pingRepository)
            )

            PingoTheme(
                themeMode = appPrefs.themeMode,
                dynamicColor = appPrefs.dynamicColor
            ) {
                PingoAppRoot(
                    pingViewModel = pingViewModel,
                    historyViewModel = historyViewModel,
                    networkViewModel = networkViewModel,
                    settingsViewModel = settingsViewModel,
                    hasNotificationPermission = hasNotificationPermission,
                    onRequestNotificationPermission = requestNotificationPermission,
                    pendingDeepLinkSessionId = deepLinkSessionIdState,
                    onDeepLinkConsumed = { deepLinkSessionIdState = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val sessionId = intent?.getLongExtra(NotificationHelper.EXTRA_OPEN_SESSION_ID, -1L) ?: -1L
        if (sessionId > 0L) {
            deepLinkSessionIdState = sessionId
        }
    }
}
