package com.open.snaptube.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.open.snaptube.OpensnaptubeApp
import com.open.snaptube.ui.components.AppBottomBar
import com.open.snaptube.ui.components.AppSnackbarHost
import com.open.snaptube.ui.components.UiMessenger
import com.open.snaptube.ui.downloads.DownloadsScreen
import com.open.snaptube.ui.downloads.GalleryFilesScreen
import com.open.snaptube.ui.home.HomeScreen
import com.open.snaptube.ui.login.LoginActivity
import com.open.snaptube.ui.login.LoginIntroScreen
import com.open.snaptube.ui.settings.SettingsScreen
import com.open.snaptube.ui.theme.Tokens

private const val TAB_HOME = 0
private const val TAB_DOWNLOADS = 1

/**
 * Main app: 2-tab bottom bar (Home, Downloads) + pushed full-screen pages (Settings, Login),
 * per the v5 redesign. The bar hides while the keyboard is up so the Home dock reaches the IME.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AppNavHost() {
    val nav = rememberNavController()
    // jump to Home when something is shared while the user is elsewhere; Home's ViewModel
    // picks the URL up from the same StateFlow (keyed on the event seq)
    val container = (LocalContext.current.applicationContext as OpensnaptubeApp).container
    val messenger = container.messenger
    val shared by container.sharedUrls.collectAsStateWithLifecycle()
    LaunchedEffect(shared?.seq) {
        if (shared != null) nav.navigateTab(HomeRoute)
    }

    // The app's ONE "Removed | Undo" bar visual. The undo window itself lives in the
    // messenger singleton (commit timer on the app scope), so this effect only renders:
    // re-composition (tab switch, rotation) re-shows it and the commit never depends on it.
    val pendingRemove by messenger.pendingRemove.collectAsStateWithLifecycle()
    LaunchedEffect(pendingRemove) {
        if (pendingRemove == null) {
            messenger.hostState.currentSnackbarData?.dismiss()
        } else if (messenger.awaitUndoBar() == SnackbarResult.ActionPerformed) {
            messenger.undo()
        }
    }

    // No Scaffold bottom bar: each tab screen owns its bottom bar (content -> dock -> bar),
    // so the bar is ALWAYS visible and the keyboard lifts dock + bar together via imePadding.
    Box(modifier = Modifier.fillMaxSize().background(Tokens.t.bg)) {
        NavHost(navController = nav, startDestination = HomeRoute) {
            composable<HomeRoute> {
                HomeScreen(
                    messenger = messenger,
                    onOpenHome = { nav.navigateTab(HomeRoute) },
                    onOpenDownloads = { nav.navigateTab(DownloadsRoute) },
                    onOpenSettings = { nav.navigate(SettingsRoute) },
                    onOpenLogin = { site -> nav.navigate(LoginRoute(site)) },
                )
            }
            composable<DownloadsRoute> {
                DownloadsScreen(
                    messenger = messenger,
                    onOpenHome = { nav.navigateTab(HomeRoute) },
                    onOpenLogin = { site -> nav.navigate(LoginRoute(site)) },
                    onOpenGalleryFiles = { id -> nav.navigate(GalleryFilesRoute(id)) },
                )
            }
            composable<GalleryFilesRoute> { backStackEntry ->
                val route = backStackEntry.toRoute<GalleryFilesRoute>()
                GalleryFilesScreen(
                    downloadId = route.downloadId,
                    onBack = { nav.popBackStack() },
                )
            }
            composable<SettingsRoute> {
                SettingsScreen(
                    messenger = messenger,
                    onBack = { nav.popBackStack() },
                    onOpenLogin = { site -> nav.navigate(LoginRoute(site)) },
                )
            }
            composable<LoginRoute> { backStackEntry ->
                val route = backStackEntry.toRoute<LoginRoute>()
                val context = LocalContext.current
                LoginIntroScreen(
                    messenger = messenger,
                    presetSite = route.site,
                    onBack = { nav.popBackStack() },
                    onOpenWebLogin = { url -> context.startActivity(LoginActivity.intent(context, url)) },
                )
            }
        }

        // the single transient-message host (snackbars + toasts + the undo bar), floating
        // above whatever the current screen's bottom chrome is (messenger.bottomOffset)
        AppSnackbarHost(
            hostState = messenger.hostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = messenger.bottomOffset),
        )
    }
}

/** Bottom-bar navigation: one copy of each tab, state restored when coming back. */
fun NavHostController.navigateTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
