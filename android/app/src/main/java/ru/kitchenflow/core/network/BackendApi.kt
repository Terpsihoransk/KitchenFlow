package ru.kitchenflow.core.network

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import ru.kitchenflow.core.data.session.RefreshResult
import ru.kitchenflow.core.data.session.SessionManager

@Singleton
class BackendApi @Inject constructor(
    private val transport: HttpTransport,
    private val sessionManager: SessionManager,
    private val json: Json,
) {
    suspend fun getSync(): SyncSnapshotDto {
        val response = authorizedResponse { token ->
            transport.newJsonRequest("GET", "/api/v1/sync", token = token)
        }
        return decode(response, SyncSnapshotDto.serializer())
    }

    suspend fun getInvites(): InviteListsDto {
        val response = authorizedResponse { token ->
            transport.newJsonRequest("GET", "/api/v1/invites", token = token)
        }
        return decode(response, InviteListsDto.serializer())
    }

    suspend fun createInvite(
        entityType: String,
        entityId: String,
        toEmail: String,
        role: String,
    ): InviteDto {
        val body = buildJsonObject {
            put("entity_type", entityType)
            put("entity_id", entityId)
            put("to_email", toEmail)
            put("role", role)
        }
        val response = authorizedResponse { token ->
            transport.newJsonRequest("POST", "/api/v1/invites", body, token)
        }
        return decode(response, InviteDto.serializer())
    }

    suspend fun acceptInvite(id: String): InviteDto =
        inviteAction("accept", id)

    suspend fun declineInvite(id: String): InviteDto =
        inviteAction("decline", id)

    suspend fun cancelInvite(id: String): InviteDto =
        inviteAction("cancel", id)

    private suspend fun inviteAction(action: String, id: String): InviteDto {
        val response = authorizedResponse { token ->
            transport.newRequest("POST", "/api/v1/invites/$id/$action", token = token)
        }
        return decode(response, InviteDto.serializer())
    }

    suspend fun updateMemberRole(
        entityType: String,
        entityId: String,
        userId: String,
        role: String,
    ): MembershipDto {
        val body = buildJsonObject { put("role", role) }
        val response = authorizedResponse { token ->
            transport.newJsonRequest(
                "PATCH",
                "/api/v1/memberships/$entityType/$entityId/$userId",
                body,
                token,
            )
        }
        return decode(response, MembershipDto.serializer())
    }

    suspend fun removeMember(entityType: String, entityId: String, userId: String) {
        val response = authorizedResponse { token ->
            transport.newRequest(
                "DELETE",
                "/api/v1/memberships/$entityType/$entityId/$userId",
                token = token,
            )
        }
        ensureSuccess(response)
    }

    suspend fun leave(entityType: String, entityId: String) {
        val response = authorizedResponse { token ->
            transport.newRequest(
                "POST",
                "/api/v1/memberships/$entityType/$entityId/leave",
                token = token,
            )
        }
        ensureSuccess(response)
    }

    suspend fun executeMutation(method: String, path: String, bodyJson: String?): String? {
        val body = bodyJson?.toRequestBody(HttpTransport.JSON_MEDIA)
        val response = authorizedResponse { token ->
            transport.newRequest(method, path, body, token)
        }
        ensureSuccess(response)
        return response.text().takeIf { it.isNotBlank() }
    }

    suspend fun uploadPhoto(recipeId: String, jpeg: ByteArray): Long {
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                "photo.jpg",
                jpeg.toRequestBody("image/jpeg".toMediaType()),
            )
            .build()
        val response = authorizedResponse { token ->
            transport.newRequest(
                method = "PUT",
                path = "/api/v1/recipes/$recipeId/photo",
                body = multipart,
                token = token,
            )
        }
        val dto = decode(response, RecipePhotoDto.serializer())
        return dto.photoVersion
    }

    suspend fun deletePhoto(recipeId: String) {
        val response = authorizedResponse { token ->
            transport.newRequest(
                method = "DELETE",
                path = "/api/v1/recipes/$recipeId/photo",
                token = token,
            )
        }
        ensureSuccess(response)
    }

    suspend fun loadPhoto(recipeId: String, version: Long): ByteArray? {
        val response = authorizedResponse { token ->
            transport.newRequest(
                method = "GET",
                path = "/api/v1/recipes/$recipeId/photo?v=$version",
                token = token,
                accept = "image/jpeg",
            )
        }
        if (response.status == 404) return null
        ensureSuccess(response)
        return response.body
    }

    suspend fun consumeEvents(
        onConnected: () -> Unit,
        onChanged: suspend () -> Unit,
    ) {
        val session = sessionManager.currentSession()
            ?: throw ApiException(401, "unauthorized", "Требуется вход")
        try {
            streamEvents(session.accessToken, onConnected, onChanged)
        } catch (e: ApiException) {
            if (e.status != 401) throw e
            when (val refreshed = sessionManager.refreshAfterUnauthorized(session.accessToken)) {
                is RefreshResult.Refreshed -> {
                    try {
                        streamEvents(refreshed.accessToken, onConnected, onChanged)
                    } catch (second: ApiException) {
                        if (second.status == 401) {
                            sessionManager.clearSession()
                            throw ApiException(401, "unauthorized", "Сессия истекла — войдите снова")
                        }
                        throw second
                    }
                }
                RefreshResult.Unauthorized -> throw ApiException(
                    401,
                    "unauthorized",
                    "Сессия истекла — войдите снова",
                )
                is RefreshResult.Failed -> throw refreshed.error
            }
        }
    }

    private suspend fun streamEvents(
        token: String,
        onConnected: () -> Unit,
        onChanged: suspend () -> Unit,
    ) {
        val request = transport.newRequest(
            method = "GET",
            path = "/api/v1/events",
            token = token,
            accept = "text/event-stream",
        )
        transport.streamEvents(request, onConnected, onChanged)
    }

    private suspend fun authorizedResponse(build: (String) -> okhttp3.Request): HttpResponse {
        val session = sessionManager.currentSession()
            ?: throw ApiException(401, "unauthorized", "Требуется вход")
        val response = executeCatching(build(session.accessToken))
        if (response.status != 401) return response
        return when (val refreshed = sessionManager.refreshAfterUnauthorized(session.accessToken)) {
            is RefreshResult.Refreshed -> {
                val retried = executeCatching(build(refreshed.accessToken))
                if (retried.status == 401) {
                    sessionManager.clearSession()
                    throw ApiException(401, "unauthorized", "Сессия истекла — войдите снова")
                }
                retried
            }
            RefreshResult.Unauthorized -> throw ApiException(
                401,
                "unauthorized",
                "Сессия истекла — войдите снова",
            )
            is RefreshResult.Failed -> throw refreshed.error
        }
    }

    private suspend fun executeCatching(request: okhttp3.Request): HttpResponse =
        try {
            transport.execute(request)
        } catch (e: CancellationException) {
            throw e
        }

    private fun ensureSuccess(response: HttpResponse) {
        if (!response.isSuccessful) throw response.toApiException(json)
    }

    private fun <T> decode(
        response: HttpResponse,
        serializer: kotlinx.serialization.KSerializer<T>,
    ): T {
        ensureSuccess(response)
        return runCatching { json.decodeFromString(serializer, response.text()) }
            .getOrElse {
                throw ApiException(response.status, "invalid_response", "Сервер вернул непонятный ответ")
            }
    }
}
