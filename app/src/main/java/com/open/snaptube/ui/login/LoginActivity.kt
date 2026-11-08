package com.open.snaptube.ui.login

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.ViewModelProvider
import com.open.snaptube.R

/**
 * In-app cookie login (ported from YTDLnis' WebViewActivity, GPL-3.0): opens a URL in a WebView,
 * the user logs in, "Save cookies" harvests the WebView's cookies into the cookies table.
 *
 * Deliberately a plain-View Activity, NOT a Compose AndroidView: the Compose-hosted WebView
 * rendered Instagram's login as a blank page (DOM loaded, but 100vh resolved to 0px so the
 * full-height root was clipped). A View-hierarchy WebView with MATCH_PARENT params — the
 * YTDLnis setup — renders it correctly. Don't move this back into Compose.
 */
class LoginActivity : ComponentActivity() {

    private lateinit var webView: WebView
    private lateinit var saveButton: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var url: String
    private var pendingUrl: String? = null // youtube: harvest after robots.txt reload
    private val viewModel by lazy { ViewModelProvider(this, LoginViewModel.Factory)[LoginViewModel::class.java] }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        url = intent.getStringExtra(EXTRA_URL) ?: run { finish(); return }
        val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val bg = if (dark) Color.parseColor("#15171F") else Color.parseColor("#E8EDF4")
        val fg = if (dark) Color.WHITE else Color.parseColor("#151821")

        webView = WebView(this)
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        saveButton = Button(this).apply {
            text = getString(R.string.login_save_cookies)
            setOnClickListener { requestSave() }
        }
        setContentView(buildLayout(bg, fg))
        setUpWebView()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })
        webView.loadUrl(url)
    }

    private fun buildLayout(bg: Int, fg: Int): View {
        val back = ImageButton(this).apply {
            setImageResource(R.drawable.ic_arrow_back)
            setColorFilter(fg)
            setBackgroundColor(Color.TRANSPARENT)
            contentDescription = getString(R.string.back)
            setOnClickListener { finish() }
        }
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(context).apply {
                text = Uri.parse(url).host ?: url
                setTextColor(fg)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                typeface = Typeface.DEFAULT_BOLD
            })
            addView(TextView(context).apply {
                text = getString(R.string.login_subtitle)
                setTextColor(fg)
                alpha = 0.7f
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            })
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(8), dp(16), dp(8))
            addView(back, LinearLayout.LayoutParams(dp(48), dp(48)))
            addView(titles, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(8) })
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            addView(header, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(progressBar, LinearLayout.LayoutParams(MATCH_PARENT, dp(3)))
            addView(webView, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(saveButton, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                setMargins(dp(16), dp(8), dp(16), dp(8))
            })
            // targetSdk 35+ is edge-to-edge: keep header/button out of the system bars and IME
            setOnApplyWindowInsetsListener { v, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }
    }

    private fun setUpWebView() {
        webView.settings.run {
            javaScriptEnabled = true
            javaScriptCanOpenWindowsAutomatically = true
            domStorageEnabled = true
            safeBrowsingEnabled = true
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
        webView.webViewClient = object : WebViewClient() {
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
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progressBar.progress = newProgress
                progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.INVISIBLE
            }
        }
    }

    private fun requestSave() {
        setSaving(true)
        val host = Uri.parse(url).host ?: ""
        if (host.endsWith("youtube.com")) {
            Log.i(TAG, "youtube login: reloading robots.txt before harvesting")
            pendingUrl = url
            webView.loadUrl("https://www.youtube.com/robots.txt")
        } else {
            harvest(url)
        }
    }

    private fun harvest(pageUrl: String) {
        Log.i(TAG, "harvesting cookies for $pageUrl")
        viewModel.saveCookies(pageUrl) { saved ->
            setSaving(false)
            if (saved) {
                Toast.makeText(this, R.string.login_saved_toast, Toast.LENGTH_SHORT).show()
                finish()
            } else {
                Toast.makeText(this, R.string.login_no_cookies_toast, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setSaving(saving: Boolean) {
        saveButton.isEnabled = !saving
        saveButton.text = getString(if (saving) R.string.login_saving else R.string.login_save_cookies)
    }

    override fun onDestroy() {
        if (::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    companion object {
        private const val TAG = "LoginActivity"
        private const val EXTRA_URL = "url"

        fun intent(context: Context, url: String): Intent =
            Intent(context, LoginActivity::class.java).putExtra(EXTRA_URL, url)
    }
}
