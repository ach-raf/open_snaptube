package com.open.snaptube.di

import android.content.Context
import com.open.snaptube.data.local.AppDatabase
import com.open.snaptube.data.prefs.SettingsStore
import com.open.snaptube.data.repo.CookiesRepository
import com.open.snaptube.data.repo.DownloadsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency injection (no Hilt on purpose: fewer moving parts to break).
 * One instance, created in OpensnaptubeApp. ViewModels reach it through
 * [AppContainer.Provider].
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database = AppDatabase.create(context)
    val settingsStore = SettingsStore(context)

    val cookiesRepository = CookiesRepository(context, database.cookieDao())
    val downloadsRepository = DownloadsRepository(database.downloadDao())

    /** URL handed over from a share intent; the home screen consumes it once. */
    @Volatile
    var pendingSharedUrl: String? = null

    interface Provider {
        val container: AppContainer
    }
}
