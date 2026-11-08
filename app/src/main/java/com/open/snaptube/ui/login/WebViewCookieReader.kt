package com.open.snaptube.ui.login

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.util.Log
import android.webkit.CookieManager
import java.io.File

/** One cookie row from the WebView's Chromium cookie database. */
data class WebViewCookie(
    val hostKey: String,
    val path: String,
    val secure: Boolean,
    val expiresUtcMicros: Long, // WebKit time: µs since 1601-01-01 UTC; 0 = session cookie
    val name: String,
    val value: String,
)

/**
 * Harvests the app WebView's cookies by reading the Chromium "Cookies" SQLite database
 * directly — unlike CookieManager.getCookie() this includes HttpOnly cookies and the full
 * attributes (expiry, secure flag, domain vs host-only). Ported from YTDLnis (GPL-3.0).
 */
object WebViewCookieReader {

    private const val TAG = "WebViewCookieReader"

    // Chromium persists cookies asynchronously: flush() only schedules the commit, and "Save
    // cookies" can fire <1s after the page finished loading, so a single DB read races the
    // write. Poll a few times before giving up. Must be called off the main thread.
    private const val READ_ATTEMPTS = 5
    private const val RETRY_DELAY_MS = 300L

    /** Flushes pending in-memory WebView cookies to disk, then reads rows matching [pageUrl]'s host. */
    fun read(context: Context, pageUrl: String): List<WebViewCookie> {
        CookieManager.getInstance().flush()
        val host = Uri.parse(pageUrl).host
        if (host == null) {
            Log.w(TAG, "cannot harvest cookies: no host in '$pageUrl'")
            return emptyList()
        }
        val bareHost = host.removePrefix("www.")
        val dbFile = File(context.applicationInfo.dataDir).walkTopDown()
            .firstOrNull { it.name == "Cookies" }
        if (dbFile == null) {
            Log.w(TAG, "WebView cookie database not found under ${context.applicationInfo.dataDir}")
            return emptyList()
        }
        var rows = emptyList<WebViewCookie>()
        for (attempt in 1..READ_ATTEMPTS) {
            rows = readRows(dbFile, host, bareHost)
            if (rows.isNotEmpty()) break
            if (attempt < READ_ATTEMPTS) {
                Log.d(TAG, "cookie db empty (attempt $attempt/$READ_ATTEMPTS) — async flush may still be writing, retrying in ${RETRY_DELAY_MS}ms")
                Thread.sleep(RETRY_DELAY_MS)
            }
        }
        if (rows.isEmpty()) {
            Log.w(TAG, "no cookies found for '$host' after $READ_ATTEMPTS read attempts")
        }
        return rows
    }

    private fun readRows(dbFile: File, host: String, bareHost: String): List<WebViewCookie> {
        return try {
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                db.rawQuery(
                    "SELECT host_key, expires_utc, path, name, value, is_secure FROM cookies " +
                            "WHERE host_key LIKE ? OR host_key LIKE ?",
                    arrayOf("%$host", "%$bareHost"),
                ).use { cursor ->
                    val rows = mutableListOf<WebViewCookie>()
                    while (cursor.moveToNext()) {
                        rows.add(
                            WebViewCookie(
                                hostKey = cursor.getString(0) ?: "",
                                expiresUtcMicros = cursor.getLong(1),
                                path = cursor.getString(2) ?: "/",
                                name = cursor.getString(3) ?: "",
                                value = cursor.getString(4) ?: "",
                                secure = cursor.getInt(5) == 1,
                            )
                        )
                    }
                    Log.i(TAG, "harvested ${rows.size} cookie(s) for '$host' from ${dbFile.path}")
                    rows
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "failed reading WebView cookie database for host '$host'", e)
            emptyList()
        }
    }
}
