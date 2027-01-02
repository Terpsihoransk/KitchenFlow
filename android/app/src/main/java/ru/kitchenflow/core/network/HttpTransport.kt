package ru.kitchenflow.core.network

import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody

data class HttpResponse(
    val status: Int,
    val body: ByteArray,
    val contentType: String?,
    val retryAfterSeconds: Int?,
) {
    val isSuccessful: Boolean get() = status in 200..299
    fun text(): String = body.decodeToString()
}

@Singleton
class HttpTransport @Inject constructor(
    private val client: OkHttpClient,
    private val json: Json,
    private val config: ApiConfig,
) {
    fun newRequest(
        method: String,
        path: String,
        body: RequestBody? = null,
        token: String? = null,
        accept: String? = "application/json",
    ): Request {
        if (!config.isConfigured) {
            throw ApiException(null, "not_configured", "Адрес сервера не настроен")
        }
        val builder = Request.Builder().url(config.baseUrl + path)
        if (token != null) builder.header("Authorization", "Bearer $token")
        if (accept != null) builder.header("Accept", accept)
        val requestBody = body ?: if (method == "POST" || method == "PUT" || method == "PATCH") {
            ByteArray(0).toRequestBody(null)
        } else {
            null
        }
        builder.method(method, requestBody)
        return builder.build()
    }

    fun newJsonRequest(
        method: String,
        path: String,
        body: JsonElement? = null,
        token: String? = null,
        accept: String? = "application/json",
    ): Request {
        val requestBody = body?.let {
            json.encodeToString(JsonElement.serializer(), it).toRequestBody(JSON_MEDIA)
        }
        return newRequest(method, path, requestBody, token, accept)
    }

    suspend fun execute(request: Request): HttpResponse = withContext(Dispatchers.IO) {
        try {
            client.newCall(request).execute().use { response -> response.toHttpResponse() }
        } catch (e: IOException) {
            throw ApiException(null, "network_error", "Нет соединения с сервером")
        }
    }

    suspend fun streamEvents(
        request: Request,
        onConnected: () -> Unit,
        onChanged: suspend () -> Unit,
    ) = withContext(Dispatchers.IO) {
        val job = currentCoroutineContext()[Job]
        val streamClient = client.newBuilder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .build()
        val call = streamClient.newCall(request)
        val handle = job?.invokeOnCompletion { call.cancel() }
        try {
            call.execute().use { response ->
                if (response.code == 401) {
                    throw ApiException(401, "unauthorized", "Требуется вход")
                }
                if (!response.isSuccessful) {
                    val bytes = response.body?.bytes() ?: ByteArray(0)
                    throw HttpResponse(
                        status = response.code,
                        body = bytes,
                        contentType = response.header("Content-Type"),
                        retryAfterSeconds = response.header("Retry-After")?.trim()?.toIntOrNull(),
                    ).toApiException(json)
                }
                onConnected()
                val source = response.body?.source() ?: return@use
                var eventName: String? = null
                while (currentCoroutineContext().isActive && !source.exhausted()) {
                    val line = source.readUtf8Line() ?: break
                    when {
                        line.startsWith("event:") -> {
                            eventName = line.substringAfter(':').trim()
                        }
                        line.isEmpty() -> {
                            if (eventName == "changed") onChanged()
                            eventName = null
                        }
                    }
                }
            }
        } catch (e: IOException) {
            if (job?.isCancelled == true) throw CancellationException("Отменено")
            throw ApiException(null, "network_error", "Нет соединения с сервером")
        } finally {
            handle?.dispose()
        }
    }

    private fun okhttp3.Response.toHttpResponse(): HttpResponse {
        val bytes = body?.bytes() ?: ByteArray(0)
        return HttpResponse(
            status = code,
            body = bytes,
            contentType = header("Content-Type"),
            retryAfterSeconds = header("Retry-After")?.trim()?.toIntOrNull(),
        )
    }

    companion object {
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}

fun HttpResponse.toApiException(json: Json): ApiException {
    val text = text()
    val dto = runCatching {
        json.decodeFromString(ApiErrorDto.serializer(), text)
    }.getOrNull()
    val fallbackMessage = when (status) {
        401 -> "Требуется вход"
        403 -> "Недостаточно прав"
        404 -> "Не найдено"
        429 -> "Слишком много запросов"
        in 500..599 -> "Ошибка сервера"
        else -> "Ошибка запроса ($status)"
    }
    return ApiException(
        status = status,
        code = dto?.code?.takeIf { it.isNotBlank() } ?: "http_$status",
        message = dto?.message?.takeIf { it.isNotBlank() } ?: fallbackMessage,
        retryAfterSeconds = retryAfterSeconds,
    )
}

fun createOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(30, TimeUnit.SECONDS)
    .writeTimeout(30, TimeUnit.SECONDS)
    .build()
