package com.open.snaptube

import android.app.Application
import com.open.snaptube.di.AppContainer

class OpensnaptubeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.syncScheduler.schedulePeriodic()
        container.syncScheduler.requestSync()
    }
}
