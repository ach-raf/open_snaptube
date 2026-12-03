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
import kotlinx.coroutines.launch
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
                repository.setStatus(downloadId, DownloadStatus.ERROR, storedError(e))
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
            repository.setStatus(downloadId, DownloadStatus.ERROR, storedError(e))
            Notifications.cancelProgress(applicationContext, downloadId)
            Notifications.errored(applicationContext, downloadId, item.title, FriendlyError.technicalOf(storedError(e)))
            Result.success() // the failure is recorded on the item; don't also fail the work
        }
    }

    /** Errors land on the row as `KIND|technical` so the UI can localize; see FriendlyError.parseStored. */
    private fun storedError(e: Throwable): String {
        val f = FriendlyError.classify(e.message?.ifBlank { e.toString() } ?: e.toString())
        return "${f.kind.name}|${f.technical.take(1500)}"
    }

    private suspend fun runDownload(
        container: AppContainer,
        repository: DownloadsRepository,
        item: DownloadItemEntity,
    ) {
        // yt-dlp always writes into an app-private staging dir (writable, no permission);
        // finished files are then published to the public Downloads folder via MediaStore.
        val staging = File(
            applicationContext.getExternalFilesDir(null) ?: applicationContext.filesDir,
            "staging/${item.id}",
        ).apply { deleteRecursively(); mkdirs() }

        try {
            val cookieFile = container.cookiesRepository.getCookieFilePathOrNull()
            val request: YTDLRequest = CommandBuilder.buildRequest(item, staging.absolutePath, cookieFile)
            Log.d(TAG, "download ${item.id} command: ${request.buildCommand().joinToString(" ")}")

            repository.setStatus(item.id, DownloadStatus.ACTIVE)

            var lastNotificationAt = 0L
            val notificationManager = applicationContext
                .getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager

            // The Instagram image shim always exits non-zero (the extractor still raises
            // "no video formats" after every thumbnail was written), so its ExecuteException
            // is kept and only turned into a real failure when no file landed in staging.
            var toleratedShimError: ExecuteException? = null
            val response = try {
                RuntimeManager.runKillable { processId ->
                    activeProcessIds[item.id] = processId
                    try {
                        RuntimeManager.execute(
                            request = request,
                            processId = processId,
                            redirectErrorStream = true,
                        ) { progress, eta, line ->
                            // callback runs on the reader thread: only non-suspend work here —
                            // DB writes are launched into appScope(IO), never runBlocking
                            CommandBuilder.parseTitleLine(line)?.let { t ->
                                if (item.title != t) container.appScope.launch(Dispatchers.IO) {
                                    repository.setMeta(item.id, t, item.thumbnailUrl, item.uploader, item.durationSec)
                                }
                            }
                            val now = System.currentTimeMillis()
                            if (now - lastNotificationAt >= 700) {
                                lastNotificationAt = now
                                val pct = progress.toInt()
                                val speedEta = CommandBuilder.speedEtaText(line, eta)
                                val sizeLabel = CommandBuilder.sizeLabel(line)
                                container.appScope.launch(Dispatchers.IO) {
                                    repository.setProgress(item.id, pct, speedEta, sizeLabel)
                                }
                                notificationManager.notify(
                                    item.id.toInt(),
                                    Notifications.progress(
                                        applicationContext, item.id, item.title, item.type,
                                        pct, speedEta ?: line,
                                    ),
                                )
                            }
                        }
                    } finally {
                        activeProcessIds.remove(item.id)
                    }
                }
            } catch (e: ExecuteException) {
                if (!CommandBuilder.usesImageShim(item)) throw e
                Log.w(TAG, "download ${item.id} exited with an error on the image shim route: ${e.message}")
                toleratedShimError = e
                null
            }

            val produced = findProducedFiles(response?.out ?: "", staging)
            val durationText = response?.let { " in ${it.elapsedTime}ms" } ?: " (shim error exit)"
            Log.i(TAG, "download ${item.id} finished$durationText, files=${produced.size}")
            if (produced.isEmpty()) {
                throw toleratedShimError ?: ExecuteException("yt-dlp finished but produced no file")
            }
            if (toleratedShimError != null) {
                Log.i(TAG, "download ${item.id}: ${produced.size} file(s) landed despite the shim error exit - keeping them")
            }

            val published = withContext(Dispatchers.IO) {
                val userFolder = container.settingsStore.current().downloadFolder
                produced.map { f ->
                    val sub = f.relativeTo(staging).parent        // gallery subfolder, null for single files
                    val folder = listOfNotNull(userFolder, sub).joinToString("/")
                    MediaStorePublisher.publish(applicationContext, f, folder)
                }
            }

            staging.deleteRecursively()
            Notifications.cancelProgress(applicationContext, item.id)
            Notifications.finished(applicationContext, item.id, item.title, published.first())
            repository.markDone(item.id, published)
        } catch (e: Exception) {
            // every failure/cancel path leaves no staging garbage behind
            staging.deleteRecursively()
            throw e
        }
    }

    /**
     * Files yt-dlp reported via --print after_move PLUS everything left in staging. The walk
     * matters for the Instagram image shim: thumbnail files are never printed via after_move,
     * and a mixed gallery that also contains a video would otherwise drop every image.
     */
    private fun findProducedFiles(out: String, staging: File): List<File> {
        val printed = out.lineSequence()
            .map { it.trim().removeSurrounding("'").removeSurrounding("\"") }
            .filter { it.startsWith("/") }
            .map(::File)
            .filter { it.isFile }
            .toList()
        val walked = staging.walkTopDown()
            .filter { it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") && !it.name.endsWith(".temp") }
            .toList()
        return (printed + walked).distinctBy { it.absolutePath }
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
