package com.open.snaptube.download

import android.content.Context
import android.util.Log
import com.open.snaptube.data.repo.DownloadsRepository
import com.open.snaptube.domain.model.DownloadStatus

object DownloadReconciler {
    private const val TAG = "DownloadReconciler"

    /** Called once from Application.onCreate (IO). ACTIVE rows can't still be running in a new process. */
    suspend fun run(context: Context, repo: DownloadsRepository) {
        repo.getByStatuses(listOf(DownloadStatus.ACTIVE)).forEach {
            Log.w(TAG, "download ${it.id} was ACTIVE at startup -> re-queue")
            repo.retry(it.id)
            DownloadScheduler.enqueue(context, it.id)
        }
        repo.getByStatuses(listOf(DownloadStatus.QUEUED)).forEach {
            DownloadScheduler.enqueue(context, it.id)   // unique work + REPLACE: safe to re-enqueue
        }
    }
}
