package com.example.pingo.presentation.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.pingo.presentation.history.HistoryScreen
import com.example.pingo.presentation.history.HistoryViewModel
import com.example.pingo.presentation.history.SessionDetailScreen
import com.example.pingo.presentation.network.NetworkScreen
import com.example.pingo.presentation.network.NetworkViewModel
import com.example.pingo.presentation.ping.PingScreen
import com.example.pingo.presentation.ping.PingViewModel
import com.example.pingo.presentation.settings.SettingsScreen
import com.example.pingo.presentation.settings.SettingsViewModel

object PingoRoutes {
    const val ROUTE_PING = "ping"
    const val ROUTE_HISTORY = "history"
    const val ROUTE_NETWORK = "network"
    const val ROUTE_SETTINGS = "settings"
    const val ROUTE_SESSION_DETAIL = "session_detail/{sessionId}"

    fun sessionDetail(sessionId: Long): String = "session_detail/$sessionId"
}

private data class BottomNavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val MAIN_TABS = listOf(
    BottomNavTab(
        route = PingoRoutes.ROUTE_PING,
        labelRes = R.string.nav_ping,
        selectedIcon = Icons.Filled.NetworkCheck,
        unselectedIcon = Icons.Outlined.NetworkCheck,
        testTag = "nav_tab_ping"
    ),
    BottomNavTab(
        route = PingoRoutes.ROUTE_HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_tab_history"
    ),
    BottomNavTab(
        route = PingoRoutes.ROUTE_NETWORK,
        labelRes = R.string.nav_network,
        selectedIcon = Icons.Filled.Wifi,
        unselectedIcon = Icons.Outlined.Wifi,
        testTag = "nav_tab_network"
    )
)

/**
 * پوسته ناوبری اصلی پینگو با پشتیبانی واکنش‌گرا:
 * NavigationBar پایین در موبایل و NavigationRail کناری در تبلت و صفحات عریض
 */
@Composable
fun PingoAppRoot(
    pingViewModel: PingViewModel,
    historyViewModel: HistoryViewModel,
    networkViewModel: NetworkViewModel,
    settingsViewModel: SettingsViewModel,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    pendingDeepLinkSessionId: Long?,
    onDeepLinkConsumed: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showMainNav = currentRoute in setOf(
        PingoRoutes.ROUTE_PING,
        PingoRoutes.ROUTE_HISTORY,
        PingoRoutes.ROUTE_NETWORK
    )

    // هدایت خودکار به صفحه جزئیات جلسه در صورت لمس اعلان تکمیل پینگ
    LaunchedEffect(pendingDeepLinkSessionId) {
        if (pendingDeepLinkSessionId != null && pendingDeepLinkSessionId > 0L) {
            navController.navigate(PingoRoutes.sessionDetail(pendingDeepLinkSessionId))
            onDeepLinkConsumed()
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showMainNav && !useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        MAIN_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showMainNav && useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        MAIN_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = PingoRoutes.ROUTE_PING,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(PingoRoutes.ROUTE_PING) {
                        PingScreen(
                            viewModel = pingViewModel,
                            onOpenSettings = { navController.navigate(PingoRoutes.ROUTE_SETTINGS) },
                            onOpenHistory = { navigateToTab(PingoRoutes.ROUTE_HISTORY) },
                            onOpenNetworkTab = { navigateToTab(PingoRoutes.ROUTE_NETWORK) },
                            onRequestNotificationPermissionIfNeeded = {
                                if (!hasNotificationPermission) {
                                    onRequestNotificationPermission()
                                }
                            }
                        )
                    }

                    composable(PingoRoutes.ROUTE_HISTORY) {
                        HistoryScreen(
                            viewModel = historyViewModel,
                            onSessionClick = { sessionId ->
                                navController.navigate(PingoRoutes.sessionDetail(sessionId))
                            }
                        )
                    }

                    composable(PingoRoutes.ROUTE_NETWORK) {
                        NetworkScreen(
                            viewModel = networkViewModel,
                            onPingAddress = { address ->
                                pingViewModel.repingHost(address)
                                navigateToTab(PingoRoutes.ROUTE_PING)
                            },
                            onRequestNotificationPermissionIfNeeded = {
                                if (!hasNotificationPermission) {
                                    onRequestNotificationPermission()
                                }
                            }
                        )
                    }

                    composable(PingoRoutes.ROUTE_SETTINGS) {
                        SettingsScreen(
                            viewModel = settingsViewModel,
                            hasNotificationPermission = hasNotificationPermission,
                            onRequestNotificationPermission = onRequestNotificationPermission,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = PingoRoutes.ROUTE_SESSION_DETAIL,
                        arguments = listOf(navArgument("sessionId") { type = NavType.LongType })
                    ) { entry ->
                        val sessionId = entry.arguments?.getLong("sessionId") ?: return@composable
                        SessionDetailScreen(
                            sessionId = sessionId,
                            viewModel = historyViewModel,
                            onBack = { navController.popBackStack() },
                            onRepingHost = { host ->
                                pingViewModel.repingHost(host)
                                navController.popBackStack()
                                navigateToTab(PingoRoutes.ROUTE_PING)
                            }
                        )
                    }
                }
            }
        }
    }
}
