package com.open.snaptube.data.repo

import com.open.snaptube.data.local.OutboxDao
import com.open.snaptube.data.prefs.Session
import com.open.snaptube.data.prefs.SessionStore
import com.open.snaptube.data.remote.Api
import com.open.snaptube.data.remote.LoginRequest
import com.open.snaptube.domain.rules.Rules
import kotlinx.coroutines.flow.Flow
import retrofit2.HttpException
import java.io.IOException

sealed interface LoginResult {
    data object Success : LoginResult
    data object BadCredentials : LoginResult
    data object NoNetwork : LoginResult
    data class Error(val message: String) : LoginResult
}

class AuthRepository(
    private val api: Api,
    private val sessionStore: SessionStore,
    private val outboxDao: OutboxDao,
) {
    val session: Flow<Session?> = sessionStore.session

    suspend fun login(login: String, pin: String): LoginResult = try {
        val res = api.login(LoginRequest(login.trim(), pin.trim()))
        sessionStore.save(res.token, res.user.id, res.user.name)
        LoginResult.Success
    } catch (e: HttpException) {
        if (e.code() == 401 || e.code() == 403) LoginResult.BadCredentials
        else LoginResult.Error("HTTP ${e.code()}")
    } catch (e: IOException) {
        LoginResult.NoNetwork
    }

    /**
     * Returns false (and keeps the session) while un-sent actions exist. MainActivity switches to
     * Login by itself when the session clears, so refusing = simply not clearing.
     */
    suspend fun logout(): Boolean {
        if (!Rules.canLogout(outboxDao.countPending())) return false
        sessionStore.clear()
        return true
    }
}
