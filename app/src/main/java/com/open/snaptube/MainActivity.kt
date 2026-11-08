package com.open.snaptube

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.open.snaptube.data.prefs.Session
import com.open.snaptube.ui.login.LoginScreen
import com.open.snaptube.ui.nav.AppNavHost
import com.open.snaptube.ui.theme.AppColors
import com.open.snaptube.ui.theme.AppTheme
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppTheme { Root(application as OpensnaptubeApp) } }
    }
}

private sealed interface SessionUi {
    data object Loading : SessionUi
    data class Loaded(val session: Session?) : SessionUi
}

/** Logged out → Login. Logged in → main app. Clearing the session anywhere returns here by itself. */
@Composable
private fun Root(app: OpensnaptubeApp) {
    val flow = remember { app.container.sessionStore.session.map { SessionUi.Loaded(it) } }
    val state by flow.collectAsStateWithLifecycle(SessionUi.Loading)
    when (val s = state) {
        SessionUi.Loading -> Box(Modifier.fillMaxSize().background(AppColors.Brand))
        is SessionUi.Loaded -> if (s.session == null) LoginScreen() else AppNavHost(s.session)
    }
}
