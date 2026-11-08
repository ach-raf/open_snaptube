package com.open.snaptube

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.open.snaptube.di.SharedUrlEvent
import com.open.snaptube.ui.nav.AppNavHost
import com.open.snaptube.ui.theme.AppTheme
import com.open.snaptube.ui.theme.ThemeMode
import com.open.snaptube.util.extractUrl

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            Log.i("MainActivity", "notification permission granted=$granted")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()
        handleShareIntent(intent)
        setContent {
            val container = (application as OpensnaptubeApp).container
            val themeMode by container.settingsStore.themeMode
                .collectAsStateWithLifecycle(initialValue = ThemeMode.LIGHT)
            // Status/nav bar icon contrast must follow the IN-APP theme (it can diverge from
            // the system setting): dark ink icons in Daylight, white icons in The Deep.
            val darkIcons = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> false
                ThemeMode.LIGHT -> true
            }
            LaunchedEffect(darkIcons) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkIcons)
                        androidx.activity.SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                        )
                    else
                        androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                    navigationBarStyle = if (darkIcons)
                        androidx.activity.SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                        )
                    else
                        androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                )
            }
            AppTheme(mode = themeMode) { AppNavHost() }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            == PackageManager.PERMISSION_GRANTED
        ) return
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShareIntent(intent)
    }

    /**
     * Share-sheet entry: a shared text URL lands here, written into container.sharedUrls
     * (a StateFlow) so Home observes it whether the app was cold or warm.
     */
    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val url = text.extractUrl()
        if (url != null) {
            val container = (application as OpensnaptubeApp).container
            container.sharedUrls.value = SharedUrlEvent(
                seq = System.currentTimeMillis(),
                url = url,
            )
            Log.i("MainActivity", "received shared url: $url")
        } else {
            Log.w("MainActivity", "share intent without a URL: $text")
        }
    }
}
