package com.open.snaptube.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "session")

data class Session(val token: String, val userId: String, val userName: String)

/** Persists the login so the network is needed for the first sign-in only. */
class SessionStore(private val context: Context) {
    private object Keys {
        val TOKEN = stringPreferencesKey("token")
        val USER_ID = stringPreferencesKey("user_id")
        val USER_NAME = stringPreferencesKey("user_name")
    }

    /** In-memory copy for the OkHttp interceptor (must not block). */
    @Volatile
    var cachedToken: String? = null
        private set

    val session: Flow<Session?> = context.dataStore.data.map { p ->
        val token = p[Keys.TOKEN] ?: return@map null
        cachedToken = token
        Session(token, p[Keys.USER_ID].orEmpty(), p[Keys.USER_NAME].orEmpty())
    }

    suspend fun current(): Session? = session.first()

    suspend fun save(token: String, userId: String, userName: String) {
        cachedToken = token
        context.dataStore.edit {
            it[Keys.TOKEN] = token
            it[Keys.USER_ID] = userId
            it[Keys.USER_NAME] = userName
        }
    }

    suspend fun clear() {
        cachedToken = null
        context.dataStore.edit { it.clear() }
    }
}
