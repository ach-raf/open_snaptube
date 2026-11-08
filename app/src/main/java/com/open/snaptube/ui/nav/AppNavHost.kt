package com.open.snaptube.ui.nav

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.open.snaptube.ui.cookies.CookiesScreen
import com.open.snaptube.ui.downloads.DownloadsScreen
import com.open.snaptube.ui.home.HomeScreen
import com.open.snaptube.ui.settings.SettingsScreen

/** Main app: bottom bar + NavHost. Add a tab = argument-less route + BarItem + composable. */
@Composable
fun AppNavHost() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination

    Scaffold(
        bottomBar = {
            NavigationBar {
                BarItem(nav, HomeRoute, "Home", Icons.Filled.Home,
                    selected = destination?.hasRoute<HomeRoute>() == true)
                BarItem(nav, DownloadsRoute, "Downloads", Icons.Filled.Download,
                    selected = destination?.hasRoute<DownloadsRoute>() == true)
                BarItem(nav, CookiesRoute, "Cookies", Icons.Filled.Cookie,
                    selected = destination?.hasRoute<CookiesRoute>() == true)
                BarItem(nav, SettingsRoute, "Settings", Icons.Filled.Settings,
                    selected = destination?.hasRoute<SettingsRoute>() == true)
            }
        },
    ) { padding ->
        NavHost(navController = nav, startDestination = HomeRoute, modifier = Modifier.padding(padding)) {
            composable<HomeRoute> { HomeScreen() }
            composable<DownloadsRoute> { DownloadsScreen() }
            composable<CookiesRoute> { CookiesScreen() }
            composable<SettingsRoute> { SettingsScreen() }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BarItem(
    nav: NavHostController, route: Any, label: String, icon: ImageVector, selected: Boolean
) {
    NavigationBarItem(
        selected = selected,
        onClick = { nav.navigateTab(route) },
        icon = { Icon(icon, null) },
        label = { Text(label) },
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
