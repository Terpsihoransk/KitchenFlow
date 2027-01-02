package ru.kitchenflow.core.data.session

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.kitchenflow.core.auth.Account
import ru.kitchenflow.core.network.ApiException
import ru.kitchenflow.core.network.AuthApi
import ru.kitchenflow.core.network.RegisterResponseDto

sealed interface RefreshResult {
    data class Refreshed(val accessToken: String) : RefreshResult
    data object Unauthorized : RefreshResult
    data class Failed(val error: ApiException) : RefreshResult
}

interface SessionCleanup {
    suspend fun clearLocalUserData()
}

@Singleton
class SessionManager @Inject constructor(
    private val store: SessionStore,
    private val authApi: AuthApi,
    private val cleanup: SessionCleanup,
) {
    private val refreshMutex = Mutex()

    val session: Flow<Session?> = store.session
    val account: Flow<Account?> = store.session
        .map { it?.user?.toAccount() }
        .distinctUntilChanged()

    suspend fun currentSession(): Session? = store.read()

    suspend fun currentUserId(): String? = store.read()?.user?.id

    suspend fun register(email: String, password: String, displayName: String?): RegisterResponseDto =
        authApi.register(email, password, displayName)

    suspend fun verifyEmail(email: String, code: String) {
        val pair = authApi.verify(email, code)
        store.save(pair.toSession())
    }

    suspend fun login(email: String, password: String) {
        val pair = authApi.login(email, password)
        store.save(pair.toSession())
    }

    suspend fun requestPasswordReset(email: String) = authApi.requestPasswordReset(email)

    suspend fun confirmPasswordReset(email: String, code: String, newPassword: String) =
        authApi.confirmPasswordReset(email, code, newPassword)

    suspend fun loginWithYandex(accessToken: String) {
        val pair = authApi.yandex(accessToken)
        store.save(pair.toSession())
    }

    suspend fun logout() {
        val current = store.read()
        store.clear()
        cleanup.clearLocalUserData()
        try {
            if (current != null) {
                authApi.logout(current.accessToken, current.refreshToken)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Локальный выход должен работать и без сети.
        }
    }

    suspend fun clearSession() {
        store.clear()
        cleanup.clearLocalUserData()
    }

    /**
     * Обновляет access-токен один раз на всех: если другой запрос уже обновил токен,
     * возвращает новый токен без повторного refresh.
     */
    suspend fun refreshAfterUnauthorized(failedAccessToken: String): RefreshResult =
        refreshMutex.withLock {
            val current = store.read() ?: return@withLock RefreshResult.Unauthorized
            if (current.accessToken != failedAccessToken) {
                return@withLock RefreshResult.Refreshed(current.accessToken)
            }
            try {
                val pair = authApi.refresh(current.refreshToken)
                store.save(pair.toSession())
                RefreshResult.Refreshed(pair.accessToken)
            } catch (e: ApiException) {
                if (e.status == 401 || e.status == 403) {
                    store.clear()
                    cleanup.clearLocalUserData()
                    RefreshResult.Unauthorized
                } else {
                    RefreshResult.Failed(e)
                }
            }
        }
}
