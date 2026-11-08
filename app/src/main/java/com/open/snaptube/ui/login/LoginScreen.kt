package com.open.snaptube.ui.login

import android.graphics.Color
import android.net.Uri
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.open.snaptube.R
import com.open.snaptube.ui.components.PrimaryButton
import com.open.snaptube.ui.components.ScreenHeader
import com.open.snaptube.ui.theme.DepthTheme
import com.open.snaptube.ui.theme.Spacing

private const val TAG = "LoginScreen"

/**
 * In-app cookie login (ported from YTDLnis, GPL-3.0): opens [url] in a WebView, the user logs
 * in, and "Save cookies" harvests the WebView's cookies into the cookies table — from there
 * they land in the merged cookies.txt passed to yt-dlp. YouTube gets the YTDLnis trick of
 * reloading robots.txt before harvesting so the refreshed cookies last longer.
 */
@Composable
fun LoginScreen(
    url: String,
    onBack: () -> Unit,
    viewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory),
) {
    val context = LocalContext.current
    var progress by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var pendingUrl by remember { mutableStateOf<String?>(null) } // youtube: harvest after robots.txt reload
    val dark = isSystemInDarkTheme()

    val harvest: (String) -> Unit = { pageUrl ->
        Log.i(TAG, "harvesting cookies for $pageUrl")
        viewModel.saveCookies(pageUrl) { saved ->
            saving = false
            if (saved) {
                Toast.makeText(context, context.getString(R.string.login_saved_toast), Toast.LENGTH_SHORT).show()
                onBack()
            } else {
                Toast.makeText(context, context.getString(R.string.login_no_cookies_toast), Toast.LENGTH_SHORT).show()
            }
        }
    }

    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.safeBrowsingEnabled = true
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val allowed = request.url.scheme == "http" || request.url.scheme == "https"
                    if (!allowed) Log.w(TAG, "blocked non-http navigation: ${request.url}")
                    return !allowed
                }

                override fun onPageFinished(view: WebView, finishedUrl: String) {
                    CookieManager.getInstance().flush()
                    val target = pendingUrl
                    if (target != null && finishedUrl.contains("robots.txt")) {
                        pendingUrl = null
                        harvest(target)
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progress = newProgress
                }
            }
            loadUrl(url)
        }
    }

    val requestSave: () -> Unit = {
        saving = true
        val host = Uri.parse(url).host ?: ""
        if (host.endsWith("youtube.com")) {
            Log.i(TAG, "youtube login: reloading robots.txt before harvesting")
            pendingUrl = url
            webView.loadUrl("https://www.youtube.com/robots.txt")
        } else {
            harvest(url)
        }
    }

    DisposableEffect(webView) {
        onDispose { webView.destroy() }
    }

    BackHandler {
        if (webView.canGoBack()) webView.goBack() else onBack()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = Uri.parse(url).host ?: url,
            subtitle = stringResource(R.string.login_subtitle),
            onBack = onBack,
        )
        // thin accent progress line under the header while the page loads
        if (progress in 1..99) {
            Box(Modifier.padding(horizontal = Spacing.lg)) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = DepthTheme.colors.accent,
                    trackColor = DepthTheme.colors.inset,
                )
            }
        }
        Box(Modifier.weight(1f)) {
            AndroidView(
                factory = { webView },
                // match the page-area background to the theme so a dark session doesn't flash white
                update = { view ->
                    view.setBackgroundColor(if (dark) Color.parseColor("#15171F") else Color.WHITE)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        // the one action of this screen, pinned where the thumb rests
        Box(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md).navigationBarsPadding()) {
            PrimaryButton(
                text = stringResource(if (saving) R.string.login_saving else R.string.login_save_cookies),
                onClick = requestSave,
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
