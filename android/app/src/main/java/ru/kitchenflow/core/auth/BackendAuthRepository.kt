package ru.kitchenflow.core.auth

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import ru.kitchenflow.core.data.session.SessionManager
import ru.kitchenflow.core.network.ApiConfig

@Singleton
class BackendAuthRepository @Inject constructor(
    private val sessionManager: SessionManager,
    private val apiConfig: ApiConfig,
) : AuthRepository {

    override val account: Flow<Account?> = sessionManager.account

    override val isConfigured: Boolean = apiConfig.isConfigured

    override val yandexEnabled: Boolean = apiConfig.isConfigured && apiConfig.yandexEnabled

    override suspend fun register(email: String, password: String, displayName: String?): Result<Unit> =
        runCatching {
            sessionManager.register(email.trim().lowercase(), password, displayName?.trim()?.takeIf { it.isNotBlank() })
            Unit
        }

    override suspend fun verifyEmail(email: String, code: String): Result<Unit> =
        runCatching {
            sessionManager.verifyEmail(email.trim().lowercase(), code.trim())
        }

    override suspend fun login(email: String, password: String): Result<Unit> =
        runCatching {
            sessionManager.login(email.trim().lowercase(), password)
        }

    override suspend fun requestPasswordReset(email: String): Result<Unit> =
        runCatching {
            sessionManager.requestPasswordReset(email.trim().lowercase())
        }

    override suspend fun confirmPasswordReset(
        email: String,
        code: String,
        newPassword: String,
    ): Result<Unit> = runCatching {
        sessionManager.confirmPasswordReset(email.trim().lowercase(), code.trim(), newPassword)
    }

    override suspend fun signInWithYandex(accessToken: String): Result<Unit> =
        runCatching {
            sessionManager.loginWithYandex(accessToken)
        }

    override suspend fun signOut() {
        sessionManager.logout()
    }
}
