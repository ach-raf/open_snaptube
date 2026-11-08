package com.open.snaptube.ui.nav

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.open.snaptube.R
import com.open.snaptube.OpensnaptubeApp
import com.open.snaptube.data.prefs.Session
import com.open.snaptube.ui.components.TodoScreen
import com.open.snaptube.ui.items.ItemsScreen

/** Logged-in app: bottom bar + NavHost. Add a tab = argument-less route + BarItem + composable. */
@Composable
fun AppNavHost(session: Session) {
    val nav = rememberNavController()
    val container = (LocalContext.current.applicationContext as OpensnaptubeApp).container
    val pending by container.syncRepository.observePendingCount().collectAsStateWithLifecycle(0)
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination

    Scaffold(
        bottomBar = {
            NavigationBar {
                BarItem(nav, ItemsRoute, stringResource(R.string.nav_items), Icons.AutoMirrored.Filled.List,
                    selected = destination?.hasRoute<ItemsRoute>() == true)
                NavigationBarItem(
                    selected = destination?.hasRoute<UploadsRoute>() == true,
                    onClick = { nav.navigateTab(UploadsRoute) },
                    icon = {
                        BadgedBox(badge = { if (pending > 0) Badge { Text("$pending") } }) {
                            Icon(Icons.Filled.SwapVert, null)
                        }
                    },
                    label = { Text(stringResource(R.string.nav_uploads)) },
                )
            }
        },
    ) { padding ->
        NavHost(navController = nav, startDestination = ItemsRoute, modifier = Modifier.padding(padding)) {
            composable<ItemsRoute> { ItemsScreen(userName = session.userName, onOpenItem = { nav.navigate(ItemRoute(it)) }) }
            composable<ItemRoute> {
                val route = it.toRoute<ItemRoute>()
                TodoScreen(title = route.itemId, spec = "docs/TASKS.md", onBack = { nav.popBackStack() })
            }
            composable<UploadsRoute> { TodoScreen(title = stringResource(R.string.nav_uploads), spec = "docs/TASKS.md") }
        }
    }
}

@Composable
private fun RowScope.BarItem(nav: NavHostController, route: Any, label: String, icon: ImageVector, selected: Boolean) {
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
