package com.open.snaptube.ui.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import com.open.snaptube.data.local.DownloadItemEntity
import com.open.snaptube.data.prefs.DownloadSettings
import com.open.snaptube.download.CommandBuilder
import com.open.snaptube.download.DownloadScheduler
import com.open.snaptube.download.FriendlyError
import com.open.snaptube.download.LinkMeta
import com.open.snaptube.download.MetadataFetcher
import com.open.snaptube.domain.model.DownloadType
import com.open.snaptube.engine.RuntimeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Link preview lifecycle for the URL in the field. Failure never blocks downloading. */
sealed interface PreviewState {
    data object Idle : PreviewState
    data object Loading : PreviewState
    data class Ready(val meta: LinkMeta) : PreviewState
    data class Failed(val kind: FriendlyError.Kind, val technical: String) : PreviewState
}

data class HomeUiState(
    val url: String = "",
    val type: DownloadType = DownloadType.VIDEO,
    val quality: String = CommandBuilder.VIDEO_QUALITIES.first(),
    val audioFormat: String = CommandBuilder.AUDIO_FORMATS.first(),
    val audioBitrate: String = CommandBuilder.AUDIO_BITRATES.first(),
    val container: String = CommandBuilder.VIDEO_CONTAINERS.first(),
    val engineReady: Boolean = RuntimeManager.initialized,
    val engineError: String? = null,
    /**
     * One-way event counters, NOT sticky flags: the screen shows a toast when they change
     * and remembers the last consumed value across rotation (rememberSaveable). A sticky
     * flag re-fired its toast on every re-composition after rotation — the old
     * "toast comes back" bug. Keep 0 = no event yet.
     */
    val queuedEvent: Long = 0,
    val previewFailEvent: Long = 0,
    val preview: PreviewState = PreviewState.Idle,
    /** heights the current URL offers (from the preview); empty = show the default ladder */
    val availableHeights: List<Int> = emptyList(),
    /**
     * Selected 1-based gallery positions for the current preview (all selected when the
     * preview resolves). Reset together with the type on every URL change.
     */
    val selectedEntries: Set<Int> = emptySet(),
)

class HomeViewModel(private val app: android.app.Application) : ViewModel() {
    private val appContainer = (app as com.open.snaptube.OpensnaptubeApp).container

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    /** Full download list: drives the live hero card, the Up Next queue and the tab badge. */
    val downloads: StateFlow<List<DownloadItemEntity>> = appContainer.downloadsRepository.downloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Site keys with saved cookies ("youtube", "instagram", …) for the Works With list. */
    val signedSites: StateFlow<Set<String>> = appContainer.cookiesRepository.cookies
        .map { list -> list.map { com.open.snaptube.ui.components.siteKey(it.url) }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    /** True when the device has no usable network. Queuing stays enabled — WorkManager waits. */
    private val _offline = MutableStateFlow(false)
    val offline: StateFlow<Boolean> = _offline.asStateFlow()

    private val networkCallback = object : android.net.ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: android.net.Network) {
            _offline.value = false
        }

