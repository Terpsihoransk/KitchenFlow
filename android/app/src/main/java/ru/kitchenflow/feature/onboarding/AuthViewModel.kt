package ru.kitchenflow.feature.onboarding

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.kitchenflow.core.auth.Account
import ru.kitchenflow.core.auth.AuthRepository
import ru.kitchenflow.core.auth.AuthResult

data class AuthUiState(
    val loading: Boolean = false,
    val message: String? = null,
    val setupRequired: Boolean = false,
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val repository: AuthRepository,
) : ViewModel() {

    val account: StateFlow<Account?> = repository.account.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    val isConfigured: Boolean = repository.isConfigured

    private val _uiState = MutableStateFlow(
        AuthUiState(
            setupRequired = !repository.isConfigured,
            message = if (repository.isConfigured) null else SETUP_MESSAGE,
        ),
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun signInWithGoogle(activity: Activity) {
        runAuth { repository.signInWithGoogle(activity) }
    }

    fun signInAnonymously() {
        runAuth { repository.signInAnonymously() }
    }

    fun signOut() {
        repository.signOut()
        _uiState.value = AuthUiState(
            setupRequired = !repository.isConfigured,
            message = if (repository.isConfigured) null else SETUP_MESSAGE,
        )
    }

    private fun runAuth(block: suspend () -> AuthResult) {
        if (!repository.isConfigured) {
            _uiState.value = AuthUiState(setupRequired = true, message = SETUP_MESSAGE)
            return
        }
        viewModelScope.launch {
            _uiState.value = AuthUiState(loading = true)
            when (val result = block()) {
                is AuthResult.Success -> _uiState.value = AuthUiState()
                is AuthResult.Error -> _uiState.value = AuthUiState(message = result.message)
            }
        }
    }

    private companion object {
        const val SETUP_MESSAGE =
            "Firebase ещё не настроен. Добавьте google-services.json и Web Client ID. " +
                "Пока можно открыть демо-режим и посмотреть каркас."
    }
}
