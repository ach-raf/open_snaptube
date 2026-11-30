package com.open.snaptube.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.open.snaptube.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

data class DownloadSettings(
    /** folder under the public Downloads dir files are published to (may contain / subfolders) */
    val downloadFolder: String,
    /** best|1080|720|480 */
    val videoQuality: String,
    /** m4a|mp3|opus */
    val audioFormat: String,
    /** best|320|192|128 (kbit/s) */
    val audioBitrate: String,
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val DOWNLOAD_FOLDER = stringPreferencesKey("download_folder")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val AUDIO_FORMAT = stringPreferencesKey("audio_format")
        val AUDIO_BITRATE = stringPreferencesKey("audio_bitrate")
        val AUTO_UPDATE = booleanPreferencesKey("auto_update")
        val LAST_UPDATE_CHECK = longPreferencesKey("last_update_check")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    companion object {
        const val DEFAULT_DOWNLOAD_FOLDER = "OpenSnaptube"

        /** Characters allowed in a download folder segment (plus the / separator). */
        private val FOLDER_ALLOWED = Regex("[^A-Za-z0-9 _.()&+-]")

        /**
         * Single source of truth for user-typed download folders. Normalizes to a relative
         * path under Downloads: trims, strips illegal filename characters, drops empty and
         * "." / ".." segments (path traversal), collapses separators. Returns "" when nothing
         * valid remains — callers treat that as invalid input, never publish to it.
         */
        fun sanitizeDownloadFolder(raw: String): String =
            raw.split('/', '\\')
                .map { seg -> FOLDER_ALLOWED.replace(seg.trim(), "") }
                .filter { it.isNotEmpty() && it != "." && it != ".." }
                .joinToString("/")
                .take(120)

        const val DEFAULT_VIDEO_QUALITY = "best"
        const val DEFAULT_AUDIO_FORMAT = "m4a"
        const val DEFAULT_AUDIO_BITRATE = "best"
    }

    val settings: Flow<DownloadSettings> = context.settingsDataStore.data.map { p ->
        DownloadSettings(
            downloadFolder = p[Keys.DOWNLOAD_FOLDER] ?: DEFAULT_DOWNLOAD_FOLDER,
            videoQuality = p[Keys.VIDEO_QUALITY] ?: DEFAULT_VIDEO_QUALITY,
            audioFormat = p[Keys.AUDIO_FORMAT] ?: DEFAULT_AUDIO_FORMAT,
            audioBitrate = p[Keys.AUDIO_BITRATE] ?: DEFAULT_AUDIO_BITRATE,
        )
    }

    suspend fun current(): DownloadSettings = settings.first()

    /** Stores the folder sanitized — every reader can trust it to be a valid relative path. */
    suspend fun setDownloadFolder(raw: String) {
        val folder = sanitizeDownloadFolder(raw).ifBlank { DEFAULT_DOWNLOAD_FOLDER }
        context.settingsDataStore.edit { it[Keys.DOWNLOAD_FOLDER] = folder }
        android.util.Log.i("SettingsStore", "download folder set to '$folder'")
    }

    suspend fun setVideoQuality(quality: String) {
        context.settingsDataStore.edit { it[Keys.VIDEO_QUALITY] = quality }
    }

    suspend fun setAudioFormat(format: String) {
        context.settingsDataStore.edit { it[Keys.AUDIO_FORMAT] = format }
    }

    suspend fun setAudioBitrate(bitrate: String) {
        context.settingsDataStore.edit { it[Keys.AUDIO_BITRATE] = bitrate }
    }

    // ---- appearance ----

    /** Light is the default for new installs (v5 redesign default; user can pick Dark/System). */
    val themeMode: Flow<ThemeMode> = context.settingsDataStore.data.map { p ->
        ThemeMode.fromStored(p[Keys.THEME_MODE])
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.stored }
    }

    // ---- engine update prefs ----

    /** Daily yt-dlp auto-update on app start; user can switch it off in Settings. Default on. */
    val autoUpdate: Flow<Boolean> = context.settingsDataStore.data.map { it[Keys.AUTO_UPDATE] ?: true }

    val lastUpdateCheck: Flow<Long> = context.settingsDataStore.data.map { it[Keys.LAST_UPDATE_CHECK] ?: 0L }

    suspend fun setAutoUpdate(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_UPDATE] = enabled }
    }

    suspend fun setLastUpdateCheck(timestamp: Long) {
        context.settingsDataStore.edit { it[Keys.LAST_UPDATE_CHECK] = timestamp }
    }
}
