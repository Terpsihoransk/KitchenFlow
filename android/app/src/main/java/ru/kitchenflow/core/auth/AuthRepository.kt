package ru.kitchenflow.core.auth

import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val account: Flow<Account?>
    val isConfigured: Boolean
    val yandexEnabled: Boolean

    suspend fun register(email: String, password: String, displayName: String?): Result<Unit>
    suspend fun verifyEmail(email: String, code: String): Result<Unit>
    suspend fun login(email: String, password: String): Result<Unit>
    suspend fun requestPasswordReset(email: String): Result<Unit>
    suspend fun confirmPasswordReset(email: String, code: String, newPassword: String): Result<Unit>
    suspend fun signInWithYandex(accessToken: String): Result<Unit>
    suspend fun signOut()
}
