package com.open.snaptube.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.map
import com.open.snaptube.OpensnaptubeApp
import com.open.snaptube.R
import com.open.snaptube.ui.cookies.CookiesScreen
import com.open.snaptube.ui.downloads.DownloadsScreen
import com.open.snaptube.ui.home.HomeScreen
import com.open.snaptube.ui.login.LoginActivity
import com.open.snaptube.ui.settings.SettingsScreen
import com.open.snaptube.ui.theme.DepthTheme
import com.open.snaptube.ui.theme.Spacing

private data class BarItemSpec(
    val route: Any,
    val labelRes: Int,
    val icon: ImageVector,
)

private val barItems = listOf(
    BarItemSpec(HomeRoute, R.string.tab_home, Icons.Filled.Home),
    BarItemSpec(DownloadsRoute, R.string.tab_downloads, Icons.Filled.Download),
    BarItemSpec(CookiesRoute, R.string.tab_cookies, Icons.Filled.Cookie),
    BarItemSpec(SettingsRoute, R.string.tab_settings, Icons.Filled.Settings),
)

/** Main app: bottom bar + NavHost. Add a tab = argument-less route + BarItemSpec + composable. */
@Composable
fun AppNavHost() {
    val nav = rememberNavController()
    // jump to Home when something is shared while the user is on another tab; Home's
    // ViewModel then picks the URL up from the same StateFlow (keyed on the event seq)
    val container = (LocalContext.current.applicationContext as OpensnaptubeApp).container
    val shared by container.sharedUrls.collectAsStateWithLifecycle()
    LaunchedEffect(shared?.seq) {
        if (shared != null) nav.navigateTab(HomeRoute)
    }
    // Downloads tab badge: live count of queued+active downloads
    val activeCount by container.downloadsRepository.downloads
        .map { list -> list.count { it.status == com.open.snaptube.domain.model.DownloadStatus.ACTIVE || it.status == com.open.snaptube.domain.model.DownloadStatus.QUEUED } }
        .collectAsStateWithLifecycle(initialValue = 0)

    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    // sub-screens like the cookie login render full-screen without the bottom bar
    val isTabDestination = destination?.hasRoute<HomeRoute>() == true ||
            destination?.hasRoute<DownloadsRoute>() == true ||
            destination?.hasRoute<CookiesRoute>() == true ||
            destination?.hasRoute<SettingsRoute>() == true

    Scaffold(
        containerColor = DepthTheme.colors.bg,
        bottomBar = {
            if (isTabDestination) {
                Column {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(DepthTheme.colors.hairline),
                    )
                    NavigationBar(
                        containerColor = DepthTheme.colors.bg,
                        tonalElevation = 0.dp,
                    ) {
                        barItems.forEach { item ->
                            val badge = if (item.route::class == DownloadsRoute::class) activeCount else 0
                            BarItem(
                                nav = nav,
                                spec = item,
                                selected = destination?.let { it.hasRoute(item.route::class) } == true,
                                badgeCount = badge,
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(navController = nav, startDestination = HomeRoute, modifier = Modifier.padding(padding)) {
            composable<HomeRoute> {
                HomeScreen(
                    onOpenDownloads = { nav.navigateTab(DownloadsRoute) },
                    onOpenAccounts = { nav.navigateTab(CookiesRoute) },
                )
            }
            composable<DownloadsRoute> { DownloadsScreen() }
            composable<CookiesRoute> {
                val context = LocalContext.current
                CookiesScreen(onOpenLogin = { context.startActivity(LoginActivity.intent(context, it)) })
            }
            composable<SettingsRoute> { SettingsScreen() }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BarItem(
    nav: NavHostController,
    spec: BarItemSpec,
    selected: Boolean,
    badgeCount: Int = 0,
) {
    NavigationBarItem(
        selected = selected,
        onClick = { nav.navigateTab(spec.route) },
        icon = {
            if (badgeCount > 0) {
                BadgedBox(badge = { Badge { Text("$badgeCount") } }) {
                    Icon(spec.icon, contentDescription = null)
                }
            } else {
                Icon(spec.icon, contentDescription = null)
            }
        },
        label = { Text(stringResource(spec.labelRes)) },
    )
}

/** Bottom-bar navigation: one copy of each tab, state restored when coming back. */
fun NavHostController.navigateTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
