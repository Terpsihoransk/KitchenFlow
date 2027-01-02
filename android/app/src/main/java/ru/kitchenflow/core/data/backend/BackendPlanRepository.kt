package ru.kitchenflow.core.data.backend

import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import ru.kitchenflow.core.data.PlanRepository
import ru.kitchenflow.core.data.local.LocalDao
import ru.kitchenflow.core.data.local.MIGRATION_AWAITING
import ru.kitchenflow.core.data.local.OutboxEntity
import ru.kitchenflow.core.data.local.PlanEntity
import ru.kitchenflow.core.data.local.apiRole
import ru.kitchenflow.core.data.local.nowMillis
import ru.kitchenflow.core.data.local.toDomain
import ru.kitchenflow.core.data.local.toEntity
import ru.kitchenflow.core.data.session.SessionManager
import ru.kitchenflow.core.data.sync.SyncManager
import ru.kitchenflow.core.domain.MealSlot
import ru.kitchenflow.core.domain.Plan
import ru.kitchenflow.core.domain.PlanEntry
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.ShareRole
import ru.kitchenflow.core.network.ApiConfig

@Singleton
class BackendPlanRepository @Inject constructor(
    private val dao: LocalDao,
    private val sessionManager: SessionManager,
    private val syncManager: SyncManager,
    private val apiConfig: ApiConfig,
) : PlanRepository {

    val isAvailable: Boolean get() = apiConfig.isConfigured

    @OptIn(ExperimentalCoroutinesApi::class)
    override val plan: Flow<Plan?> = dao.observePlans()
        .map { it.firstOrNull() }
        .distinctUntilChanged()
        .flatMapLatest { entity ->
            if (entity == null) {
                flowOf(null)
            } else {
                dao.observePlanEntries(entity.id).map { entries ->
                    entity.toDomain(entries.map { it.toDomain() })
                }
            }
        }

    override suspend fun addRecipe(
        date: String,
        slot: MealSlot,
        recipe: Recipe,
        servings: Int,
    ): Result<Unit> = runCatching {
        val plan = resolvePlan()
        checkEditable(plan)
        val now = nowMillis()
        val existing = dao.getPlanEntries(plan.id)
            .firstOrNull { !it.deleted && it.date == date && it.slot == slot.name }
        val entry = PlanEntry(
            id = existing?.id ?: UUID.randomUUID().toString().lowercase(),
            date = date,
            slot = slot,
            recipeId = recipe.id,
            recipeTitle = recipe.title,
            dishGroup = recipe.dishGroup,
            servings = servings,
            minutes = recipe.totalMinutes,
            ingredientCount = recipe.ingredients.size,
        )
        val entity = entry.toEntity(
            planId = plan.id,
            pending = true,
            revision = existing?.revision ?: 0,
            createdAtMillis = existing?.createdAt ?: now,
            updatedAtMillis = now,
            deleted = false,
        )
        dao.upsertPlanEntries(listOf(entity))
        enqueue(
            entityType = "plan_entry",
            entityId = entry.id,
            parentId = plan.id,
            method = "PUT",
            path = "/api/v1/plans/${plan.id}/entries/${entry.id}",
            body = planEntryPutBody(entry).toJsonString(),
            now = now,
        )
        syncManager.requestFlush()
    }

    override suspend fun removeEntry(entryId: String): Result<Unit> = runCatching {
        val id = entryId.lowercase()
        val entry = dao.getPlanEntry(id) ?: error("Запись плана не найдена")
        val plan = dao.getPlan(entry.planId) ?: error("План не найден")
        checkEditable(plan)
        val now = nowMillis()
        dao.updatePlanEntry(entry.copy(deleted = true, pending = true, updatedAt = now))
        enqueue(
            entityType = "plan_entry",
            entityId = id,
            parentId = plan.id,
            method = "DELETE",
            path = "/api/v1/plans/${plan.id}/entries/$id",
            body = null,
            now = now,
        )
        syncManager.requestFlush()
    }

    override suspend fun updateServings(entryId: String, servings: Int): Result<Unit> = runCatching {
        val id = entryId.lowercase()
        val entry = dao.getPlanEntry(id) ?: error("Запись плана не найдена")
        val plan = dao.getPlan(entry.planId) ?: error("План не найден")
        checkEditable(plan)
        val now = nowMillis()
        dao.updatePlanEntry(entry.copy(servings = servings, updatedAt = now, pending = true))
        val body = buildJsonObject { put("servings", servings) }
        enqueue(
            entityType = "plan_entry",
            entityId = id,
            parentId = plan.id,
            method = "PATCH",
            path = "/api/v1/plans/${plan.id}/entries/$id",
            body = body.toJsonString(),
            now = now,
        )
        syncManager.requestFlush()
    }

    private suspend fun resolvePlan(): PlanEntity {
        dao.getActivePlans().firstOrNull()?.let { return it }
        runCatching { syncManager.syncNow() }
        dao.getActivePlans().firstOrNull()?.let { return it }
        error("План не найден")
    }

    private fun checkEditable(plan: PlanEntity) {
        if (plan.deleted) error("План удалён")
        if (plan.migrationStatus == MIGRATION_AWAITING) {
            error(SyncManager.AWAITING_MESSAGE)
        }
        if (plan.apiRole() == ShareRole.VIEWER) {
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
