package ru.kitchenflow.core.data.backend

import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import ru.kitchenflow.core.data.ActiveListStore
import ru.kitchenflow.core.data.ListSelection
import ru.kitchenflow.core.data.ShoppingListRepository
import ru.kitchenflow.core.data.local.InviteEntity
import ru.kitchenflow.core.data.local.ListEntity
import ru.kitchenflow.core.data.local.ListItemEntity
import ru.kitchenflow.core.data.local.LocalDao
import ru.kitchenflow.core.data.local.MIGRATION_AWAITING
import ru.kitchenflow.core.data.local.MembershipEntity
import ru.kitchenflow.core.data.local.OutboxEntity
import ru.kitchenflow.core.data.local.apiRole
import ru.kitchenflow.core.data.local.encodeSources
import ru.kitchenflow.core.data.local.nowMillis
import ru.kitchenflow.core.data.local.toDomain
import ru.kitchenflow.core.data.local.toDomainItem
import ru.kitchenflow.core.data.local.toEntity
import ru.kitchenflow.core.data.local.toSourceJson
import ru.kitchenflow.core.data.local.toJsonObject
import ru.kitchenflow.core.data.session.SessionManager
import ru.kitchenflow.core.data.sync.SyncManager
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.ItemSource
import ru.kitchenflow.core.domain.ProductNameNormalizer
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.ShareRole
import ru.kitchenflow.core.domain.ShoppingItem
import ru.kitchenflow.core.domain.ShoppingList
import ru.kitchenflow.core.domain.ShoppingListMerger
import ru.kitchenflow.core.domain.ShoppingListPreview
import ru.kitchenflow.core.domain.ShoppingListSummary
import ru.kitchenflow.core.domain.SourceType
import ru.kitchenflow.core.domain.Unit
import ru.kitchenflow.core.domain.toShoppingItem
import ru.kitchenflow.core.network.ApiConfig

