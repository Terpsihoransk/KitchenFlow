package ru.kitchenflow.core.data.backend

import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import ru.kitchenflow.core.data.ActiveListStore
import ru.kitchenflow.core.data.ListSelection
import ru.kitchenflow.core.data.SharingRepository
import ru.kitchenflow.core.data.local.InviteEntity
import ru.kitchenflow.core.data.local.LocalDao
import ru.kitchenflow.core.data.local.MIGRATION_AWAITING
import ru.kitchenflow.core.data.local.toMember
import ru.kitchenflow.core.data.session.SessionManager
import ru.kitchenflow.core.data.sync.SyncManager
import ru.kitchenflow.core.domain.Member
import ru.kitchenflow.core.domain.PendingInvite
import ru.kitchenflow.core.domain.SentInvite
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.core.domain.ShareRole
import ru.kitchenflow.core.domain.apiShareEntityType
import ru.kitchenflow.core.domain.apiShareRole
import ru.kitchenflow.core.domain.deduplicateByUid
import ru.kitchenflow.core.domain.looksLikeEmail
import ru.kitchenflow.core.domain.toApiRole
import ru.kitchenflow.core.domain.toApiValue
import ru.kitchenflow.core.network.ApiConfig
import ru.kitchenflow.core.network.BackendApi
import ru.kitchenflow.core.network.toUserMessage

