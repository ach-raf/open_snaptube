package com.open.snaptube

import android.app.Application
import android.util.Log
import com.open.snaptube.di.AppContainer
import com.open.snaptube.download.DownloadReconciler
import com.open.snaptube.engine.RuntimeManager
import com.open.snaptube.notify.Notifications
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class OpensnaptubeApp : Application(), AppContainer.Provider {
    override lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        Notifications.createChannels(this)

        // first launch extracts the python/ffmpeg/deno packages: can take a while, run off main
        container.appScope.launch(Dispatchers.IO) {
            try {
                RuntimeManager.init(this@OpensnaptubeApp)
            } catch (e: Exception) {
                Log.e("OpensnaptubeApp", "runtime init failed", e)
            }
            RuntimeManager.refreshStoredVersion(this@OpensnaptubeApp)
            maybeAutoUpdateYtDlp()
            // rows left QUEUED/ACTIVE by a crash or kill get re-queued / resumed
            try {
                DownloadReconciler.run(this@OpensnaptubeApp, container.downloadsRepository)
            } catch (e: Exception) {
                Log.e("OpensnaptubeApp", "startup reconcile failed", e)
            }
        }
    }

    /**
     * Daily yt-dlp freshness check. Swallow-and-log: network failures must never crash or
     * delay the app; an in-flight update makes downloads wait at most ~2 min (updateLatch).
     */
    private suspend fun maybeAutoUpdateYtDlp() {
        try {
            val store = container.settingsStore
            if (!store.autoUpdate.first()) return
            val last = store.lastUpdateCheck.first()
            if (System.currentTimeMillis() - last < UPDATE_CHECK_INTERVAL_MS) return
            Log.i("OpensnaptubeApp", "auto-update: checking yt-dlp")
            val status = RuntimeManager.updateYTDL(this)
            Log.i("OpensnaptubeApp", "auto-update result: $status")
            store.setLastUpdateCheck(System.currentTimeMillis())
        } catch (e: Exception) {
            Log.w("OpensnaptubeApp", "yt-dlp auto-update skipped", e)
        }
    }

    companion object {
        private const val UPDATE_CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L
    }
}
