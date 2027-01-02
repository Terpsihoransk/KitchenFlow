package ru.kitchenflow.core.network

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

interface AuthApi {
    suspend fun register(email: String, password: String, displayName: String?): RegisterResponseDto
    suspend fun verify(email: String, code: String): TokenPairDto
    suspend fun login(email: String, password: String): TokenPairDto
    suspend fun requestPasswordReset(email: String)
    suspend fun confirmPasswordReset(email: String, code: String, newPassword: String)
    suspend fun refresh(refreshToken: String): TokenPairDto
    suspend fun logout(accessToken: String?, refreshToken: String?)
    suspend fun yandex(accessToken: String): TokenPairDto
}

@Singleton
class BackendAuthApi @Inject constructor(
    private val transport: HttpTransport,
    private val json: Json,
) : AuthApi {

    override suspend fun register(
        email: String,
        password: String,
        displayName: String?,
    ): RegisterResponseDto {
        val body = buildJsonObject {
            put("email", email)
            put("password", password)
            if (!displayName.isNullOrBlank()) put("display_name", displayName)
        }
        return decode(post("/api/v1/auth/email/register", body), RegisterResponseDto.serializer())
    }

    override suspend fun verify(email: String, code: String): TokenPairDto {
        val body = buildJsonObject {
            put("email", email)
            put("code", code)
        }
        return decode(post("/api/v1/auth/email/verify", body), TokenPairDto.serializer())
    }

    override suspend fun login(email: String, password: String): TokenPairDto {
        val body = buildJsonObject {
            put("email", email)
            put("password", password)
        }
        return decode(post("/api/v1/auth/email/login", body), TokenPairDto.serializer())
    }

    override suspend fun requestPasswordReset(email: String) {
        val body = buildJsonObject { put("email", email) }
        expectSuccess(post("/api/v1/auth/email/reset/request", body))
    }

    override suspend fun confirmPasswordReset(email: String, code: String, newPassword: String) {
        val body = buildJsonObject {
            put("email", email)
            put("code", code)
            put("new_password", newPassword)
        }
        expectSuccess(post("/api/v1/auth/email/reset/confirm", body))
    }

    override suspend fun refresh(refreshToken: String): TokenPairDto {
        val body = buildJsonObject { put("refresh_token", refreshToken) }
        return decode(post("/api/v1/auth/refresh", body), TokenPairDto.serializer())
    }

    override suspend fun logout(accessToken: String?, refreshToken: String?) {
        val body = buildJsonObject {
            if (!refreshToken.isNullOrBlank()) put("refresh_token", refreshToken)
        }
        expectSuccess(
            transport.execute(
                transport.newJsonRequest(
                    method = "POST",
                    path = "/api/v1/auth/logout",
                    body = body,
                    token = accessToken?.takeIf { it.isNotBlank() },
                ),
            ),
        )
    }

    override suspend fun yandex(accessToken: String): TokenPairDto {
        val body = buildJsonObject { put("access_token", accessToken) }
        return decode(post("/api/v1/auth/yandex", body), TokenPairDto.serializer())
    }

    private suspend fun post(path: String, body: kotlinx.serialization.json.JsonElement): HttpResponse =
        transport.execute(transport.newJsonRequest("POST", path, body))

    private fun expectSuccess(response: HttpResponse) {
        if (!response.isSuccessful) throw response.toApiException(json)
    }

    private fun <T> decode(
        response: HttpResponse,
        serializer: kotlinx.serialization.KSerializer<T>,
    ): T {
        expectSuccess(response)
        return runCatching { json.decodeFromString(serializer, response.text()) }
            .getOrElse { throw ApiException(response.status, "invalid_response", "Сервер вернул непонятный ответ") }
    }
}
