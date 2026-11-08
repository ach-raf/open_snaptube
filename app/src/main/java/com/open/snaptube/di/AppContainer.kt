package com.open.snaptube.di

import android.content.Context
import com.open.snaptube.BuildConfig
import com.open.snaptube.data.local.AppDatabase
import com.open.snaptube.data.prefs.SessionStore
import com.open.snaptube.data.remote.Api
import com.open.snaptube.data.remote.FakeApi
import com.open.snaptube.data.remote.NetworkModule
import com.open.snaptube.data.repo.AuthRepository
import com.open.snaptube.data.repo.ItemRepository
import com.open.snaptube.data.repo.SyncRepository
import com.open.snaptube.sync.ConnectivityObserver
import com.open.snaptube.sync.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency injection (no Hilt on purpose: fewer moving parts for agents to break).
 * One instance, created in OpensnaptubeApp. ViewModels reach it through their Factory
 * (see ui/login/LoginViewModel.kt).
 */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val sessionStore = SessionStore(context)
    val database = AppDatabase.create(context)

    val fakeApi: FakeApi? = if (BuildConfig.USE_FAKE_API) FakeApi(context) else null
    val api: Api = fakeApi ?: NetworkModule.createApi(
        baseUrl = BuildConfig.API_BASE_URL,
        tokenProvider = { sessionStore.cachedToken },
        debug = BuildConfig.DEBUG,
    )

    val syncScheduler = SyncScheduler(context)
    val connectivity = ConnectivityObserver(context, appScope)

    val authRepository = AuthRepository(api, sessionStore, database.outboxDao())
    val itemRepository = ItemRepository(api, database, syncScheduler)
    val syncRepository = SyncRepository(api, database)
}
