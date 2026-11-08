package com.open.snaptube.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.open.snaptube.OpensnaptubeApp
import com.open.snaptube.data.repo.SyncRepository
import java.util.concurrent.TimeUnit

/**
 * Background upload of the outbox. WorkManager runs it when the network is back, even after the
 * app was killed or the phone rebooted.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repo = (applicationContext as OpensnaptubeApp).container.syncRepository
        return when (repo.syncOnce()) {
            SyncRepository.Outcome.Done -> Result.success()
            SyncRepository.Outcome.Retry -> Result.retry()
            SyncRepository.Outcome.AuthExpired -> Result.failure()
        }
    }
}

class SyncScheduler(private val context: Context) {
    private val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Call after every outbox insert and on a manual "send now". */
    fun requestSync() {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_NOW, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    /** Safety net, scheduled once at app start. */
    fun schedulePeriodic() {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).setConstraints(constraints).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(UNIQUE_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    private companion object {
        const val UNIQUE_NOW = "sync-now"
        const val UNIQUE_PERIODIC = "sync-periodic"
    }
}
