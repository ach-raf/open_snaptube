package com.open.snaptube.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.open.snaptube.OpensnaptubeApp
import com.open.snaptube.data.prefs.DownloadSettings
import com.open.snaptube.ui.theme.ThemeMode
import com.open.snaptube.ui.components.siteKey
import com.open.snaptube.engine.RuntimeManager
import com.open.snaptube.engine.RuntimeManager.UpdateStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One row of the Settings "Accounts" group: a site key with its sign-in state. */
data class AccountUi(
    val key: String,
    val name: String,
    val signed: Boolean,
)

/** Engine "Check now" outcome — the screen maps it to localized strings (no hardcoded copy). */
enum class EngineUpdateOutcome { UP_TO_DATE, UPDATED, FAILED }

data class SettingsUiState(
    val settings: DownloadSettings? = null,
    val engineReady: Boolean = RuntimeManager.initialized,
    val updateOutcome: EngineUpdateOutcome? = null,
    val updating: Boolean = false,
    val autoUpdate: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    /** stored yt-dlp version (written by `--version` refresh and engine updates) */
    val ytdlpVersion: String = "",
)

class SettingsViewModel(private val app: OpensnaptubeApp) : ViewModel() {
    private val container = app.container

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    /**
     * Accounts group rows: YouTube + Instagram always (the pair people need), plus any other
     * host with saved cookies. Signed = at least one enabled/any cookie row for that host.
     */
    val accounts: StateFlow<List<AccountUi>> = container.cookiesRepository.cookies
        .map { cookies ->
            val byKey = cookies.groupBy { siteKey(it.url) }
            val preset = listOf("youtube", "instagram")
            val keys = preset + byKey.keys.filter { it !in preset }
            keys.map { key ->
                AccountUi(
                    key = key,
                    name = displayName(key),
                    signed = byKey[key].orEmpty().isNotEmpty(),
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun displayName(key: String): String = when (key) {
        "youtube" -> "YouTube"
        "instagram" -> "Instagram"
        "x" -> "X"
        "tiktok" -> "TikTok"
        "reddit" -> "Reddit"
        "vimeo" -> "Vimeo"
        else -> key
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val settings = container.settingsStore.current()
            val version = RuntimeManager.version(app).orEmpty()
            _state.update { it.copy(settings = settings, ytdlpVersion = version) }
        }
        viewModelScope.launch {
            container.settingsStore.autoUpdate.collect { enabled ->
                _state.update { it.copy(autoUpdate = enabled) }
            }
        }
        viewModelScope.launch {
            container.settingsStore.themeMode.collect { mode ->
                _state.update { it.copy(themeMode = mode) }
            }
        }
    }

    fun setAutoUpdate(enabled: Boolean) = viewModelScope.launch(Dispatchers.IO) {
        container.settingsStore.setAutoUpdate(enabled)
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch(Dispatchers.IO) {
        container.settingsStore.setThemeMode(mode)
    }

    /** Persists the sanitized folder and refreshes the row from the single stored value. */
    fun setDownloadFolder(raw: String) = viewModelScope.launch(Dispatchers.IO) {
        container.settingsStore.setDownloadFolder(raw)
        val settings = container.settingsStore.current()
        _state.update { it.copy(settings = settings) }
        android.util.Log.i(TAG, "download folder updated to '${settings.downloadFolder}'")
    }

    /** "Check for updates now" — same engine-update path as before; result surfaces as a message. */
    fun checkForUpdates() {
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(updating = true, updateOutcome = null) }
            try {
                val result = RuntimeManager.updateYTDL(app)
                container.settingsStore.setLastUpdateCheck(System.currentTimeMillis())
                RuntimeManager.refreshStoredVersion(app)
                val version = RuntimeManager.version(app).orEmpty()
                _state.update {
                    it.copy(
                        updating = false,
                        ytdlpVersion = version,
                        updateOutcome = when (result) {
                            UpdateStatus.ALREADY_UP_TO_DATE -> EngineUpdateOutcome.UP_TO_DATE
                            UpdateStatus.DONE -> EngineUpdateOutcome.UPDATED
                            null -> EngineUpdateOutcome.UP_TO_DATE
                        },
                    )
                }
                android.util.Log.i(TAG, "engine update check done: $result")
            } catch (e: Exception) {
                android.util.Log.e(TAG, "yt-dlp update failed", e)
                container.settingsStore.setLastUpdateCheck(System.currentTimeMillis())
                _state.update { it.copy(updating = false, updateOutcome = EngineUpdateOutcome.FAILED) }
            }
        }
    }

    fun consumeUpdateOutcome() {
        _state.update { it.copy(updateOutcome = null) }
    }

    /** Removes every saved cookie row for one site (confirm-gated in the screen). */
    fun removeCookiesForHost(key: String) = viewModelScope.launch(Dispatchers.IO) {
        val doomed = container.cookiesRepository.cookies.first()
        doomed.filter { siteKey(it.url) == key }.forEach { row ->
            container.cookiesRepository.delete(row)
        }
        android.util.Log.i(TAG, "cookies removed for '$key' (${doomed.size} rows scanned)")
    }

    companion object {
        private const val TAG = "SettingsViewModel"

        val Factory = viewModelFactory {
            initializer {
                SettingsViewModel(this[APPLICATION_KEY] as OpensnaptubeApp)
            }
        }
    }
}
