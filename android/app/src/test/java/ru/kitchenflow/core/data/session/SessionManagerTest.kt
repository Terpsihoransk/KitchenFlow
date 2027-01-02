package ru.kitchenflow.core.data.session

import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kitchenflow.core.network.ApiException
import ru.kitchenflow.core.network.AuthApi
import ru.kitchenflow.core.network.RegisterResponseDto
import ru.kitchenflow.core.network.TokenPairDto
import ru.kitchenflow.core.network.UserDto
import ru.kitchenflow.core.data.session.SessionCleanup

class SessionManagerTest {
    private val key = SecretKeySpec(ByteArray(32) { 7 }, "AES")

    @Test
    fun `aes gcm cipher round trips and detects tampering`() {
        val cipher = AesGcmTokenCipher { key }
        val encrypted = cipher.encrypt("secret-token-value")
        assertFalse(encrypted.contains("secret-token-value"))
        assertEquals("secret-token-value", cipher.decrypt(encrypted))
        val tampered = encrypted.dropLast(2) + if (encrypted.endsWith("A")) "BB" else "AA"
        assertTrue(runCatching { cipher.decrypt(tampered) }.isFailure)
    }

    @Test
    fun `sessions are stored encrypted`() {
        val cipher = AesGcmTokenCipher { key }
        val store = InMemorySessionStore(cipher)
        val session = sampleSession("access-1", "refresh-1")
        runBlocking { store.save(session) }

        assertFalse(store.rawValue.contains("access-1"))
        assertFalse(store.rawValue.contains("refresh-1"))
        assertEquals("access-1", runBlocking { store.read() }?.accessToken)
    }

    @Test
    fun `concurrent refreshes share one request`() = runBlocking {
        val store = InMemorySessionStore(AesGcmTokenCipher { key })
        store.save(sampleSession("old-access", "refresh-1"))
        val api = FakeAuthApi(refreshDelayMs = 50)
        val manager = SessionManager(store, api, FakeCleanup())

        val results = (1..5).map {
            async { manager.refreshAfterUnauthorized("old-access") }
        }.awaitAll()

        assertEquals(1, api.refreshCalls)
        assertTrue(results.all { it is RefreshResult.Refreshed })
        assertTrue(results.all { (it as RefreshResult.Refreshed).accessToken == "new-access" })
        assertEquals("new-access", store.read()?.accessToken)
        assertEquals("new-refresh", store.read()?.refreshToken)
    }

    @Test
    fun `failed refresh with unauthorized clears session`() = runBlocking {
        val store = InMemorySessionStore(AesGcmTokenCipher { key })
        store.save(sampleSession("old-access", "bad-refresh"))
        val api = FakeAuthApi(refreshError = ApiException(401, "unauthorized", "expired"))
        val manager = SessionManager(store, api, FakeCleanup())

        val result = manager.refreshAfterUnauthorized("old-access")

        assertEquals(RefreshResult.Unauthorized, result)
        assertNull(store.read())
    }

    @Test
    fun `network refresh error keeps session`() = runBlocking {
        val store = InMemorySessionStore(AesGcmTokenCipher { key })
        store.save(sampleSession("old-access", "refresh-1"))
        val api = FakeAuthApi(refreshError = ApiException(null, "network_error", "offline"))
        val manager = SessionManager(store, api, FakeCleanup())

        val result = manager.refreshAfterUnauthorized("old-access")

        assertTrue(result is RefreshResult.Failed)
        assertEquals("old-access", store.read()?.accessToken)
    }

    private fun sampleSession(access: String, refresh: String) = Session(
        accessToken = access,
        refreshToken = refresh,
        expiresAt = "2027-01-02T12:15:00Z",
        user = UserDto(
            id = "u1",
            email = "a@example.com",
            displayName = "Аня",
            emailVerified = true,
        ),
    )

    private class FakeCleanup : SessionCleanup {
        var cleared = false
        override suspend fun clearLocalUserData() {
            cleared = true
        }
    }

    private class InMemorySessionStore(private val cipher: TokenCipher) : SessionStore {
        var rawValue: String = ""
        private val state = MutableStateFlow<Session?>(null)
        override val session: Flow<Session?> = state

        override suspend fun read(): Session? = state.value

        override suspend fun save(session: Session) {
            rawValue = cipher.encrypt(session.accessToken + "|" + session.refreshToken)
            state.value = session
        }

        override suspend fun clear() {
            rawValue = ""
            state.value = null
        }
    }

    private class FakeAuthApi(
        private val refreshDelayMs: Long = 0,
        private val refreshError: ApiException? = null,
    ) : AuthApi {
        var refreshCalls = 0
            private set

        override suspend fun refresh(refreshToken: String): TokenPairDto {
            refreshCalls++
            if (refreshDelayMs > 0) delay(refreshDelayMs)
            refreshError?.let { throw it }
            if (refreshToken == "bad-refresh") {
                throw ApiException(401, "unauthorized", "expired")
            }
            return TokenPairDto(
                accessToken = "new-access",
                refreshToken = "new-refresh",
                expiresAt = "2027-01-02T12:30:00Z",
                user = UserDto(id = "u1", email = "a@example.com", displayName = "Аня"),
            )
        }

        override suspend fun register(email: String, password: String, displayName: String?): RegisterResponseDto =
            error("unused")

        override suspend fun verify(email: String, code: String): TokenPairDto = error("unused")
        override suspend fun login(email: String, password: String): TokenPairDto = error("unused")
        override suspend fun requestPasswordReset(email: String) = Unit
        override suspend fun confirmPasswordReset(email: String, code: String, newPassword: String) = Unit
        override suspend fun logout(accessToken: String?, refreshToken: String?) = Unit
        override suspend fun yandex(accessToken: String): TokenPairDto = error("unused")
    }
}
