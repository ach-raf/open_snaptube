package com.open.snaptube.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.open.snaptube.OpensnaptubeApp
import com.open.snaptube.data.prefs.DownloadSettings
import com.open.snaptube.engine.RuntimeManager
import com.open.snaptube.engine.RuntimeManager.UpdateStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: DownloadSettings? = null,
    val ytdlpVersion: String? = null,
    val engineReady: Boolean = RuntimeManager.initialized,
    val engineError: String? = null,
    val updateMessage: String? = null,
    val updating: Boolean = false,
)

class SettingsViewModel(private val app: OpensnaptubeApp) : ViewModel() {
    private val container = app.container

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val settings = container.settingsStore.current()
            _state.update {
                it.copy(
                    settings = settings,
                    ytdlpVersion = RuntimeManager.version(app) ?: "bundled",
                    engineReady = RuntimeManager.initialized,
                    engineError = RuntimeManager.initError?.message,
                )
            }
        }
    }

    fun setDownloadPath(path: String) = viewModelScope.launch(Dispatchers.IO) {
        container.settingsStore.setDownloadPath(path.trim())
        refreshSettings()
    }

    fun setVideoQuality(q: String) = viewModelScope.launch(Dispatchers.IO) {
        container.settingsStore.setVideoQuality(q); refreshSettings()
    }

    fun setAudioFormat(f: String) = viewModelScope.launch(Dispatchers.IO) {
        container.settingsStore.setAudioFormat(f); refreshSettings()
    }

    fun setAudioBitrate(b: String) = viewModelScope.launch(Dispatchers.IO) {
        container.settingsStore.setAudioBitrate(b); refreshSettings()
    }

    private suspend fun refreshSettings() {
        val settings = container.settingsStore.current()
        _state.update { it.copy(settings = settings) }
    }

    fun updateYtDlp() {
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(updating = true, updateMessage = null) }
            try {
                val result = RuntimeManager.updateYTDL(app)
                _state.update {
                    it.copy(
                        updating = false,
                        updateMessage = when (result) {
                            UpdateStatus.DONE -> "yt-dlp updated"
                            UpdateStatus.ALREADY_UP_TO_DATE -> "yt-dlp already up to date"
                            null -> "update finished"
                        },
                        ytdlpVersion = RuntimeManager.version(app),
                    )
                }
            } catch (e: Exception) {
                android.util.Log.e(TAG, "yt-dlp update failed", e)
                _state.update {
                    it.copy(updating = false, updateMessage = "update failed: ${e.message ?: e}")
                }
            }
        }
    }

    fun openAllFilesAccessSettings() {
        val intent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(intent) }
            .onFailure { android.util.Log.w(TAG, "cannot open all-files-access settings", it) }
    }

    fun allFilesGranted(): Boolean =
        android.os.Environment.isExternalStorageManager()

    companion object {
        private const val TAG = "SettingsViewModel"

        val Factory = viewModelFactory {
            initializer {
                SettingsViewModel(this[APPLICATION_KEY] as OpensnaptubeApp)
            }
        }
    }
}
