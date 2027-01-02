package ru.kitchenflow.core.data.backend

import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ru.kitchenflow.core.data.RecipeRepository
import ru.kitchenflow.core.data.local.LocalDao
import ru.kitchenflow.core.data.local.MIGRATION_AWAITING
import ru.kitchenflow.core.data.local.OutboxEntity
import ru.kitchenflow.core.data.local.apiRole
import ru.kitchenflow.core.data.local.nowMillis
import ru.kitchenflow.core.data.local.toDomain
import ru.kitchenflow.core.data.local.toEntity
import ru.kitchenflow.core.data.session.SessionManager
import ru.kitchenflow.core.data.photo.PhotoCache
import ru.kitchenflow.core.data.sync.SyncManager
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.ShareRole
import ru.kitchenflow.core.domain.apiShareRole
import ru.kitchenflow.core.network.ApiConfig
import ru.kitchenflow.core.network.BackendApi
import ru.kitchenflow.core.network.NetworkMonitor
import ru.kitchenflow.core.network.toUserMessage

@Singleton
class BackendRecipeRepository @Inject constructor(
    private val dao: LocalDao,
    private val sessionManager: SessionManager,
    private val syncManager: SyncManager,
    private val apiConfig: ApiConfig,
    private val backendApi: BackendApi,
    private val networkMonitor: NetworkMonitor,
    private val photoCache: PhotoCache,
) : RecipeRepository {

    val isAvailable: Boolean get() = apiConfig.isConfigured

    override val recipes: Flow<List<Recipe>> = combine(
        dao.observeRecipes(),
        dao.observeAllMemberships(),
    ) { recipes, memberships ->
        val byEntity = memberships.groupBy { it.entityType to it.entityId }
        recipes.map { entity ->
            entity.toDomain(byEntity["recipe" to entity.id].orEmpty())
        }
    }

    override fun observeRecipe(id: String): Flow<Recipe?> = combine(
        dao.observeRecipe(id.lowercase()),
        dao.observeAllMemberships(),
    ) { entity, memberships ->
        entity?.toDomain(
            memberships.filter { it.entityType == "recipe" && it.entityId == entity.id },
        )
    }

    override suspend fun saveRecipe(recipe: Recipe): Result<Unit> = runCatching {
        val session = sessionManager.currentSession()
            ?: error("Требуется вход")
        val uid = session.user.id
        val id = recipe.id.lowercase()
        val existing = dao.getRecipe(id)
        checkEditable(existing)
        val now = nowMillis()
        val before = existing?.toDomain(
            dao.getMemberships("recipe", id),
        )
        val after = recipe.copy(
            id = id,
            ownerUid = existing?.ownerId ?: recipe.ownerUid.ifBlank { uid },
            photoVersion = existing?.photoVersion ?: recipe.photoVersion,
            role = existing?.apiRole() ?: ShareRole.OWNER,
            migrationAwaiting = existing?.migrationStatus == MIGRATION_AWAITING,
            createdAt = existing?.let { Instant.ofEpochMilli(it.createdAt) } ?: recipe.createdAt,
            updatedAt = Instant.ofEpochMilli(now),
        )
        val entity = after.toEntity(
            pending = true,
            ownerId = existing?.ownerId ?: uid,
            role = existing?.apiRole() ?: ShareRole.OWNER,
            revision = existing?.revision ?: 0,
            createdAtMillis = existing?.createdAt ?: now,
            updatedAtMillis = now,
        ).copy(migrationStatus = existing?.migrationStatus)
        dao.upsertRecipes(listOf(entity))

        if (existing == null) {
            dao.upsertMemberships(
                listOf(
                    ru.kitchenflow.core.data.local.MembershipEntity(
                        entityType = "recipe",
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
                method = "PUT",
                path = "/api/v1/recipes/$id",
                id = id,
                body = recipePutBody(after).toJsonString(),
                now = now,
            )
        } else {
            val patch = recipePatchBody(before!!, after)
            if (patch != null) {
                enqueue(
                    method = "PATCH",
                    path = "/api/v1/recipes/$id",
                    id = id,
                    body = patch.toJsonString(),
                    now = now,
                )
            } else {
                dao.markRecipeSynced(id)
            }
        }
        syncManager.requestFlush()
    }

    override suspend fun deleteRecipe(id: String): Result<Unit> = runCatching {
        val recipeId = id.lowercase()
        val existing = dao.getRecipe(recipeId) ?: error("Рецепт не найден")
        checkEditable(existing)
        if (existing.apiRole() != ShareRole.OWNER) {
            error("Удалить рецепт может только владелец")
        }
        val now = nowMillis()
        dao.updateRecipe(existing.copy(deleted = true, pending = true, updatedAt = now))
        enqueue(
            method = "DELETE",
            path = "/api/v1/recipes/$recipeId",
            id = recipeId,
            body = null,
            now = now,
        )
        syncManager.requestFlush()
    }

    override suspend fun uploadPhoto(recipeId: String, jpeg: ByteArray): Result<Long> = runCatching {
        val id = recipeId.lowercase()
        val recipe = dao.getRecipe(id) ?: error("Рецепт не найден")
        checkEditable(recipe)
        if (!networkMonitor.isOnline.first()) error("Фото можно загрузить только онлайн")
        if (dao.countOutboxForEntity("recipe", id) > 0) {
            val flushed = syncManager.flushNow()
            if (!flushed || dao.countOutboxForEntity("recipe", id) > 0) {
                error("Дождитесь синхронизации рецепта, чтобы загрузить фото")
            }
        }
        val version = backendApi.uploadPhoto(id, jpeg)
        val latest = dao.getRecipe(id) ?: error("Рецепт не найден")
        val now = nowMillis()
        dao.updateRecipe(latest.copy(photoVersion = version, updatedAt = now))
        photoCache.put(id, version, jpeg)
        version
    }

    override suspend fun deletePhoto(recipeId: String): Result<Unit> = runCatching {
        val id = recipeId.lowercase()
        val recipe = dao.getRecipe(id) ?: error("Рецепт не найден")
        checkEditable(recipe)
        if (!networkMonitor.isOnline.first()) error("Фото можно удалить только онлайн")
        if (dao.countOutboxForEntity("recipe", id) > 0) {
            val flushed = syncManager.flushNow()
            if (!flushed || dao.countOutboxForEntity("recipe", id) > 0) {
                error("Дождитесь синхронизации рецепта, чтобы удалить фото")
            }
        }
        backendApi.deletePhoto(id)
        photoCache.clearFor(id)
        val latest = dao.getRecipe(id) ?: error("Рецепт не найден")
        val now = nowMillis()
        dao.updateRecipe(latest.copy(photoVersion = latest.photoVersion + 1, updatedAt = now))
        syncManager.requestSync()
    }

    override suspend fun loadPhoto(recipeId: String, version: Long): Result<ByteArray?> = runCatching {
        if (version <= 0) return@runCatching null
        val id = recipeId.lowercase()
        photoCache.get(id, version)?.let { return@runCatching it }
        val bytes = backendApi.loadPhoto(id, version)
        if (bytes != null) photoCache.put(id, version, bytes)
        bytes
    }

    private fun checkEditable(existing: ru.kitchenflow.core.data.local.RecipeEntity?) {
        if (existing == null) return
        if (existing.migrationStatus == MIGRATION_AWAITING) {
            error(SyncManager.AWAITING_MESSAGE)
        }
        if (existing.apiRole() == ShareRole.VIEWER) {
            error("Только просмотр — недостаточно прав")
        }
    }

    private suspend fun enqueue(method: String, path: String, id: String, body: String?, now: Long) {
        dao.insertOutbox(
            OutboxEntity(
                entityType = "recipe",
                entityId = id,
                parentId = null,
                method = method,
                path = path,
                bodyJson = body,
                createdAt = now,
            ),
        )
    }

    @Suppress("unused")
    private fun newId(): String = UUID.randomUUID().toString().lowercase()
}
