package ru.kitchenflow.core.network

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiModelsTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    @Test
    fun `sync snapshot decodes all entities and awaiting status`() {
        val raw = """
            {
              "server_time":"2027-01-02T12:00:00Z",
              "recipes":[{
                "id":"00000000-0000-0000-0000-000000000001",
                "owner_id":"00000000-0000-0000-0000-0000000000aa",
                "title":"Борщ","dish_group":"SOUP","servings":4,"tags":["Обед"],
                "description":"","payload":{"ingredients":[],"steps":[],"notes":[]},
                "photo_version":3,"deleted":false,"revision":7,
                "created_at":"2027-01-02T10:00:00Z","updated_at":"2027-01-02T11:00:00Z",
                "role":"editor","migration_status":"awaiting"
              }],
              "lists":[{"id":"00000000-0000-0000-0000-000000000002","owner_id":"owner",
                "title":"Покупки","period_start":"2027-01-04","period_end":"2027-01-10",
                "status":"ACTIVE","deleted":false,"revision":1,
                "created_at":"2027-01-02T10:00:00Z","updated_at":"2027-01-02T10:00:00Z","role":"owner"}],
              "list_items":[{"id":"item1","list_id":"list1","name":"Хлеб","normalized_name":"хлеб",
                "unit":"PIECE","checked":false,"note":"","category":"BAKERY",
                "sources":[{"type":"MANUAL","id":"manual","title":"Вручную","colorIndex":7}],
                "removed_by_user":false,"sort_order":0,"deleted":false,"revision":1,
                "created_at":"2027-01-02T10:00:00Z","updated_at":"2027-01-02T10:00:00Z"}],
              "base_baskets":[],"base_items":[],
              "plans":[{"id":"plan1","owner_id":"owner","title":"Неделя","start_date":"2027-01-04",
                "end_date":"2027-01-10","deleted":false,"revision":1,
                "created_at":"2027-01-02T10:00:00Z","updated_at":"2027-01-02T10:00:00Z","role":"owner"}],
              "plan_entries":[{"id":"entry1","plan_id":"plan1","date":"2027-01-04","slot":"LUNCH",
                "recipe_id":"r1","recipe_title":"Борщ","dish_group":"SOUP","servings":2,
                "minutes":30,"ingredient_count":4,"deleted":false,"revision":1,
                "created_at":"2027-01-02T10:00:00Z","updated_at":"2027-01-02T10:00:00Z"}],
              "memberships":[{"entity_type":"recipe","entity_id":"r1","user_id":"u1",
                "email":"a@example.com","display_name":"Аня","role":"owner",
                "created_at":"2027-01-02T10:00:00Z","updated_at":"2027-01-02T10:00:00Z"}]
            }
        """.trimIndent()

        val snapshot = json.decodeFromString(SyncSnapshotDto.serializer(), raw)

        assertEquals("2027-01-02T12:00:00Z", snapshot.serverTime)
        assertEquals("Борщ", snapshot.recipes.single().title)
        assertEquals("awaiting", snapshot.recipes.single().migrationStatus)
        assertEquals(3L, snapshot.recipes.single().photoVersion)
        assertEquals("Хлеб", snapshot.listItems.single().name)
        assertEquals("MANUAL", snapshot.listItems.single().sources.single()["type"]?.toString()?.trim('"'))
        assertEquals("entry1", snapshot.planEntries.single().id)
        assertEquals("Аня", snapshot.memberships.single().displayName)
        assertEquals(null, snapshot.lists.single().migrationStatus)
    }

    @Test
    fun `token pair and invites decode`() {
        val pair = json.decodeFromString(
            TokenPairDto.serializer(),
            """{"access_token":"a","refresh_token":"r","token_type":"Bearer","expires_in":900,"expires_at":"2027-01-02T12:15:00Z","user":{"id":"u1","email":"a@example.com","display_name":"Аня","email_verified":true,"created_at":"2027-01-02T10:00:00Z"}}""",
        )
        assertEquals("a", pair.accessToken)
        assertEquals("Аня", pair.user.displayName)

        val invites = json.decodeFromString(
            InviteListsDto.serializer(),
            """{"incoming":[{"id":"i1","entity_type":"list","entity_id":"l1","from_user_id":"u2","from_email":"b@example.com","from_display_name":"Максим","to_email":"a@example.com","role":"editor","status":"pending","expires_at":"2027-01-16T10:00:00Z","created_at":"2027-01-02T10:00:00Z","updated_at":"2027-01-02T10:00:00Z"}],"sent":[]}""",
        )
        assertEquals("i1", invites.incoming.single().id)
        assertTrue(invites.sent.isEmpty())
    }

    @Test
    fun `error response maps to user friendly message`() {
        val response = HttpResponse(
            status = 429,
            body = """{"code":"rate_limited","message":"try later"}""".toByteArray(),
            contentType = "application/json",
            retryAfterSeconds = 42,
        )
        val error = response.toApiException(json)
        assertEquals("rate_limited", error.code)
        assertEquals(42, error.retryAfterSeconds)
        assertEquals("Слишком часто. Повторите через 42 с", error.userMessage())

        val awaiting = HttpResponse(
            status = 409,
            body = """{"code":"migration_awaiting","message":"read only"}""".toByteArray(),
            contentType = "application/json",
            retryAfterSeconds = null,
        ).toApiException(json)
        assertEquals("Ждёт переезда других участников — доступно только чтение", awaiting.userMessage())

        val photo = HttpResponse(
            status = 422,
            body = """{"code":"photo_too_large","message":"photo must be at most 1 MB"}""".toByteArray(),
            contentType = "application/json",
            retryAfterSeconds = null,
        ).toApiException(json)
        assertEquals("Фото больше 1 МиБ — выберите другое", photo.userMessage())

        val unknown = ApiException(500, "internal_error", "boom")
        assertTrue(unknown.userMessage().isNotBlank())
        assertNull(ApiException(500, "internal_error", "").retryAfterSeconds)
    }
}
