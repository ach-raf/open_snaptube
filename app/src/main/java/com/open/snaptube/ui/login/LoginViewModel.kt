package com.open.snaptube.ui.login

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.open.snaptube.R
import com.open.snaptube.data.repo.AuthRepository
import com.open.snaptube.data.repo.LoginResult
import com.open.snaptube.ui.container
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * REFERENCE PATTERN for every screen:
 *  - one immutable UiState data class
 *  - one StateFlow<UiState> exposed, private MutableStateFlow
 *  - public functions = user intents
 *  - companion Factory built with viewModelFactory + container()
 */
class LoginViewModel(private val auth: AuthRepository) : ViewModel() {

    data class UiState(
        val login: String = "",
        val pin: String = "",
        val loading: Boolean = false,
        @param:StringRes val error: Int? = null,
    ) {
        val canSubmit get() = login.isNotBlank() && pin.length >= 4 && !loading
    }

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    fun onLoginChange(v: String) = _state.update { it.copy(login = v, error = null) }
    fun onPinChange(v: String) = _state.update { it.copy(pin = v.filter(Char::isDigit).take(8), error = null) }

    fun submit() {
        val s = _state.value
        if (!s.canSubmit) return
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            // On Success the session flow changes and MainActivity leaves Login by itself.
            val error = when (auth.login(s.login, s.pin)) {
                LoginResult.Success -> null
                LoginResult.BadCredentials -> R.string.login_error_credentials
                LoginResult.NoNetwork, is LoginResult.Error -> R.string.login_error_network
            }
            _state.update { it.copy(loading = false, error = error) }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { LoginViewModel(container().authRepository) }
        }
    }
}
