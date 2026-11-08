package com.open.snaptube.ui.downloads

import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.open.snaptube.OpensnaptubeApp
import com.open.snaptube.data.local.DownloadItemEntity
import com.open.snaptube.download.DownloadScheduler
import com.open.snaptube.domain.model.DownloadStatus
import com.open.snaptube.engine.RuntimeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Downloads tab filter chips. */
enum class DownloadsFilter { ALL, ACTIVE, DONE, FAILED }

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

    /** Opens the published file (content:// uri or legacy file path) in a viewer. */
    /** Opens the published file (content:// uri or legacy file path) in a viewer. */
    fun openFile(item: DownloadItemEntity) {
        val raw = item.outputPath ?: return
        // DONE rows published on API 29+ store a content:// uri; older installs store a file path
        val uri = if (raw.startsWith("content://")) {
            android.net.Uri.parse(raw)
        } else {
            val f = java.io.File(raw)
            if (!f.exists()) return
            FileProvider.getUriForFile(app, app.packageName + ".fileprovider", f)
        }
        val mime = app.contentResolver.getType(uri) ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(intent) }
            .onFailure { android.util.Log.w("DownloadsViewModel", "no app can open $raw", it) }
    }

    /** Shares the published file via the system share sheet. */
    fun shareFile(item: DownloadItemEntity) {
        val raw = item.outputPath ?: return
        val uri = if (raw.startsWith("content://")) {
            android.net.Uri.parse(raw)
        } else {
            val f = java.io.File(raw)
            if (!f.exists()) return
            FileProvider.getUriForFile(app, app.packageName + ".fileprovider", f)
        }
        val mime = app.contentResolver.getType(uri) ?: "*/*"
        val intent = Intent(Intent.ACTION_SEND).setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(Intent.createChooser(intent, item.title)) }
            .onFailure { android.util.Log.w("DownloadsViewModel", "share failed for $raw", it) }
    }

    /** Opens the system Downloads manager so the user can see files in their folder. */
    fun showInFiles() {
        val intent = Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(intent) }
            .onFailure { android.util.Log.w("DownloadsViewModel", "no downloads manager to open", it) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                DownloadsViewModel(this[APPLICATION_KEY] as OpensnaptubeApp)
            }
        }
    }
}
