package ru.kitchenflow.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.kitchenflow.core.auth.Account
import ru.kitchenflow.core.auth.AuthRepository
import ru.kitchenflow.core.domain.looksLikeEmail
import ru.kitchenflow.core.network.ApiException
import ru.kitchenflow.core.network.toUserMessage

enum class AuthScreen {
    LOGIN,
    REGISTER,
    VERIFY,
    RESET_REQUEST,
    RESET_CONFIRM,
}

data class AuthUiState(
    val screen: AuthScreen = AuthScreen.LOGIN,
    val loading: Boolean = false,
    val email: String = "",
    val password: String = "",
    val displayName: String = "",
    val code: String = "",
    val newPassword: String = "",
    val message: String? = null,
    val messageIsError: Boolean = false,
    val cooldownSeconds: Int = 0,
    val setupRequired: Boolean = false,
    val yandexEnabled: Boolean = false,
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
            yandexEnabled = repository.yandexEnabled,
        ),
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var cooldownJob: Job? = null

    fun setEmail(value: String) = _uiState.update { it.copy(email = value, message = null) }
    fun setPassword(value: String) = _uiState.update { it.copy(password = value, message = null) }
    fun setDisplayName(value: String) = _uiState.update { it.copy(displayName = value, message = null) }
    fun setCode(value: String) = _uiState.update {
        it.copy(code = value.filter(Char::isDigit).take(6), message = null)
    }
    fun setNewPassword(value: String) = _uiState.update { it.copy(newPassword = value, message = null) }

    fun switchScreen(screen: AuthScreen) {
        _uiState.update {
            it.copy(
                screen = screen,
                message = null,
                messageIsError = false,
                code = if (screen == AuthScreen.VERIFY || screen == AuthScreen.RESET_CONFIRM) it.code else "",
            )
        }
    }

    fun submit() {
        val state = _uiState.value
        if (state.loading) return
        if (!state.email.looksLikeEmail()) {
            _uiState.update { it.copy(message = "Укажите корректный email", messageIsError = true) }
            return
        }
        when (state.screen) {
            AuthScreen.LOGIN -> submitAuth {
                if (state.password.isBlank()) error("Введите пароль")
                repository.login(state.email, state.password)
            }
            AuthScreen.REGISTER -> submitAuth {
                if (state.password.length < 8) error("Пароль должен быть не короче 8 символов")
                repository.register(state.email, state.password, state.displayName)
            }
            AuthScreen.VERIFY -> submitAuth {
                if (state.code.length != 6) error("Введите 6-значный код")
                repository.verifyEmail(state.email, state.code)
            }
            AuthScreen.RESET_REQUEST -> submitAuth {
                repository.requestPasswordReset(state.email)
            }
            AuthScreen.RESET_CONFIRM -> submitAuth {
                if (state.code.length != 6) error("Введите 6-значный код")
                if (state.newPassword.length < 8) error("Пароль должен быть не короче 8 символов")
                repository.confirmPasswordReset(state.email, state.code, state.newPassword)
            }
        }
    }

    fun resendVerificationCode() {
        val state = _uiState.value
        if (state.loading || state.cooldownSeconds > 0) return
        if (state.password.isBlank()) {
            _uiState.update {
                it.copy(message = "Введите пароль и войдите, чтобы запросить код заново", messageIsError = true)
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, message = null, messageIsError = false) }
            val result = try {
                repository.register(state.email, state.password, state.displayName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e)
            }
            result.fold(
                onSuccess = {
                    startCooldown()
                    _uiState.update {
                        it.copy(
                            loading = false,
                            message = "Код отправлен повторно",
                            messageIsError = false,
                        )
                    }
                },
                onFailure = { error ->
                    if ((error as? ApiException)?.code == "rate_limited") {
                        startCooldown((error as ApiException).retryAfterSeconds ?: 60)
                    }
                    _uiState.update {
                        it.copy(loading = false, message = error.toUserMessage(), messageIsError = true)
                    }
                },
            )
        }
    }

    fun resendResetCode() {
        val state = _uiState.value
        if (state.loading || state.cooldownSeconds > 0) return
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, message = null, messageIsError = false) }
            val result = try {
                repository.requestPasswordReset(state.email)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e)
            }
            result.fold(
                onSuccess = {
                    startCooldown()
                    _uiState.update {
                        it.copy(
                            loading = false,
                            screen = AuthScreen.RESET_CONFIRM,
                            message = "Код отправлен повторно",
                            messageIsError = false,
                        )
                    }
                },
                onFailure = { error ->
                    if ((error as? ApiException)?.code == "rate_limited") {
                        startCooldown((error as ApiException).retryAfterSeconds ?: 60)
                    }
                    _uiState.update {
                        it.copy(loading = false, message = error.toUserMessage(), messageIsError = true)
                    }
                },
            )
        }
    }

    fun signInWithYandex(accessToken: String) {
        if (!repository.yandexEnabled) {
            _uiState.update { it.copy(message = "Вход через Yandex ID не настроен", messageIsError = true) }
            return
        }
        if (accessToken.isBlank()) {
            _uiState.update { it.copy(message = "Яндекс не вернул токен", messageIsError = true) }
            return
        }
        submitAuth { repository.signInWithYandex(accessToken) }
    }

    fun onYandexError(message: String) {
        _uiState.update {
            it.copy(message = message, messageIsError = true, loading = false)
        }
    }

    fun onYandexCancelled() {
        _uiState.update { it.copy(loading = false) }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            _uiState.value = AuthUiState(
                setupRequired = !repository.isConfigured,
                yandexEnabled = repository.yandexEnabled,
            )
        }
    }

    private fun submitAuth(
        successScreen: AuthScreen? = null,
        successMessage: String? = null,
        block: suspend () -> Result<Unit>,
    ) {
        val current = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, message = null, messageIsError = false) }
            val result = try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e)
            }
            val error = result.exceptionOrNull()
            if (error == null) {
                when (current.screen) {
                    AuthScreen.REGISTER -> {
                        startCooldown()
                        _uiState.update {
                            it.copy(
                                loading = false,
                                screen = AuthScreen.VERIFY,
                                message = "Код отправлен на ${current.email}",
                                messageIsError = false,
                                cooldownSeconds = it.cooldownSeconds,
                            )
                        }
                    }
                    AuthScreen.VERIFY, AuthScreen.LOGIN -> {
                        _uiState.update { it.copy(loading = false, message = null) }
                    }
                    AuthScreen.RESET_REQUEST -> {
                        startCooldown()
                        _uiState.update {
                            it.copy(
                                loading = false,
                                screen = AuthScreen.RESET_CONFIRM,
                                message = "Если email зарегистрирован, код отправлен",
                                messageIsError = false,
                            )
                        }
                    }
                    AuthScreen.RESET_CONFIRM -> {
                        _uiState.update {
                            it.copy(
                                loading = false,
                                screen = AuthScreen.LOGIN,
                                message = "Пароль изменён — войдите",
                                messageIsError = false,
                                password = "",
                                code = "",
                                newPassword = "",
                            )
                        }
                    }
                }
                if (successScreen != null && current.screen != successScreen) {
                    _uiState.update {
                        it.copy(screen = successScreen, message = successMessage, messageIsError = false)
                    }
                } else if (successMessage != null) {
                    _uiState.update { it.copy(message = successMessage, messageIsError = false) }
                }
            } else {
                val api = error as? ApiException
                val code = api?.code
                val message = error.toUserMessage()
                if (current.screen == AuthScreen.LOGIN && code == "email_not_verified") {
                    startCooldown()
                    _uiState.update {
                        it.copy(
                            loading = false,
                            screen = AuthScreen.VERIFY,
                            message = "Email не подтверждён — введите код из письма",
                            messageIsError = false,
                        )
                    }
                } else {
                    if (code == "rate_limited") startCooldown(api?.retryAfterSeconds ?: 60)
                    _uiState.update {
                        it.copy(loading = false, message = message, messageIsError = true)
                    }
                }
            }
        }
    }

    private fun startCooldown(seconds: Int = 60) {
        cooldownJob?.cancel()
        _uiState.update { it.copy(cooldownSeconds = seconds) }
        cooldownJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                delay(1_000)
                remaining--
                _uiState.update { it.copy(cooldownSeconds = remaining) }
            }
        }
    }
}