        override fun onLost(network: android.net.Network) {
            val cm = app.getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
                as android.net.ConnectivityManager
            _offline.value = cm.activeNetwork == null
        }
    }

    init {
        run {
            val cm = app.getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
                as android.net.ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            _offline.value = caps?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) != true
            cm.registerDefaultNetworkCallback(networkCallback)
        }
    }

    override fun onCleared() {
        val cm = app.getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
            as android.net.ConnectivityManager
        runCatching { cm.unregisterNetworkCallback(networkCallback) }
        super.onCleared()
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            // seed the selectors with the saved defaults
            val settings: DownloadSettings = appContainer.settingsStore.current()
            _state.update {
                it.copy(
                    quality = settings.videoQuality,
                    audioFormat = settings.audioFormat,
                    audioBitrate = settings.audioBitrate,
                )
            }
            // wait for (or observe) engine init result
            waitForEngine()
        }
        // a share intent may land any time (cold or warm): observe it instead of polling once.
        // consume = skip events already applied (compare seq); the flow value itself is never
        // nulled, so the nav layer watching the same flow can always see the latest share.
        viewModelScope.launch {
            var consumedSeq = 0L
            appContainer.sharedUrls.filterNotNull().collect { event ->
                if (event.seq == consumedSeq) return@collect
                consumedSeq = event.seq
                val detected = CommandBuilder.detectType(event.url)
                _state.update { it.copy(url = event.url, type = detected) }
                schedulePreview(event.url)
                Log.i(TAG, "consumed shared url (${detected.name}): ${event.url}")
            }
        }
    }

    private suspend fun waitForEngine() {
        while (!RuntimeManager.initialized) {
            val error = RuntimeManager.initError
            if (error != null) {
                _state.update { s -> s.copy(engineError = error.message ?: error.toString()) }
                return
            }
            delay(250)
        }
        _state.update { it.copy(engineReady = true, engineError = null) }
    }

    /** Retry engine init from the Home status-dot sheet. */
    fun retryEngine() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                RuntimeManager.init(app)
            } catch (e: Exception) {
                Log.w(TAG, "engine retry failed", e)
            }
            _state.update {
                it.copy(
                    engineReady = RuntimeManager.initialized,
                    engineError = RuntimeManager.initError?.message,
                )
            }
        }
    }

    /** Cancels a queued/active download; same scheduler path as the Downloads screen. */
    fun cancel(id: Long) = appContainer.appScope.launch(Dispatchers.IO) {
        com.open.snaptube.download.DownloadScheduler.cancel(appContainer.appContext, id)
    }

    /** Re-queues a failed download; same repository+scheduler path as the Downloads screen. */
    fun retry(id: Long) = appContainer.appScope.launch(Dispatchers.IO) {
        appContainer.downloadsRepository.retry(id)
        com.open.snaptube.download.DownloadScheduler.enqueue(appContainer.appContext, id)
    }

    /**
     * Removes a row from the list — row only, files untouched; the same repository mutation
     * the Downloads screen uses. Never a second delete implementation.
     */
    fun remove(id: Long) = appContainer.appScope.launch(Dispatchers.IO) {
        appContainer.downloadsRepository.delete(id)
    }

    fun setUrl(value: String) {
        // type is per-URL: reset to the default so a previously detected IMAGE/GALLERY never
        // leaks into a different URL pasted afterwards; the preview re-resolves it.
        // The gallery selection follows the same per-URL rule.
        _state.update { it.copy(url = value, type = DownloadType.VIDEO, selectedEntries = emptySet()) }
        if (value.isBlank()) _state.update { it.copy(availableHeights = emptyList()) }
        schedulePreview(value)
    }

    private var previewJob: Job? = null
    private var hydrationJob: Job? = null

    /** Re-runs the metadata fetch for the URL already in the field (preview failure card). */
    fun retryPreview() {
        val url = _state.value.url.trim()
        if (url.isBlank()) return
        Log.i(TAG, "preview retry requested")
        schedulePreview(url)
    }

    /** Debounced yt-dlp metadata fetch; a failed preview never blocks downloading. */
    private fun schedulePreview(url: String) {
        previewJob?.cancel()
        hydrationJob?.cancel()
        if (!url.startsWith("http", ignoreCase = true) ||
            CommandBuilder.detectType(url) == DownloadType.IMAGE
        ) {
            _state.update { it.copy(preview = PreviewState.Idle, availableHeights = emptyList(), selectedEntries = emptySet()) }
            return
        }
        previewJob = viewModelScope.launch(Dispatchers.IO) {
            delay(600)                                   // debounce typing
            _state.update { it.copy(preview = PreviewState.Loading) }
            try {
                val cookie = appContainer.cookiesRepository.getCookieFilePathOrNull()
                val meta = RuntimeManager.runKillable { pid -> MetadataFetcher.fetch(url, cookie, pid) }
                Log.i(TAG, "preview ready: ${meta.title} heights=${meta.availableHeights} gallery=${meta.isGallery} entries=${meta.entries.size}")
                _state.update {
                    it.copy(
                        preview = PreviewState.Ready(meta),
                        type = CommandBuilder.resolveAutoType(url, it.type, meta.isGallery, meta.availableHeights.isNotEmpty()),
                        availableHeights = meta.availableHeights,
                        // every gallery item starts selected; the user deselects what they don't want
                        selectedEntries = if (meta.isGallery) meta.entries.map { e -> e.index }.toSet() else emptySet(),
                    )
                }
                scheduleEntryHydration(url)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val f = FriendlyError.classify(e.message ?: e.toString())
                Log.w(TAG, "preview failed: ${f.kind}", e)
                _state.update {
                    it.copy(
                        preview = PreviewState.Failed(f.kind, f.technical),
                        previewFailEvent = it.previewFailEvent + 1,
                        availableHeights = emptyList(),
                        selectedEntries = emptySet(),
                    )
                }
            }
        }
    }

    /**
     * Instagram carousels return null image entries under --flat-playlist, so the preview tiles
     * start thumbnail-less. A second full-dump fetch resolves each entry and fills the tiles in
     * place. Best-effort: on failure the tiles stay placeholders (the download itself is
     * unaffected). Killed together with the preview when the URL changes.
     */
    private fun scheduleEntryHydration(url: String) {
        hydrationJob?.cancel()
        hydrationJob = viewModelScope.launch(Dispatchers.IO) {
            val cookie = appContainer.cookiesRepository.getCookieFilePathOrNull()
            val hydrated = RuntimeManager.runKillable { pid -> MetadataFetcher.fetchEntries(url, cookie, pid) }
                ?: return@launch
            Log.i(TAG, "entry hydration ready: ${hydrated.size} tiles")
            _state.update { s ->
                val ready = s.preview as? PreviewState.Ready ?: return@update s
                if (s.url != url) return@update s   // a newer URL took over the field
                val merged = ready.meta.entries.map { tile ->
                    hydrated.firstOrNull { it.index == tile.index }
                        ?.let { h -> tile.copy(title = h.title ?: tile.title, thumbnail = h.thumbnail ?: tile.thumbnail) }
                        ?: tile
                }
                s.copy(preview = PreviewState.Ready(ready.meta.copy(entries = merged)))
            }
        }
    }

    /** Toggles one gallery tile in the selection grid. */
    fun toggleEntry(index: Int) = _state.update {
        it.copy(selectedEntries = if (index in it.selectedEntries) it.selectedEntries - index else it.selectedEntries + index)
    }

    fun selectAllEntries() {
        val meta = (_state.value.preview as? PreviewState.Ready)?.meta ?: return
        _state.update { it.copy(selectedEntries = meta.entries.map { e -> e.index }.toSet()) }
    }

    fun selectNoEntries() = _state.update { it.copy(selectedEntries = emptySet()) }

    fun setType(value: DownloadType) = _state.update { it.copy(type = value) }
    fun setQuality(value: String) = _state.update { it.copy(quality = value) }
    fun setAudioFormat(value: String) = _state.update { it.copy(audioFormat = value) }
    fun setAudioBitrate(value: String) = _state.update { it.copy(audioBitrate = value) }
    fun setContainer(value: String) = _state.update { it.copy(container = value) }

    fun queueDownload() {
        val s = _state.value
        val url = s.url.trim()
        if (url.isEmpty()) return

        val previewMeta = (s.preview as? PreviewState.Ready)?.meta

        viewModelScope.launch(Dispatchers.IO) {
            val type = if (urlIsImage(url) && s.type == DownloadType.VIDEO) DownloadType.IMAGE else s.type
            val settings = appContainer.settingsStore.current()
            val title = previewMeta?.title ?: CommandBuilder.guessTitle(url)
            val container = when (type) {
                DownloadType.VIDEO -> s.container
                DownloadType.AUDIO -> s.audioFormat
                DownloadType.IMAGE, DownloadType.GALLERY -> ""
            }
            val id = appContainer.downloadsRepository.queue(
                url = url,
                title = title,
                type = type,
                container = container,
                quality = s.quality,
                bitrate = s.audioBitrate,
                thumbnailUrl = previewMeta?.thumbnail,
                uploader = previewMeta?.uploader,
                durationSec = previewMeta?.durationSec,
                selectedItems = selectedItemsFor(type, previewMeta, s.selectedEntries),
            )
            DownloadScheduler.enqueue(appContainer.appContext, id)
            previewJob?.cancel()
            hydrationJob?.cancel()
            _state.update { it.copy(queuedEvent = it.queuedEvent + 1, url = "", preview = PreviewState.Idle, selectedEntries = emptySet()) }
            Log.i(TAG, "queued download $id [$type] items=${s.selectedEntries.size} $url")
        }
    }

    private fun urlIsImage(url: String): Boolean =
        CommandBuilder.detectType(url) == DownloadType.IMAGE

    /**
     * Gallery selection -> persisted list. A selection that covers every entry (or a
     * non-gallery download) persists as empty = "download everything", so retried rows
     * and uncapped playlists behave exactly like a plain full download.
     */
    private fun selectedItemsFor(type: DownloadType, meta: LinkMeta?, selected: Set<Int>): List<Int> {
        if (type != DownloadType.GALLERY || meta == null || selected.isEmpty()) return emptyList()
        val total = meta.entryCount
        return selected.sorted().takeIf { it.size < total } ?: emptyList()
    }

    companion object {
        private const val TAG = "HomeViewModel"

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as com.open.snaptube.OpensnaptubeApp
                HomeViewModel(app)
            }
        }
    }
}
