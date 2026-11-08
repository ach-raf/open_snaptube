package com.open.snaptube.download

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

/**
 * Single entry point for putting a queued download item into WorkManager.
 * Unique work per item id, so retries REPLACE any stale run of the same item.
 */
object DownloadScheduler {

    fun enqueue(context: Context, downloadId: Long) {
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(DownloadWorker.KEY_DOWNLOAD_ID to downloadId))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.SECONDS)
            .addTag("download")
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "download_$downloadId",
            ExistingWorkPolicy.REPLACE,
            request,
        )
        Log.i("DownloadScheduler", "enqueued download $downloadId")
    }

    fun cancel(context: Context, downloadId: Long) {
        DownloadWorker.cancel(downloadId)
        WorkManager.getInstance(context).cancelUniqueWork("download_$downloadId")
        Log.i("DownloadScheduler", "cancelled download $downloadId")
    }
}
