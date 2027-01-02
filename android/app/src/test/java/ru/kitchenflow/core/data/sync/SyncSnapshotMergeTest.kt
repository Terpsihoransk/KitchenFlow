package ru.kitchenflow.core.data.sync

import java.lang.reflect.Proxy
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kitchenflow.core.data.local.BaseBasketEntity
import ru.kitchenflow.core.data.local.InviteEntity
import ru.kitchenflow.core.data.local.ListEntity
import ru.kitchenflow.core.data.local.ListItemEntity
import ru.kitchenflow.core.data.local.LocalDao
import ru.kitchenflow.core.data.local.MembershipEntity
import ru.kitchenflow.core.data.local.RecipeEntity
import ru.kitchenflow.core.network.InviteDto
import ru.kitchenflow.core.network.InviteListsDto
import ru.kitchenflow.core.network.ListDto
import ru.kitchenflow.core.network.ListItemDto
import ru.kitchenflow.core.network.MembershipDto
import ru.kitchenflow.core.network.RecipeDto
import ru.kitchenflow.core.network.SyncSnapshotDto

class SyncSnapshotMergeTest {
    private val fake = FakeLocalDao()

    @Test
    fun `snapshot keeps pending local changes and applies server data`() = runBlocking {
        fake.recipes["local-pending"] = recipeEntity("local-pending", pending = true, title = "Мой рецепт")
        fake.recipes["remote-old"] = recipeEntity("remote-old", pending = false, title = "Старое имя")
        fake.recipes["removed-remote"] = recipeEntity("removed-remote", pending = false, title = "Удалённый")
        fake.memberships["recipe:local-pending:u1"] =
            membership("recipe", "local-pending", "u1", "owner")

        val snapshot = SyncSnapshotDto(
            recipes = listOf(
                RecipeDto(
                    id = "LOCAL-PENDING",
                    ownerId = "u1",
                    title = "Серверная версия",
                    role = "owner",
                ),
                RecipeDto(id = "remote-old", ownerId = "u1", title = "Новое имя", role = "editor"),
                RecipeDto(id = "remote-awaiting", ownerId = "u1", title = "Общий", role = "owner", migrationStatus = "awaiting"),
            ),
            memberships = listOf(
                MembershipDto(entityType = "recipe", entityId = "remote-old", userId = "u1", role = "editor"),
            ),
        )

        applySnapshotToDao(fake.dao, snapshot, invites = null)

        val kept = fake.recipes["local-pending"]
        assertNotNull(kept)
        assertEquals("Мой рецепт", kept!!.title)
        assertTrue(kept.pending)

        assertEquals("Новое имя", fake.recipes["remote-old"]?.title)
        assertFalse(fake.recipes["remote-old"]!!.pending)
        assertNull(fake.recipes["removed-remote"])
        assertEquals("awaiting", fake.recipes["remote-awaiting"]?.migrationStatus)

        assertTrue(fake.memberships.containsKey("recipe:remote-old:u1"))
        assertEquals("owner", fake.memberships["recipe:local-pending:u1"]?.role)
    }

    @Test
    fun `snapshot keeps pending list and item but replaces synced ones and invites`() = runBlocking {
        fake.lists["local-list"] = listEntity("local-list", pending = true, title = "Мои покупки")
        fake.lists["remote-list"] = listEntity("remote-list", pending = false, title = "Старый список")
        fake.listItems["local-item"] = listItemEntity("local-item", "local-list", pending = true, name = "Хлеб")
        fake.listItems["remote-item"] = listItemEntity("remote-item", "remote-list", pending = false, name = "Молоко")
        fake.invites["incoming:old"] = inviteEntity("incoming", "old")

        val snapshot = SyncSnapshotDto(
            lists = listOf(
                ListDto(id = "local-list", ownerId = "u1", title = "Серверный список", role = "owner"),
                ListDto(id = "remote-list", ownerId = "u1", title = "Новый список", role = "owner"),
            ),
            listItems = listOf(
                ListItemDto(id = "local-item", listId = "local-list", name = "Не хлеб"),
                ListItemDto(id = "remote-item", listId = "remote-list", name = "Кефир"),
                ListItemDto(id = "remote-new", listId = "remote-list", name = "Соль"),
            ),
        )
        val invites = InviteListsDto(
            incoming = listOf(
                InviteDto(id = "i1", entityType = "list", entityId = "remote-list", toEmail = "a@example.com", role = "editor"),
            ),
            sent = listOf(
                InviteDto(id = "i2", entityType = "list", entityId = "remote-list", toEmail = "b@example.com", role = "reader"),
            ),
        )

        applySnapshotToDao(fake.dao, snapshot, invites)

        assertEquals("Мои покупки", fake.lists["local-list"]?.title)
        assertTrue(fake.lists["local-list"]!!.pending)
        assertEquals("Новый список", fake.lists["remote-list"]?.title)
        assertEquals("Хлеб", fake.listItems["local-item"]?.name)
        assertTrue(fake.listItems["local-item"]!!.pending)
        assertEquals("Кефир", fake.listItems["remote-item"]?.name)
        assertEquals("Соль", fake.listItems["remote-new"]?.name)

        assertNull(fake.invites["incoming:old"])
        assertEquals("incoming", fake.invites["incoming:i1"]?.bucket)
        assertEquals("sent", fake.invites["sent:i2"]?.bucket)
    }