@Singleton
class BackendShoppingListRepository @Inject constructor(
    private val dao: LocalDao,
    private val sessionManager: SessionManager,
    private val syncManager: SyncManager,
    private val activeListStore: ActiveListStore,
    private val apiConfig: ApiConfig,
) : ShoppingListRepository {

    val isAvailable: Boolean get() = apiConfig.isConfigured

    private data class ActiveListData(
        val storedId: String?,
        val chosenId: String,
        val list: ListEntity?,
        val items: List<ListItemEntity>,
        val memberships: List<MembershipEntity>,
        val uid: String,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun activeListDomain(uid: String): Flow<ActiveListData?> =
        combine(dao.observeLists(), activeListStore.observe(uid)) { lists, stored ->
            stored to ListSelection.choose(stored, lists.map { it.id })
        }.distinctUntilChanged()
            .flatMapLatest { (stored, chosen) ->
                if (chosen == null) {
                    flowOf(null)
                } else {
                    combine(
                        dao.observeList(chosen),
                        dao.observeListItems(chosen),
                        dao.observeAllMemberships(),
                    ) { list, items, memberships ->
                        ActiveListData(stored, chosen, list, items, memberships, uid)
                    }
                }
            }

    @OptIn(ExperimentalCoroutinesApi::class)
    override val list: Flow<ShoppingList?> = sessionManager.account
        .map { it?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(null)
            } else {
                flow {
                    emit(null)
                    emitAll(
                        activeListDomain(uid).onEach { data ->
                            if (data != null && data.storedId != data.chosenId) {
                                activeListStore.set(uid, data.chosenId)
                            }
                        }.map { data -> data?.toDomainList() },
                    )
                }
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeLists(): Flow<List<ShoppingListSummary>> = sessionManager.account
        .map { it?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid ->
            if (uid == null) {
                flowOf(emptyList())
            } else {
                combine(dao.observeLists(), dao.observeAllMemberships()) { lists, memberships ->
                    val byEntity = memberships.groupBy { it.entityType to it.entityId }
                    lists.map { list ->
                        val members = byEntity["list" to list.id].orEmpty()
                        val isOwner = list.apiRole() == ShareRole.OWNER || list.ownerId == uid
                        ShoppingListSummary(
                            id = list.id,
                            title = list.title.ifBlank { "Покупки" },
                            isOwner = isOwner,
                            memberCount = members.size.coerceAtLeast(1),
                        )
                    }.sortedBy { it.title }
                }
            }
        }

    override suspend fun toggle(itemId: String): Result<kotlin.Unit> = runCatching {
        val uid = requireUid()
        val item = dao.getListItem(itemId.lowercase()) ?: error("Продукт не найден")
        val list = dao.getList(item.listId) ?: error("Список не найден")
        checkEditable(list)
        val now = nowMillis()
        val checked = !item.checked
        val updated = item.copy(
            checked = checked,
            checkedBy = if (checked) uid else null,
            checkedAt = if (checked) now else null,
            updatedAt = now,
            pending = true,
        )
        dao.updateListItem(updated)
        val body = listItemPatchCheckedBody(checked, if (checked) uid else null)
        enqueue(
            entityType = "list_item",
            entityId = item.id,
            parentId = list.id,
            method = "PATCH",
            path = "/api/v1/lists/${list.id}/items/${item.id}",
            body = body.toJsonString(),
            now = now,
        )
        syncManager.requestFlush()
    }

    override suspend fun addItem(
        name: String,
        qty: Double?,
        unit: Unit,
        category: Category,
        listId: String?,
    ): Result<kotlin.Unit> = runCatching {
        val cleaned = name.trim()
        if (cleaned.isBlank()) return@runCatching
        val targetList = if (listId == null) {
            resolveActiveList()
        } else {
            val found = dao.getList(listId.lowercase()) ?: error("Список не найден")
            if (found.deleted) error("Список удалён")
            found
        }
        checkEditable(targetList)
        val now = nowMillis()
        val id = UUID.randomUUID().toString().lowercase()
        val item = ShoppingItem(
            id = id,
            name = cleaned,
            normalizedName = ProductNameNormalizer.normalize(cleaned),
            qty = qty,
            unit = unit,
            category = category,
            sources = listOf(ItemSource(SourceType.MANUAL, "manual", "Вручную", 7)),
        )
        val entity = item.toEntity(
            listId = targetList.id,
            pending = true,
            checkedByUserId = null,
            createdAtMillis = now,
            updatedAtMillis = now,
        )
        dao.upsertListItems(listOf(entity))
        enqueue(
            entityType = "list_item",
            entityId = id,
            parentId = targetList.id,
            method = "PUT",
            path = "/api/v1/lists/${targetList.id}/items/$id",
            body = listItemPutBody(item).toJsonString(),
            now = now,
        )
        syncManager.requestFlush()
    }

    override suspend fun updateItem(
        id: String,
        name: String,
        qty: Double?,
        unit: Unit,
    ): Result<kotlin.Unit> = runCatching {
        val cleaned = name.trim()
        if (cleaned.isBlank()) error("Укажите название")
        val item = dao.getListItem(id.lowercase()) ?: error("Продукт не найден")
        val list = dao.getList(item.listId) ?: error("Список не найден")
        checkEditable(list)
        val now = nowMillis()
        val updated = item.copy(
            name = cleaned,
            normalizedName = ProductNameNormalizer.normalize(cleaned),
            qty = qty,
            qtyMax = null,
            unit = unit.name,
            updatedAt = now,
            pending = true,
        )
        dao.updateListItem(updated)
        val body = buildJsonObject {
            put("name", cleaned)
            put("normalized_name", updated.normalizedName)
            if (qty == null) put("qty", JsonNull) else put("qty", qty)
            put("qty_max", JsonNull)
            put("unit", unit.name)
        }
        enqueue(
            entityType = "list_item",
            entityId = item.id,
            parentId = list.id,
            method = "PATCH",
            path = "/api/v1/lists/${list.id}/items/${item.id}",
            body = body.toJsonString(),
            now = now,
        )
        syncManager.requestFlush()
    }

    override suspend fun deleteItem(itemId: String): Result<kotlin.Unit> = runCatching {
        val item = dao.getListItem(itemId.lowercase()) ?: error("Продукт не найден")
        val list = dao.getList(item.listId) ?: error("Список не найден")
        checkEditable(list)
        val now = nowMillis()
        dao.updateListItem(item.copy(deleted = true, pending = true, updatedAt = now))
        enqueue(
            entityType = "list_item",
            entityId = item.id,
            parentId = list.id,
            method = "DELETE",
            path = "/api/v1/lists/${list.id}/items/${item.id}",
            body = null,
            now = now,
        )
        syncManager.requestFlush()
    }

    override suspend fun addRecipe(recipe: Recipe, servings: Int): Result<Int> = runCatching {
        val uid = requireUid()
        val list = resolveActiveList()
        checkEditable(list)
        val now = nowMillis()
        val memberships = dao.getMemberships("list", list.id)
        val existingEntities = dao.getListItems(list.id).filterNot { it.deleted }
        val existingById = existingEntities.associateBy { it.id }
        val existingDomain = existingEntities.map { it.toDomainItem(uid, memberships) }
        val merged = ShoppingListMerger.addRecipe(existingDomain, recipe, servings)
        var added = 0
        merged.items.forEach { item ->
            val existingEntity = existingById[item.id]
            if (existingEntity == null) {
                added++
                val entity = item.toEntity(
                    listId = list.id,
                    pending = true,
                    checkedByUserId = null,
                    createdAtMillis = now,
                    updatedAtMillis = now,
                )
                dao.upsertListItems(listOf(entity))
                enqueue(
                    entityType = "list_item",
                    entityId = item.id,
                    parentId = list.id,
                    method = "PUT",
                    path = "/api/v1/lists/${list.id}/items/${item.id}",
                    body = listItemPutBody(item).toJsonString(),
                    now = now,
                )
            } else {
                val before = existingEntity.toDomainItem(uid, memberships)
                if (before != item) {
                    val updated = existingEntity.copy(
                        name = item.name,
                        normalizedName = item.normalizedName,
                        qty = item.qty,
                        qtyMax = item.qtyMax,
                        unit = item.unit.name,
                        category = item.category.name,
                        sourcesJson = encodeSources(item.sources.map { it.toSourceJson() }),
                        updatedAt = now,
                        pending = true,
                    )
                    dao.updateListItem(updated)
                    val body = buildJsonObject {
                        put("name", updated.name)
                        put("normalized_name", updated.normalizedName)
                        if (updated.qty == null) put("qty", JsonNull) else put("qty", updated.qty)
                        if (updated.qtyMax == null) put("qty_max", JsonNull) else put("qty_max", updated.qtyMax)
                        put("unit", updated.unit)
                        put("category", updated.category)
                        put(
                            "sources",
                            buildJsonArray { item.sources.forEach { add(it.toSourceJson().toJsonObject()) } },
                        )
                    }
                    enqueue(
                        entityType = "list_item",
                        entityId = updated.id,
                        parentId = list.id,
                        method = "PATCH",
                        path = "/api/v1/lists/${list.id}/items/${updated.id}",
                        body = body.toJsonString(),
                        now = now,
                    )
                }
            }
        }
        if (added > 0 || merged.items.isNotEmpty()) syncManager.requestFlush()
        added
    }

    override suspend fun applyPreview(preview: ShoppingListPreview): Result<kotlin.Unit> = runCatching {
        val list = resolveActiveList()
        checkEditable(list)
        val now = nowMillis()
        preview.toAdd.forEach { item ->
            val id = UUID.randomUUID().toString().lowercase()
            val shoppingItem = item.toShoppingItem(id)
            val entity = shoppingItem.toEntity(
                listId = list.id,
                pending = true,
                checkedByUserId = null,
                createdAtMillis = now,
                updatedAtMillis = now,
            )
            dao.upsertListItems(listOf(entity))
            enqueue(
                entityType = "list_item",
                entityId = id,
                parentId = list.id,
                method = "PUT",
                path = "/api/v1/lists/${list.id}/items/$id",
                body = listItemPutBody(shoppingItem).toJsonString(),
                now = now,
            )
        }
        preview.toUpdate.forEach { item ->
            val id = item.existingId ?: return@forEach
            val existing = dao.getListItem(id) ?: return@forEach
            val shoppingItem = item.toShoppingItem(id)
            val keepChecked = preview.keepChecked
            val updated = existing.copy(
                name = shoppingItem.name,
                normalizedName = shoppingItem.normalizedName,
                qty = shoppingItem.qty,
                qtyMax = shoppingItem.qtyMax,
                unit = shoppingItem.unit.name,
                note = shoppingItem.note.orEmpty(),
                category = shoppingItem.category.name,
                sourcesJson = encodeSources(shoppingItem.sources.map { it.toSourceJson() }),
                checked = if (keepChecked) existing.checked else false,
                checkedBy = if (keepChecked) existing.checkedBy else null,
                checkedAt = if (keepChecked) existing.checkedAt else null,
                updatedAt = now,
                pending = true,
            )
            dao.updateListItem(updated)
            val body = buildJsonObject {
                put("name", updated.name)
                put("normalized_name", updated.normalizedName)
                if (updated.qty == null) put("qty", JsonNull) else put("qty", updated.qty)
                if (updated.qtyMax == null) put("qty_max", JsonNull) else put("qty_max", updated.qtyMax)
                put("unit", updated.unit)
                put("note", updated.note)
                put("category", updated.category)
                put(
                    "sources",
                    buildJsonArray { shoppingItem.sources.forEach { add(it.toSourceJson().toJsonObject()) } },
                )
                if (!keepChecked) {
                    put("checked", false)
                    put("checked_by", JsonNull)
                    put("checked_at", JsonNull)
                }
            }
            enqueue(
                entityType = "list_item",
                entityId = updated.id,
                parentId = list.id,
                method = "PATCH",
                path = "/api/v1/lists/${list.id}/items/${updated.id}",
                body = body.toJsonString(),
                now = now,
            )
        }
        preview.toRemove.forEach { item ->
            val existing = dao.getListItem(item.id) ?: return@forEach
            dao.updateListItem(
                existing.copy(deleted = true, removedByUser = true, updatedAt = now, pending = true),
            )
            enqueue(
                entityType = "list_item",
                entityId = item.id,
                parentId = list.id,
                method = "DELETE",
                path = "/api/v1/lists/${list.id}/items/${item.id}",
                body = null,
                now = now,
            )
        }
        if (preview.hasChanges) syncManager.requestFlush()
    }

    override suspend fun refresh(): Result<kotlin.Unit> = runCatching {
        syncManager.syncNow()
    }

    override suspend fun createList(title: String): Result<kotlin.Unit> = runCatching {
        val uid = requireUid()
        val session = sessionManager.currentSession() ?: error("Требуется вход")
        val id = UUID.randomUUID().toString().lowercase()
        val now = nowMillis()
        val start = LocalDate.now().with(DayOfWeek.MONDAY)
        val end = start.plusDays(6)
        val entity = ListEntity(
            id = id,
            ownerId = uid,
            title = title.trim().ifBlank { "Покупки" },
            periodStart = start.toString(),
            periodEnd = end.toString(),
            status = "ACTIVE",
            planId = null,
            role = "owner",
            migrationStatus = null,
            deleted = false,
            revision = 0,
            createdAt = now,
            updatedAt = now,
            pending = true,
        )
        dao.upsertLists(listOf(entity))
        dao.upsertMemberships(
            listOf(
                MembershipEntity(
                    entityType = "list",
                    entityId = id,
                    userId = uid,
                    email = session.user.email.takeIf { it.isNotBlank() },
                    displayName = session.user.displayName.takeIf { it.isNotBlank() },
                    role = "owner",
                    createdAt = now,
                    updatedAt = now,
                ),
            ),
        )
        enqueue(
            entityType = "list",
            entityId = id,
            parentId = null,
            method = "PUT",
            path = "/api/v1/lists/$id",
            body = listPutBody(entity.toDomain(emptyList())).toJsonString(),
            now = now,
        )
        activeListStore.set(uid, id)
        syncManager.requestFlush()
    }

    override suspend fun deleteList(listId: String): Result<kotlin.Unit> = runCatching {
        val uid = requireUid()
        val id = listId.lowercase()
        val list = dao.getList(id) ?: error("Список не найден")
        checkEditable(list)
        if (list.apiRole() != ShareRole.OWNER) error("Удалить список может только владелец")
        val now = nowMillis()
        dao.updateList(list.copy(deleted = true, pending = true, updatedAt = now))
        enqueue(
            entityType = "list",
            entityId = id,
            parentId = null,
            method = "DELETE",
            path = "/api/v1/lists/$id",
            body = null,
            now = now,
        )
        if (activeListStore.get(uid) == id) activeListStore.set(uid, null)
        syncManager.requestFlush()
    }

    override suspend fun activateList(listId: String): Result<kotlin.Unit> = runCatching {
        val uid = requireUid()
        val id = listId.lowercase()
        val list = dao.getList(id) ?: error("Список не найден")
        if (list.deleted) error("Список удалён")
        activeListStore.set(uid, id)
    }

    private fun ActiveListData.toDomainList(): ShoppingList? {
        val entity = list ?: return null
        val listMembers = memberships.filter { it.entityType == "list" && it.entityId == entity.id }
        val domainItems = items
            .map { it.toDomainItem(uid, listMembers) }
            .sortedWith(compareBy({ it.category.order }, { it.name }))
        return entity.toDomain(domainItems)
    }

    private suspend fun resolveActiveList(): ListEntity {
        val uid = requireUid()
        suspend fun pick(): ListEntity? {
            val lists = dao.getActiveLists()
            val stored = activeListStore.get(uid)
            val chosen = ListSelection.choose(stored, lists.map { it.id }) ?: return null
            if (chosen != stored) activeListStore.set(uid, chosen)
            return dao.getList(chosen)
        }
        pick()?.let { return it }
        runCatching { syncManager.syncNow() }
        pick()?.let { return it }
        error("Список не найден")
    }

    private suspend fun requireUid(): String =
        sessionManager.currentSession()?.user?.id ?: error("Требуется вход")

    private fun checkEditable(list: ListEntity) {
        if (list.deleted) error("Список удалён")
        if (list.migrationStatus == MIGRATION_AWAITING) {
            error(SyncManager.AWAITING_MESSAGE)
        }
        if (list.apiRole() == ShareRole.VIEWER) {
            error("Только просмотр — недостаточно прав")
        }
    }

    private suspend fun enqueue(
        entityType: String,
        entityId: String,
        parentId: String?,
        method: String,
        path: String,
        body: String?,
        now: Long,
    ) {
        dao.insertOutbox(
            OutboxEntity(
                entityType = entityType,
                entityId = entityId,
                parentId = parentId,
                method = method,
                path = path,
                bodyJson = body,
                createdAt = now,
            ),
        )
    }
}
