package com.open.snaptube.di

import android.content.Context
import android.util.Log
import com.open.snaptube.data.local.AppDatabase
import com.open.snaptube.data.prefs.SettingsStore
import com.open.snaptube.data.repo.CookiesRepository
import com.open.snaptube.data.repo.DownloadsRepository
import com.open.snaptube.ui.components.UiMessenger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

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
     * The one transient-message host (snackbar/toast + removal-undo window). A singleton so
     * tab switches and rotation can't cancel a pending delete or orphan a bar — the original
     * stuck-undo/stuck-toast bugs. Deletes go through the same [downloadsRepository] path as
     * every other row mutation.
     */
    val messenger = UiMessenger(
        scope = appScope,
        appContext = appContext,
        onDelete = { id ->
            appScope.launch(Dispatchers.IO) {
                try {
                    downloadsRepository.delete(id)
                } catch (e: Exception) {
                    Log.w("AppContainer", "undo-window delete($id) failed", e)
                }
            }
        },
    )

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