    private fun recipeEntity(id: String, pending: Boolean, title: String) = RecipeEntity(
        id = id,
        ownerId = "u1",
        title = title,
        description = "",
        servings = 2,
        prepMinutes = null,
        cookMinutes = null,
        dishGroup = "OTHER",
        tagsJson = "[]",
        payloadJson = "{}",
        photoVersion = 0,
        role = "owner",
        migrationStatus = null,
        deleted = false,
        revision = 0,
        createdAt = 0,
        updatedAt = 0,
        pending = pending,
    )

    private fun listEntity(id: String, pending: Boolean, title: String) = ListEntity(
        id = id,
        ownerId = "u1",
        title = title,
        periodStart = "2027-01-04",
        periodEnd = "2027-01-10",
        status = "ACTIVE",
        planId = null,
        role = "owner",
        migrationStatus = null,
        deleted = false,
        revision = 0,
        createdAt = 0,
        updatedAt = 0,
        pending = pending,
    )

    private fun listItemEntity(id: String, listId: String, pending: Boolean, name: String) = ListItemEntity(
        id = id,
        listId = listId,
        name = name,
        normalizedName = name.lowercase(),
        qty = null,
        qtyMax = null,
        unit = "PIECE",
        checked = false,
        checkedBy = null,
        checkedAt = null,
        note = "",
        category = "OTHER",
        sourcesJson = "[]",
        removedByUser = false,
        sortOrder = 0,
        deleted = false,
        revision = 0,
        createdAt = 0,
        updatedAt = 0,
        pending = pending,
    )

    private fun membership(entityType: String, entityId: String, userId: String, role: String) =
        MembershipEntity(entityType, entityId, userId, null, null, role, 0, 0)

    private fun inviteEntity(bucket: String, id: String) = InviteEntity(
        bucket = bucket,
        id = id,
        entityType = "list",
        entityId = "remote-list",
        fromUserId = "u1",
        fromEmail = null,
        fromDisplayName = null,
        toEmail = "old@example.com",
        role = "viewer",
        status = "pending",
        expiresAt = 0,
        acceptedBy = null,
        createdAt = 0,
        updatedAt = 0,
    )

    private class FakeLocalDao {
        val recipes = linkedMapOf<String, RecipeEntity>()
        val lists = linkedMapOf<String, ListEntity>()
        val listItems = linkedMapOf<String, ListItemEntity>()
        val bases = linkedMapOf<String, BaseBasketEntity>()
        val memberships = linkedMapOf<String, MembershipEntity>()
        val invites = linkedMapOf<String, InviteEntity>()

        val dao: LocalDao = Proxy.newProxyInstance(
            LocalDao::class.java.classLoader,
            arrayOf(LocalDao::class.java),
        ) { _, method, args ->
            val continuation = args?.lastOrNull() as? Continuation<*>
            fun reply(value: Any?): Any? {
                @Suppress("UNCHECKED_CAST")
                (continuation as? Continuation<Any?>)?.resumeWith(Result.success(value))
                return COROUTINE_SUSPENDED
            }
            when (method.name) {
                "pendingRecipeIds" -> reply(recipes.values.filter { it.pending }.map { it.id })
                "pendingListIds" -> reply(lists.values.filter { it.pending }.map { it.id })
                "pendingListItemIds" -> reply(listItems.values.filter { it.pending }.map { it.id })
                "pendingBaseIds" -> reply(bases.values.filter { it.pending }.map { it.id })
                "pendingBaseItemIds" -> reply(emptyList<String>())
                "pendingPlanIds" -> reply(emptyList<String>())
                "pendingPlanEntryIds" -> reply(emptyList<String>())

                "getAllMemberships" -> reply(memberships.values.toList())
                "clearMemberships" -> { memberships.clear(); reply(Unit) }
                "upsertMemberships" -> {
                    @Suppress("UNCHECKED_CAST")
                    (args[0] as List<MembershipEntity>).forEach {
                        memberships["${it.entityType}:${it.entityId}:${it.userId}"] = it
                    }
                    reply(Unit)
                }

                "deleteNonPendingRecipes" -> { recipes.values.removeAll { !it.pending }; reply(Unit) }
                "upsertRecipes" -> {
                    @Suppress("UNCHECKED_CAST")
                    (args[0] as List<RecipeEntity>).forEach { recipes[it.id] = it }
                    reply(Unit)
                }
                "deleteNonPendingLists" -> { lists.values.removeAll { !it.pending }; reply(Unit) }
                "upsertLists" -> {
                    @Suppress("UNCHECKED_CAST")
                    (args[0] as List<ListEntity>).forEach { lists[it.id] = it }
                    reply(Unit)
                }
                "deleteNonPendingListItems" -> { listItems.values.removeAll { !it.pending }; reply(Unit) }
                "upsertListItems" -> {
                    @Suppress("UNCHECKED_CAST")
                    (args[0] as List<ListItemEntity>).forEach { listItems[it.id] = it }
                    reply(Unit)
                }
                "deleteNonPendingBaseBaskets", "deleteNonPendingBaseItems",
                "deleteNonPendingPlans", "deleteNonPendingPlanEntries",
                "upsertBaseBaskets", "upsertBaseItems", "upsertPlans", "upsertPlanEntries",
                -> reply(Unit)

                "clearInviteBucket" -> {
                    val bucket = args[0] as String
                    invites.values.removeAll { it.bucket == bucket }
                    reply(Unit)
                }
                "upsertInvites" -> {
                    @Suppress("UNCHECKED_CAST")
                    (args[0] as List<InviteEntity>).forEach { invites["${it.bucket}:${it.id}"] = it }
                    reply(Unit)
                }
                else -> error("Неожиданный вызов DAO: ${method.name}")
            }
        } as LocalDao
    }
}
