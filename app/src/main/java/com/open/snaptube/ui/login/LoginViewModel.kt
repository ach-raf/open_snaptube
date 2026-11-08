package com.open.snaptube.ui.login

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.open.snaptube.OpensnaptubeApp
import com.open.snaptube.util.NetscapeCookieCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LoginViewModel(private val app: OpensnaptubeApp) : ViewModel() {
    private val cookiesRepository = app.container.cookiesRepository

    /**
     * Reads the WebView's cookies for [pageUrl] (DB polling happens off the main thread here),
     * converts them to Netscape lines and stores them (one row per host, refreshed + re-enabled
     * on re-login). [onResult] runs on Main: true = saved, false = nothing found.
     */
    fun saveCookies(pageUrl: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val cookies = WebViewCookieReader.read(app.applicationContext, pageUrl)
            val host = Uri.parse(pageUrl).host ?: pageUrl
            if (cookies.isEmpty()) {
                Log.w(TAG, "no cookies harvested for '$pageUrl' — user probably not logged in yet")
                withContext(Dispatchers.Main) { onResult(false) }
                return@launch
            }
            val lines = cookies.map {
                NetscapeCookieCodec.toNetscapeLine(
                    hostKey = it.hostKey,
                    path = it.path,
                    secure = it.secure,
                    expiresUnix = NetscapeCookieCodec.chromiumExpiresToUnixEpoch(it.expiresUtcMicros),
                    name = it.name,
                    value = it.value,
                )
            }
            cookiesRepository.saveLoginCookies(host, lines.joinToString("\n"), description())
            Log.i(TAG, "saved ${cookies.size} cookie(s) for '$host'")
            withContext(Dispatchers.Main) { onResult(true) }
        }
    }

    private fun description(): String =
        "WebView login " + SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

    companion object {
        private const val TAG = "LoginViewModel"

        val Factory = viewModelFactory {
            initializer {
                LoginViewModel(this[APPLICATION_KEY] as OpensnaptubeApp)
            }
        }
    }
}
