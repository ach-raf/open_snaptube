package com.open.snaptube.data.repo

import com.open.snaptube.data.local.AppDatabase
import com.open.snaptube.data.local.DownloadDao
import com.open.snaptube.data.local.DownloadItemEntity
import com.open.snaptube.domain.model.DownloadStatus
import com.open.snaptube.domain.model.DownloadType
import kotlinx.coroutines.flow.Flow

/**
 * Single source of truth for download items in the DB. The worker, the UI and the
 * queue helpers all go through this repository - never mutate download rows elsewhere.
 */
class DownloadsRepository(private val downloadDao: DownloadDao) {

    val downloads: Flow<List<DownloadItemEntity>> = downloadDao.observeAll()

    fun observe(id: Long): Flow<DownloadItemEntity?> = downloadDao.observeById(id)

    suspend fun get(id: Long): DownloadItemEntity? = downloadDao.getById(id)

    suspend fun queue(
        url: String,
        title: String,
        type: DownloadType,
        container: String,
        quality: String,
        bitrate: String,
        thumbnailUrl: String? = null,
        uploader: String? = null,
        durationSec: Long? = null,
        selectedItems: List<Int> = emptyList(),
    ): Long {
        val id = downloadDao.insert(
            DownloadItemEntity(
                url = url,
                title = title,
                type = type,
                container = container,
                quality = quality,
                bitrate = bitrate,
                status = DownloadStatus.QUEUED,
                thumbnailUrl = thumbnailUrl,
                uploader = uploader,
                durationSec = durationSec,
                selectedItems = selectedItems,
                createdAt = System.currentTimeMillis(),
            )
        )
        return id
    }

    suspend fun setStatus(id: Long, status: DownloadStatus, error: String? = null) =
        downloadDao.setStatus(id, status, error)

    suspend fun setProgress(id: Long, progress: Int, speedEta: String?, sizeLabel: String?) =
        downloadDao.setProgress(id, progress, speedEta, sizeLabel)

    suspend fun setMeta(id: Long, title: String, thumb: String?, uploader: String?, dur: Long?) =
        downloadDao.setMeta(id, title, thumb, uploader, dur)

    suspend fun getByStatuses(s: List<DownloadStatus>) = downloadDao.getByStatuses(s)

    suspend fun markDone(id: Long, paths: List<String>) {
        val item = downloadDao.getById(id) ?: return
        downloadDao.update(
            item.copy(
                status = DownloadStatus.DONE,
                outputPaths = paths,
                outputPath = paths.firstOrNull(),
                finishedAt = System.currentTimeMillis(),
                error = null,
            )
        )
    }

    suspend fun markCancelled(id: Long) = setStatus(id, DownloadStatus.CANCELLED)

    /** Re-queues a finished/cancelled/errored item so the scheduler picks it up again. */
    suspend fun retry(id: Long) {
        val item = downloadDao.getById(id) ?: return
        downloadDao.update(
            item.copy(
                status = DownloadStatus.QUEUED,
                error = null,
                outputPath = null,
                outputPaths = emptyList(),
                progress = -1,
                speedEta = null,
                finishedAt = null,
                createdAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun delete(id: Long) = downloadDao.delete(id)

    suspend fun clearFinished() = downloadDao.deleteByStatuses(
        listOf(DownloadStatus.DONE, DownloadStatus.ERROR, DownloadStatus.CANCELLED)
    )

    suspend fun clearAll() = downloadDao.deleteAll()
}
