package com.open.snaptube.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

data class DownloadSettings(
    /** absolute directory downloads are written to */
    val downloadPath: String,
    /** best|1080|720|480 */
    val videoQuality: String,
    /** m4a|mp3|opus */
    val audioFormat: String,
    /** best|320|192|128 (kbit/s) */
    val audioBitrate: String,
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val DOWNLOAD_PATH = stringPreferencesKey("download_path")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val AUDIO_FORMAT = stringPreferencesKey("audio_format")
        val AUDIO_BITRATE = stringPreferencesKey("audio_bitrate")
    }

    companion object {
        const val DEFAULT_DOWNLOAD_PATH = "/storage/emulated/0/Download/OpenSnaptube"
        const val DEFAULT_VIDEO_QUALITY = "best"
        const val DEFAULT_AUDIO_FORMAT = "m4a"
        const val DEFAULT_AUDIO_BITRATE = "best"
    }

    val settings: Flow<DownloadSettings> = context.settingsDataStore.data.map { p ->
        DownloadSettings(
            downloadPath = p[Keys.DOWNLOAD_PATH] ?: DEFAULT_DOWNLOAD_PATH,
            videoQuality = p[Keys.VIDEO_QUALITY] ?: DEFAULT_VIDEO_QUALITY,
            audioFormat = p[Keys.AUDIO_FORMAT] ?: DEFAULT_AUDIO_FORMAT,
            audioBitrate = p[Keys.AUDIO_BITRATE] ?: DEFAULT_AUDIO_BITRATE,
        )
    }

    suspend fun current(): DownloadSettings = settings.first()

    suspend fun setDownloadPath(path: String) {
        context.settingsDataStore.edit { it[Keys.DOWNLOAD_PATH] = path }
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
}
