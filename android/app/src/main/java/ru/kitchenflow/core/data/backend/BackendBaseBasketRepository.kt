package ru.kitchenflow.core.data.backend

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import ru.kitchenflow.core.data.BaseBasketRepository
import ru.kitchenflow.core.data.local.BaseBasketEntity
import ru.kitchenflow.core.data.local.BaseItemEntity
import ru.kitchenflow.core.data.local.LocalDao
import ru.kitchenflow.core.data.local.MIGRATION_AWAITING
import ru.kitchenflow.core.data.local.OutboxEntity
import ru.kitchenflow.core.data.local.nowMillis
import ru.kitchenflow.core.data.local.toDomain
import ru.kitchenflow.core.data.local.toEntity
import ru.kitchenflow.core.data.local.apiRole
import ru.kitchenflow.core.data.session.SessionManager
import ru.kitchenflow.core.data.sync.SyncManager
import ru.kitchenflow.core.domain.BaseItem
import ru.kitchenflow.core.domain.ShareRole
import ru.kitchenflow.core.network.ApiConfig

@Singleton
class BackendBaseBasketRepository @Inject constructor(
    private val dao: LocalDao,
    private val sessionManager: SessionManager,
    private val syncManager: SyncManager,
    private val apiConfig: ApiConfig,
) : BaseBasketRepository {

    val isAvailable: Boolean get() = apiConfig.isConfigured

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeBase: Flow<BaseBasketEntity?> = dao.observeBaseBaskets()
        .map { it.firstOrNull() }
        .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    override val items: Flow<List<BaseItem>> = activeBase.flatMapLatest { base ->
        if (base == null) {
            flowOf(emptyList())
        } else {
            dao.observeBaseItems(base.id).map { items ->
                items
                    .map { it.toDomain() }
                    .sortedWith(compareBy({ it.category.order }, { it.name }))
            }
        }
    }

    override val awaiting: Flow<Boolean> = activeBase.map {
        it?.migrationStatus == MIGRATION_AWAITING
    }.distinctUntilChanged()

    override val canEdit: Flow<Boolean> = activeBase.map { base ->
        base != null && base.migrationStatus != MIGRATION_AWAITING &&
            base.apiRole() != ShareRole.VIEWER
    }.distinctUntilChanged()

    override suspend fun toggle(id: String): Result<Unit> = runCatching {
        val item = dao.getBaseItem(id.lowercase()) ?: error("Продукт не найден")
        val base = dao.getBaseBasket(item.baseId) ?: error("База не найдена")
        checkEditable(base)
        val now = nowMillis()
        val updated = item.copy(
            includeByDefault = !item.includeByDefault,
            updatedAt = now,
            pending = true,
        )
        dao.updateBaseItem(updated)
        val body = buildJsonObject { put("include_by_default", updated.includeByDefault) }
        enqueue(
            method = "PATCH",
            path = "/api/v1/base-baskets/${base.id}/items/${item.id}",
            baseId = base.id,
            itemId = item.id,
            body = body.toJsonString(),
            now = now,
        )
        syncManager.requestFlush()
    }

    override suspend fun save(item: BaseItem): Result<Unit> = runCatching {
        val id = item.id.lowercase()
        val existing = dao.getBaseItem(id)
        val now = nowMillis()
        if (existing != null) {
            val base = dao.getBaseBasket(existing.baseId) ?: error("База не найдена")
            checkEditable(base)
            val before = existing.toDomain()
            val after = item.copy(id = id)
            val patch = baseItemPatchBody(before, after) ?: run {
                dao.markBaseItemSynced(id)
                return@runCatching
            }
            val updated = after.toEntity(
                baseId = existing.baseId,
                pending = true,
                revision = existing.revision,
                createdAtMillis = existing.createdAt,
                updatedAtMillis = now,
                deleted = false,
                frequency = existing.frequency,
                sortOrder = existing.sortOrder,
            )
            dao.upsertBaseItems(listOf(updated))
            enqueue(
                method = "PATCH",
                path = "/api/v1/base-baskets/${existing.baseId}/items/$id",
                baseId = existing.baseId,
                itemId = id,
                body = patch.toJsonString(),
                now = now,
            )
        } else {
            val base = resolveBase()
            checkEditable(base)
            val entity = item.copy(id = id).toEntity(
                baseId = base.id,
                pending = true,
                updatedAtMillis = now,
                createdAtMillis = now,
            )
            dao.upsertBaseItems(listOf(entity))
            enqueue(
                method = "PUT",
                path = "/api/v1/base-baskets/${base.id}/items/$id",
                baseId = base.id,
                itemId = id,
                body = baseItemPutBody(item.copy(id = id)).toJsonString(),
                now = now,
            )
        }
        syncManager.requestFlush()
    }

    override suspend fun delete(id: String): Result<Unit> = runCatching {
        val item = dao.getBaseItem(id.lowercase()) ?: error("Продукт не найден")
        val base = dao.getBaseBasket(item.baseId) ?: error("База не найдена")
        checkEditable(base)
        val now = nowMillis()
        dao.updateBaseItem(item.copy(deleted = true, pending = true, updatedAt = now))
        enqueue(
            method = "DELETE",
            path = "/api/v1/base-baskets/${base.id}/items/${item.id}",
            baseId = base.id,
            itemId = item.id,
            body = null,
            now = now,
        )
        syncManager.requestFlush()
    }

    private suspend fun resolveBase(): BaseBasketEntity {
        dao.getActiveBaseBaskets().firstOrNull()?.let { return it }
        runCatching { syncManager.syncNow() }
        dao.getActiveBaseBaskets().firstOrNull()?.let { return it }
        error("База не найдена")
    }

    private fun checkEditable(base: BaseBasketEntity) {
        if (base.deleted) error("База удалена")
        if (base.migrationStatus == MIGRATION_AWAITING) {
            error(SyncManager.AWAITING_MESSAGE)
        }
        if (base.apiRole() == ShareRole.VIEWER) {
            error("Только просмотр — недостаточно прав")
        }
    }

    private suspend fun enqueue(
        method: String,
        path: String,
        baseId: String,
        itemId: String,
        body: String?,
        now: Long,
    ) {
        dao.insertOutbox(
            OutboxEntity(
                entityType = "base_item",
                entityId = itemId,
                parentId = baseId,
                method = method,
                path = path,
                bodyJson = body,
                createdAt = now,
            ),
        )
    }
}
