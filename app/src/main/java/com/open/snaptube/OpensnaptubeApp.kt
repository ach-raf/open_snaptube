package com.open.snaptube

import android.app.Application
import android.util.Log
import com.open.snaptube.di.AppContainer
import com.open.snaptube.download.DownloadReconciler
import com.open.snaptube.engine.RuntimeManager
import com.open.snaptube.notify.Notifications
import kotlinx.coroutines.Dispatchers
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
            // rows left QUEUED/ACTIVE by a crash or kill get re-queued / resumed
            try {
                DownloadReconciler.run(this@OpensnaptubeApp, container.downloadsRepository)
            } catch (e: Exception) {
                Log.e("OpensnaptubeApp", "startup reconcile failed", e)
            }
        }
    }
}
