package com.open.snaptube.di

import android.content.Context
import com.open.snaptube.data.local.AppDatabase
import com.open.snaptube.data.prefs.SettingsStore
import com.open.snaptube.data.repo.CookiesRepository
import com.open.snaptube.data.repo.DownloadsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow

/** A URL handed over by a share intent; [seq] strictly increases per share. */
data class SharedUrlEvent(val seq: Long, val url: String)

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

    /**
     * One share-intent hand-off. The nav layer watches this flow to jump to Home and Home's
     * ViewModel consumes it into its own state. The value is deliberately NOT nulled after
     * consumption: nulling raced the nav watcher (it recomposed to null before navigating)
     * and left the user stranded on the old tab. [SharedUrlEvent.seq] makes re-delivery
     * detectable instead: every observer skips events it has already seen.
     */
    val sharedUrls = MutableStateFlow<SharedUrlEvent?>(null)

    interface Provider {
        val container: AppContainer
    }
}