@Singleton
class BackendSharingRepository @Inject constructor(
    private val dao: LocalDao,
    private val backendApi: BackendApi,
    private val sessionManager: SessionManager,
    private val syncManager: SyncManager,
    private val activeListStore: ActiveListStore,
    private val apiConfig: ApiConfig,
) : SharingRepository {

    val isAvailable: Boolean get() = apiConfig.isConfigured

    override fun observeMembers(
        entityType: ShareEntityType,
        entityId: String?,
    ): Flow<List<Member>> {
        if (entityId != null) return membersFlow(entityType, entityId.lowercase())
        return activeEntityIdFlow(entityType).flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else membersFlow(entityType, id)
        }
    }

    private fun membersFlow(entityType: ShareEntityType, entityId: String): Flow<List<Member>> =
        sessionManager.account
            .map { it?.uid }
            .distinctUntilChanged()
            .flatMapLatest { uid ->
                dao.observeMemberships(entityType.toApiValue(), entityId).map { list ->
                    list.map { it.toMember(uid) }
                        .deduplicateByUid()
                        .sortedWith(
                            compareBy(
                                { it.role != ShareRole.OWNER },
                                { it.displayName ?: it.email ?: it.uid },
                            ),
                        )
                }
            }

    private fun activeEntityIdFlow(entityType: ShareEntityType): Flow<String?> =
        sessionManager.account
            .map { it?.uid }
            .distinctUntilChanged()
            .flatMapLatest { uid ->
                when (entityType) {
                    ShareEntityType.LIST -> {
                        if (uid == null) {
                            flowOf(null)
                        } else {
                            combine(dao.observeLists(), activeListStore.observe(uid)) { lists, stored ->
                                ListSelection.choose(stored, lists.map { it.id })
                            }
                        }
                    }
                    ShareEntityType.BASE -> dao.observeBaseBaskets().map { it.firstOrNull()?.id }
                    ShareEntityType.PLAN -> dao.observePlans().map { it.firstOrNull()?.id }
                    ShareEntityType.RECIPE -> dao.observeRecipes().map { it.firstOrNull()?.id }
                }.distinctUntilChanged()
            }

    override fun observePendingInvites(): Flow<List<PendingInvite>> =
        dao.observeInvites(SyncManager.BUCKET_INCOMING).map { list ->
            list.mapNotNull { it.toPendingInvite() }
        }

    override fun observeSentInvites(): Flow<List<SentInvite>> =
        dao.observeInvites(SyncManager.BUCKET_SENT).map { list ->
            list.mapNotNull { it.toSentInvite() }.filter { it.status == "PENDING" }
        }

    override fun observeAwaiting(
        entityType: ShareEntityType,
        entityId: String?,
    ): Flow<Boolean> {
        if (entityId != null) return awaitingFlow(entityType, entityId.lowercase())
        return activeEntityIdFlow(entityType).flatMapLatest { id ->
            if (id == null) flowOf(false) else awaitingFlow(entityType, id)
        }
    }

    private fun awaitingFlow(entityType: ShareEntityType, id: String): Flow<Boolean> =
        when (entityType) {
            ShareEntityType.LIST -> dao.observeLists().map { lists ->
                lists.firstOrNull { it.id == id }?.migrationStatus == MIGRATION_AWAITING
            }
            ShareEntityType.BASE -> dao.observeBaseBaskets().map { list ->
                list.firstOrNull { it.id == id }?.migrationStatus == MIGRATION_AWAITING
            }
            ShareEntityType.PLAN -> dao.observePlans().map { list ->
                list.firstOrNull { it.id == id }?.migrationStatus == MIGRATION_AWAITING
            }
            ShareEntityType.RECIPE -> dao.observeRecipes().map { list ->
                list.firstOrNull { it.id == id }?.migrationStatus == MIGRATION_AWAITING
            }
        }

    override suspend fun currentEntityId(entityType: ShareEntityType): String? = resolveEntityId(entityType)

    override suspend fun refresh(): Result<Unit> = runCatching { syncManager.syncNow() }

    override suspend fun invite(
        entityType: ShareEntityType,
        entityId: String?,
        email: String,
        role: ShareRole,
    ): Result<Unit> {
        val normalized = email.trim().lowercase()
        if (!normalized.looksLikeEmail()) {
            return Result.failure(IllegalArgumentException("Укажите email"))
        }
        if (role == ShareRole.OWNER) {
            return Result.failure(IllegalArgumentException("Владелец уже есть"))
        }
        val targetId = entityId?.lowercase() ?: currentEntityId(entityType)
            ?: return Result.failure(IllegalStateException(missingEntityMessage(entityType)))
        if (isAwaiting(entityType, targetId)) {
            return Result.failure(IllegalStateException(SyncManager.AWAITING_MESSAGE))
        }
        val result = apiCall {
            backendApi.createInvite(entityType.toApiValue(), targetId, normalized, role.toApiRole())
        }
        result.onSuccess { runCatching { syncManager.syncNow() } }
        return result.map { Unit }
    }

    override suspend fun removeMember(
        entityType: ShareEntityType,
        entityId: String,
        memberUid: String,
    ): Result<Unit> {
        val targetId = entityId.lowercase()
        if (isAwaiting(entityType, targetId)) {
            return Result.failure(IllegalStateException(SyncManager.AWAITING_MESSAGE))
        }
        val result = apiCall {
            backendApi.removeMember(entityType.toApiValue(), targetId, memberUid)
        }
        result.onSuccess { runCatching { syncManager.syncNow() } }
        return result
    }

    override suspend fun changeMemberRole(
        entityType: ShareEntityType,
        entityId: String,
        memberUid: String,
        role: ShareRole,
    ): Result<Unit> {
        if (role == ShareRole.OWNER) {
            return Result.failure(IllegalArgumentException("Роль владельца изменить нельзя"))
        }
        val targetId = entityId.lowercase()
        if (isAwaiting(entityType, targetId)) {
            return Result.failure(IllegalStateException(SyncManager.AWAITING_MESSAGE))
        }
        val result = apiCall {
            backendApi.updateMemberRole(
                entityType.toApiValue(),
                targetId,
                memberUid,
                role.toApiRole(),
            )
        }
        result.onSuccess { runCatching { syncManager.syncNow() } }
        return result.map { Unit }
    }

    override suspend fun leave(entityType: ShareEntityType): Result<Unit> {
        val targetId = currentEntityId(entityType)
            ?: return Result.failure(IllegalStateException(missingEntityMessage(entityType)))
        if (isAwaiting(entityType, targetId)) {
            return Result.failure(IllegalStateException(SyncManager.AWAITING_MESSAGE))
        }
        val result = apiCall {
            backendApi.leave(entityType.toApiValue(), targetId)
        }
        result.onSuccess {
            if (entityType == ShareEntityType.LIST) {
                sessionManager.currentSession()?.user?.id?.let { uid ->
                    activeListStore.set(uid, null)
                }
            }
            runCatching { syncManager.syncNow() }
        }
        return result
    }

    override suspend fun acceptInvite(inviteId: String): Result<Unit> {
        val result = apiCall { backendApi.acceptInvite(inviteId.lowercase()) }
        result.onSuccess { invite ->
            if (invite.entityType == "list") {
                sessionManager.currentSession()?.user?.id?.let { uid ->
                    activeListStore.set(uid, invite.entityId.lowercase())
                }
            }
            runCatching { syncManager.syncNow() }
        }
        return result.map { Unit }
    }

    override suspend fun declineInvite(inviteId: String): Result<Unit> {
        val result = apiCall { backendApi.declineInvite(inviteId.lowercase()) }
        result.onSuccess { runCatching { syncManager.syncNow() } }
        return result.map { Unit }
    }

    override suspend fun cancelInvite(inviteId: String): Result<Unit> {
        val result = apiCall { backendApi.cancelInvite(inviteId.lowercase()) }
        result.onSuccess { runCatching { syncManager.syncNow() } }
        return result.map { Unit }
    }

    private suspend fun resolveEntityId(entityType: ShareEntityType): String? {
        val uid = sessionManager.currentSession()?.user?.id
        return when (entityType) {
            ShareEntityType.LIST -> {
                val lists = dao.getActiveLists()
                val stored = uid?.let { activeListStore.get(it) }
                stored?.takeIf { id -> lists.any { it.id == id } } ?: lists.firstOrNull()?.id
            }
            ShareEntityType.BASE -> dao.getActiveBaseBaskets().firstOrNull()?.id
            ShareEntityType.PLAN -> dao.getActivePlans().firstOrNull()?.id
            ShareEntityType.RECIPE -> dao.getActiveRecipes().firstOrNull()?.id
        }
    }

    private suspend fun isAwaiting(entityType: ShareEntityType, entityId: String): Boolean =
        when (entityType) {
            ShareEntityType.LIST -> dao.getList(entityId)?.migrationStatus == MIGRATION_AWAITING
            ShareEntityType.BASE -> dao.getBaseBasket(entityId)?.migrationStatus == MIGRATION_AWAITING
            ShareEntityType.PLAN -> dao.getPlan(entityId)?.migrationStatus == MIGRATION_AWAITING
            ShareEntityType.RECIPE -> dao.getRecipe(entityId)?.migrationStatus == MIGRATION_AWAITING
        }

    private suspend fun <T> apiCall(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(IllegalStateException(e.toUserMessage(), e))
    }

    private fun InviteEntity.toPendingInvite(): PendingInvite? {
        if (status.lowercase() != "pending") return null
        return PendingInvite(
            id = id,
            entityType = apiShareEntityType(entityType),
            entityId = entityId,
            fromName = fromDisplayName,
            fromEmail = fromEmail,
            role = apiShareRole(role),
            createdAt = createdAt.takeIf { it > 0 }?.let(Instant::ofEpochMilli),
        )
    }

    private fun InviteEntity.toSentInvite(): SentInvite = SentInvite(
        id = id,
        toEmail = toEmail,
        role = apiShareRole(role),
        entityType = apiShareEntityType(entityType),
        status = status.uppercase(),
        createdAt = createdAt.takeIf { it > 0 }?.let(Instant::ofEpochMilli),
    )

    private fun missingEntityMessage(entityType: ShareEntityType): String = when (entityType) {
        ShareEntityType.LIST -> "Сначала создайте список"
        ShareEntityType.BASE -> "Сначала откройте «Базу»"
        ShareEntityType.PLAN -> "Сначала откройте «План»"
        ShareEntityType.RECIPE -> "Сначала откройте рецепт"
    }
}
