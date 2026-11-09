package com.open.snaptube.ui.downloads

import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.open.snaptube.OpensnaptubeApp
import com.open.snaptube.R
import com.open.snaptube.data.local.DownloadItemEntity
import com.open.snaptube.download.DownloadScheduler
import com.open.snaptube.domain.model.DownloadStatus
import com.open.snaptube.engine.RuntimeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DownloadsViewModel(private val app: OpensnaptubeApp) : ViewModel() {
    private val container = app.container

    val downloads: StateFlow<List<DownloadItemEntity>> =
        container.downloadsRepository.downloads
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun cancel(id: Long) = container.appScope.launch(Dispatchers.IO) {
        DownloadScheduler.cancel(container.appContext, id)
    }

    fun retry(id: Long) = container.appScope.launch(Dispatchers.IO) {
        container.downloadsRepository.retry(id)
        DownloadScheduler.enqueue(container.appContext, id)
    }

    /** For OUTDATED_ENGINE rows: refresh the engine first, then re-queue. Never blocks the UI. */
    fun updateAndRetry(id: Long) = container.appScope.launch(Dispatchers.IO) {
        try {
            RuntimeManager.updateYTDL(app)
        } catch (e: Exception) {
            android.util.Log.w("DownloadsViewModel", "engine refresh before retry failed", e)
        }
        container.downloadsRepository.retry(id)
        DownloadScheduler.enqueue(container.appContext, id)
    }

    fun delete(id: Long) = container.appScope.launch(Dispatchers.IO) {
        container.downloadsRepository.delete(id)
    }

    /** Deletes the published file(s) as well — only ever called from the explicit "Delete file too" action. */
    fun deleteWithFile(item: DownloadItemEntity) = container.appScope.launch(Dispatchers.IO) {
        item.outputPaths.forEach { raw ->
            if (raw.startsWith("content://")) {
                runCatching { app.contentResolver.delete(android.net.Uri.parse(raw), null, null) }
                    .onFailure { android.util.Log.w("DownloadsViewModel", "could not delete $raw", it) }
            } else {
                runCatching { java.io.File(raw).delete() }
                    .onFailure { android.util.Log.w("DownloadsViewModel", "could not delete $raw", it) }
            }
        }
        container.downloadsRepository.delete(item.id)
    }

    fun clearFinished() = container.appScope.launch(Dispatchers.IO) {
        container.downloadsRepository.clearFinished()
    }

    /**
     * Opens the published file (content:// uri or legacy file path) in a viewer. [path]
     * selects one file of a gallery; null = the row's primary file. Never silent: when the
     * file is gone or nothing can open it, the shared messenger says so.
     */
    fun openFile(item: DownloadItemEntity, path: String? = null) {
        val raw = path ?: item.outputPath
        if (raw == null) {
            container.messenger.show(app.getString(R.string.file_missing_toast), long = true)
            return
        }
        val uri = resolveUri(raw)
        if (uri == null) {
            android.util.Log.w(TAG, "open: file gone: $raw")
            container.messenger.show(app.getString(R.string.file_missing_toast), long = true)
            return
        }
        val mime = mimeOf(uri, raw)
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            app.startActivity(intent)
        } catch (e: Exception) {
            android.util.Log.w(TAG, "open: no handler for $raw ($mime)", e)
            container.messenger.show(app.getString(R.string.cannot_open_toast), long = true)
        }
    }

    /** Shares the published file via the system share sheet; [path] picks a gallery file. */
    fun shareFile(item: DownloadItemEntity, path: String? = null) {
        val raw = path ?: item.outputPath
        if (raw == null) {
            container.messenger.show(app.getString(R.string.file_missing_toast), long = true)
            return
        }
        val uri = resolveUri(raw)
        if (uri == null) {
            android.util.Log.w(TAG, "share: file gone: $raw")
            container.messenger.show(app.getString(R.string.file_missing_toast), long = true)
            return
        }
        val mime = mimeOf(uri, raw)
        val intent = Intent(Intent.ACTION_SEND).setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            app.startActivity(Intent.createChooser(intent, item.title))
        } catch (e: Exception) {
            android.util.Log.w(TAG, "share failed for $raw ($mime)", e)
            container.messenger.show(app.getString(R.string.cannot_share_toast), long = true)
        }
    }

    /** content:// passes through; legacy file paths become a FileProvider uri (null = missing). */
    private fun resolveUri(raw: String): android.net.Uri? =
        if (raw.startsWith("content://")) {
            android.net.Uri.parse(raw)
        } else {
            val f = java.io.File(raw)
            if (!f.exists()) null else FileProvider.getUriForFile(app, app.packageName + ".fileprovider", f)
        }

    /** Best-effort mime: MediaStore column, then ContentResolver.getType, then file extension. */
    private fun mimeOf(uri: android.net.Uri, raw: String): String {
        if (raw.startsWith("content://")) {
            runCatching {
                app.contentResolver.query(
                    uri,
                    arrayOf(android.provider.MediaStore.MediaColumns.MIME_TYPE),
                    null, null, null,
                )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                    ?.takeIf { it.isNotBlank() }
            }.getOrNull()?.let { return it }
            app.contentResolver.getType(uri)?.takeIf { it.isNotBlank() && it != "*/*" }?.let { return it }
        }
        val ext = raw.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "jpg", "jpeg", "png", "webp", "gif", "avif", "bmp", "heic" -> "image/$ext".replace("jpg", "jpeg")
            "mp4", "mkv", "webm", "mov", "m4v", "avi", "3gp" -> "video/$ext"
            "m4a", "mp3", "opus", "ogg", "wav", "flac" -> when (ext) {
                "m4a" -> "audio/mp4"
                "mp3" -> "audio/mpeg"
                else -> "audio/$ext"
            }
            else -> "*/*"
        }
    }

    /**
     * Display name + mime of one published file, for the gallery grid tiles (content:// uris
     * carry no extension, so the video/image decision must come from MediaStore metadata).
     * Blocking MediaStore query — callers keep it to one remember()ed call per tile.
     */
    fun fileMeta(path: String): Pair<String?, String?> {
        if (!path.startsWith("content://")) {
            val f = java.io.File(path)
            return f.name to mimeOf(android.net.Uri.fromFile(f), path)
        }
        val uri = android.net.Uri.parse(path)
        return runCatching {
            app.contentResolver.query(
                uri,
                arrayOf(
                    android.provider.MediaStore.MediaColumns.DISPLAY_NAME,
                    android.provider.MediaStore.MediaColumns.MIME_TYPE,
                ),
                null, null, null,
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0) to c.getString(1) else null to null
            }
        }.getOrNull() ?: (null to null)
    }

    /** Opens the system Downloads manager so the user can see files in their folder. */
    fun showInFiles() {
        val intent = Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(intent) }
            .onFailure { android.util.Log.w("DownloadsViewModel", "no downloads manager to open", it) }
    }

    companion object {
        private const val TAG = "DownloadsViewModel"

        val Factory = viewModelFactory {
            initializer {
                DownloadsViewModel(this[APPLICATION_KEY] as OpensnaptubeApp)
            }
        }
    }
}
