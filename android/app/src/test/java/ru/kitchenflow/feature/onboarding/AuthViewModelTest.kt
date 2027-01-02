package ru.kitchenflow.feature.onboarding

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.kitchenflow.core.auth.Account
import ru.kitchenflow.core.auth.AuthRepository
import ru.kitchenflow.core.network.ApiException

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `email not verified moves login to code confirmation`() = runTest(dispatcher) {
        val repository = FakeAuthRepository()
        repository.loginResult = Result.failure(
            ApiException(403, "email_not_verified", "email not verified"),
        )
        val vm = AuthViewModel(repository)
        vm.setEmail("a@example.com")
        vm.setPassword("password123")
        vm.submit()
        runCurrent()

        assertEquals(AuthScreen.VERIFY, vm.uiState.value.screen)
        assertFalse(vm.uiState.value.loading)
        assertEquals("a@example.com", vm.uiState.value.email)
        assertTrue(vm.uiState.value.cooldownSeconds > 0)
    }

    @Test
    fun `register success switches to verification with cooldown`() = runTest(dispatcher) {
        val repository = FakeAuthRepository()
        val vm = AuthViewModel(repository)
        vm.switchScreen(AuthScreen.REGISTER)
        vm.setEmail("new@example.com")
        vm.setPassword("password123")
        vm.setDisplayName("Аня")
        vm.submit()
        runCurrent()

        assertEquals(AuthScreen.VERIFY, vm.uiState.value.screen)
        assertEquals("new@example.com", repository.registeredEmail)
        assertTrue(vm.uiState.value.message?.contains("Код отправлен") == true)
        assertFalse(vm.uiState.value.messageIsError)
    }

    @Test
    fun `rate limited response starts retry-after cooldown`() = runTest(dispatcher) {
        val repository = FakeAuthRepository()
        repository.resetResult = Result.failure(
            ApiException(429, "rate_limited", "slow down", retryAfterSeconds = 12),
        )
        val vm = AuthViewModel(repository)
        vm.switchScreen(AuthScreen.RESET_REQUEST)
        vm.setEmail("a@example.com")
        vm.submit()
        runCurrent()

        assertEquals(AuthScreen.RESET_REQUEST, vm.uiState.value.screen)
        assertEquals(12, vm.uiState.value.cooldownSeconds)
        assertTrue(vm.uiState.value.messageIsError)
    }

    @Test
    fun `unconfigured server exposes setup state and yandex flag`() {
        val vm = AuthViewModel(FakeAuthRepository(configured = false, yandex = false))
        assertTrue(vm.uiState.value.setupRequired)
        assertFalse(vm.uiState.value.yandexEnabled)
    }

    private class FakeAuthRepository(
        private val configured: Boolean = true,
        private val yandex: Boolean = true,
    ) : AuthRepository {
        private val accountState = MutableStateFlow<Account?>(null)
        override val account: Flow<Account?> = accountState
        override val isConfigured: Boolean = configured
        override val yandexEnabled: Boolean = yandex
        var registeredEmail: String? = null
        var loginResult: Result<Unit> = Result.success(Unit)
        var resetResult: Result<Unit> = Result.success(Unit)

        override suspend fun register(email: String, password: String, displayName: String?): Result<Unit> {
            registeredEmail = email
            return Result.success(Unit)
        }

        override suspend fun verifyEmail(email: String, code: String): Result<Unit> = Result.success(Unit)
        override suspend fun login(email: String, password: String): Result<Unit> = loginResult
        override suspend fun requestPasswordReset(email: String): Result<Unit> = resetResult
        override suspend fun confirmPasswordReset(email: String, code: String, newPassword: String): Result<Unit> =
            Result.success(Unit)
        override suspend fun signInWithYandex(accessToken: String): Result<Unit> = Result.success(Unit)
        override suspend fun signOut() {
            accountState.value = null
        }
    }
}
