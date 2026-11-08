package com.open.snaptube.download

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.open.snaptube.OpensnaptubeApp
import com.open.snaptube.R
import com.open.snaptube.data.local.DownloadItemEntity
import com.open.snaptube.data.repo.DownloadsRepository
import com.open.snaptube.di.AppContainer
import com.open.snaptube.domain.model.DownloadStatus
import com.open.snaptube.engine.RuntimeManager
import com.open.snaptube.engine.RuntimeManager.CanceledException
import com.open.snaptube.engine.models.ExecuteException
import com.open.snaptube.engine.models.YTDLRequest
import com.open.snaptube.notify.Notifications
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Runs one queued download through the yt-dlp runtime. Downloads are serialized with a
 * mutex: several concurrent ffmpeg merges on a phone swap more than they speed up.
 */
class DownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val downloadId = inputData.getLong(KEY_DOWNLOAD_ID, -1)
        if (downloadId <= 0) {
            Log.e(TAG, "worker started without a valid download id")
            return Result.failure()
        }
        val container = (applicationContext as OpensnaptubeApp).container
        val repository = container.downloadsRepository
        return try {
            execute(downloadId, container, repository)
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e(TAG, "download $downloadId crashed before/outside the normal error path", e)
            runCatching {
                repository.setStatus(downloadId, DownloadStatus.ERROR, e.message ?: e.toString())
            }
            Result.success() // the failure is recorded on the item; don't also fail the work
        }
    }

    private suspend fun execute(
        downloadId: Long,
        container: AppContainer,
        repository: DownloadsRepository,
    ): Result {
        val item = repository.get(downloadId)
        if (item == null) {
            Log.w(TAG, "download $downloadId vanished from the DB, skipping")
            return Result.failure()
        }
        if (item.status != DownloadStatus.QUEUED) {
            Log.i(TAG, "download $downloadId is ${item.status}, not QUEUED - skipping")
            return Result.success()
        }
        if (cancelledIds.remove(downloadId)) {
            repository.markCancelled(downloadId)
            return Result.success()
        }

        Log.i(TAG, "starting download $downloadId [${item.type}] ${item.url}")

        setForeground(createForegroundInfo(item))

        return try {
            downloadMutex.withLock {
                runDownload(container, repository, item)
            }
            Result.success()
        } catch (e: CanceledException) {
            Log.i(TAG, "download $downloadId cancelled by user")
            repository.markCancelled(downloadId)
            Notifications.cancelProgress(applicationContext, downloadId)
            Notifications.cancelled(applicationContext, item.title)
            Result.success()
        } catch (e: Exception) {
            val message = e.message?.ifBlank { e.toString() } ?: e.toString()
            Log.e(TAG, "download $downloadId failed", e)
            repository.setStatus(downloadId, DownloadStatus.ERROR, message)
            Notifications.cancelProgress(applicationContext, downloadId)
            Notifications.errored(applicationContext, downloadId, item.title, message)
            Result.success() // the failure is recorded on the item; don't also fail the work
        }
    }

    private suspend fun runDownload(
        container: AppContainer,
        repository: DownloadsRepository,
        item: DownloadItemEntity,
    ) {
        val settings = container.settingsStore.current()
        val downloadDir = File(settings.downloadPath)
        withContext(Dispatchers.IO) { downloadDir.mkdirs() }
        if (!downloadDir.canWrite()) {
            throw ExecuteException(
                "Download folder is not writable: ${downloadDir.absolutePath}. " +
                    "Grant 'All files access' in app settings."
            )
        }

        val cookieFile = container.cookiesRepository.getCookieFilePathOrNull()
        val request: YTDLRequest = CommandBuilder.buildRequest(item, settings.downloadPath, cookieFile)
        Log.d(TAG, "download ${item.id} command: ${request.buildCommand().joinToString(" ")}")

        repository.setStatus(item.id, DownloadStatus.ACTIVE)

        val startedAt = System.currentTimeMillis()
        var lastNotificationAt = 0L
        val notificationManager = applicationContext
            .getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager

        val response = RuntimeManager.runKillable { processId ->
            activeProcessIds[item.id] = processId
            try {
                RuntimeManager.execute(
                    request = request,
                    processId = processId,
                    redirectErrorStream = true,
                ) { progress, eta, line ->
                    // throttle progress notifications to ~1/s (callback runs on the reader
                    // thread - notification updates only, no suspend work here)
                    val now = System.currentTimeMillis()
                    if (now - lastNotificationAt >= 1000) {
                        lastNotificationAt = now
                        notificationManager.notify(
                            item.id.toInt(),
                            Notifications.progress(
                                applicationContext, item.id, item.title, item.type,
                                progress.toInt(), line,
                            ),
                        )
                    }
                }
            } finally {
                activeProcessIds.remove(item.id)
            }
        }

        val finalPaths = parseFinalPaths(response.out, downloadDir, startedAt)
        Log.i(
            TAG,
            "download ${item.id} finished in ${response.elapsedTime}ms, files=${finalPaths.size}"
        )
        if (finalPaths.isEmpty()) {
            throw ExecuteException("yt-dlp reported success but no file was written to ${downloadDir.absolutePath}")
        }

        finalPaths.forEach { path ->
            com.open.snaptube.util.MediaScanner.scan(applicationContext, path)
        }

        Notifications.cancelProgress(applicationContext, item.id)
        Notifications.finished(applicationContext, item.id, item.title, finalPaths.first())
        repository.markDone(item.id, finalPaths)
    }

    /**
     * Extracts `after_move:'...'` lines printed by --print. Falls back to the newest
     * file in the download dir created while the worker ran (covers edge cases like
     * batch files where prints get interleaved).
     */
    private fun parseFinalPaths(out: String, downloadDir: File, startedAt: Long): List<String> {
        val fromPrint = out.lineSequence()
            .map { it.trim().removeSurrounding("'").removeSurrounding("\"") }
            .filter { it.startsWith("/storage") || it.startsWith("/") }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()

        if (fromPrint.isNotEmpty()) return fromPrint

        return downloadDir.listFiles()
            ?.filter { it.isFile && it.lastModified() >= startedAt - 1000 }
            ?.sortedByDescending { it.lastModified() }
            ?.map { it.absolutePath }
            .orEmpty()
    }

    private fun foregroundServiceType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }

    private suspend fun createForegroundInfo(item: DownloadItemEntity): ForegroundInfo {
        val notification = NotificationCompat.Builder(
            applicationContext, Notifications.CHANNEL_ID
        )
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(item.title)
            .setContentText(applicationContext.getString(R.string.notif_preparing))
            .setOngoing(true)
            .build()
        return ForegroundInfo(item.id.toInt(), notification, foregroundServiceType())
    }

    companion object {
        private const val TAG = "DownloadWorker"
        const val KEY_DOWNLOAD_ID = "downloadId"
        const val CHANNEL_ID = "downloads"

        /** serializes downloads: one yt-dlp process at a time */
        private val downloadMutex = Mutex()

        /** downloadId -> killable processId registered with RuntimeManager */
        private val activeProcessIds = ConcurrentHashMap<Long, String>()

        /** downloads cancelled before their process even started */
        private val cancelledIds = ConcurrentHashMap.newKeySet<Long>()

        /** called from the notification cancel action */
        fun cancel(downloadId: Long): Boolean {
            val processId = activeProcessIds[downloadId]
            return if (processId != null) {
                RuntimeManager.destroyProcessById(processId)
            } else {
                cancelledIds.add(downloadId)
                Log.i(TAG, "download $downloadId cancelled before start")
                false
            }
        }
    }
}
