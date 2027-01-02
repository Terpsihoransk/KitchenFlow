package ru.kitchenflow.core.network

import javax.inject.Inject
import javax.inject.Singleton
import ru.kitchenflow.BuildConfig

@Singleton
class ApiConfig @Inject constructor() {
    val baseUrl: String = BuildConfig.API_BASE_URL.trim().trimEnd('/')
    val isConfigured: Boolean get() = baseUrl.isNotBlank()
    val yandexClientId: String = BuildConfig.YANDEX_CLIENT_ID.trim()
    val yandexEnabled: Boolean get() = yandexClientId.isNotBlank()

    companion object {
        const val YANDEX_OAUTH_HOST = "oauth.yandex.ru"
    }
}
