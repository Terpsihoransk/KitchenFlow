package ru.kitchenflow.core.data.sync

import androidx.room.withTransaction
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import ru.kitchenflow.core.data.ActiveListStore
import ru.kitchenflow.core.data.backend.basePutBody
import ru.kitchenflow.core.data.backend.listPutBody
import ru.kitchenflow.core.data.backend.planPutBody
import ru.kitchenflow.core.data.backend.toJsonString
import ru.kitchenflow.core.data.local.BaseBasketEntity
import ru.kitchenflow.core.data.local.InviteEntity
import ru.kitchenflow.core.data.local.KitchenDatabase
import ru.kitchenflow.core.data.local.ListEntity
import ru.kitchenflow.core.data.local.LocalDao
import ru.kitchenflow.core.data.local.MembershipEntity
import ru.kitchenflow.core.data.local.OutboxEntity
import ru.kitchenflow.core.data.local.PlanEntity
import ru.kitchenflow.core.data.local.RecipeEntity
import ru.kitchenflow.core.data.local.inviteToEntity
import ru.kitchenflow.core.data.local.toDomain
import ru.kitchenflow.core.data.local.toEntity
import ru.kitchenflow.core.data.session.SessionManager
import ru.kitchenflow.core.network.ApiConfig
import ru.kitchenflow.core.network.ApiException
import ru.kitchenflow.core.network.BackendApi
import ru.kitchenflow.core.network.BaseBasketDto
import ru.kitchenflow.core.network.BaseItemDto
import ru.kitchenflow.core.network.ListDto
import ru.kitchenflow.core.network.ListItemDto
import ru.kitchenflow.core.network.PlanDto
import ru.kitchenflow.core.network.PlanEntryDto
import ru.kitchenflow.core.network.RecipeDto
import ru.kitchenflow.core.network.SyncSnapshotDto
import ru.kitchenflow.core.network.InviteListsDto
import ru.kitchenflow.core.network.toUserMessage

enum class SyncStatus {
    SYNCED,
    SAVING,
    OFFLINE,
}

@Singleton
class SyncManager @Inject constructor(
    private val database: KitchenDatabase,
    private val dao: LocalDao,
    private val api: BackendApi,
    private val sessionManager: SessionManager,
    private val networkMonitor: ru.kitchenflow.core.network.NetworkMonitor,
    private val apiConfig: ApiConfig,
    private val activeListStore: ActiveListStore,
    private val json: Json,
) {
    private val syncMutex = Mutex()
    private val flushMutex = Mutex()
    private val syncRequests = Channel<Unit>(Channel.CONFLATED)
    private val flushRequests = Channel<Unit>(Channel.CONFLATED)

    val status: Flow<SyncStatus> = combine(
        dao.observeOutboxCount(),
        networkMonitor.isOnline,
    ) { pending, online ->
        when {
            !online -> SyncStatus.OFFLINE
            pending > 0 -> SyncStatus.SAVING
            else -> SyncStatus.SYNCED
        }
    }.distinctUntilChanged()

    fun requestSync() {
        syncRequests.trySend(Unit)
    }

    fun requestFlush() {
        flushRequests.trySend(Unit)
    }

    suspend fun syncNow() {
        if (!apiConfig.isConfigured || sessionManager.currentSession() == null) return
        syncMutex.withLock {
            flushMutex.withLock { performSync() }
        }
    }

    suspend fun flushNow(): Boolean {
        if (!apiConfig.isConfigured || sessionManager.currentSession() == null) return false
        return flushMutex.withLock {
            flushLoop(once = true)
            dao.pendingOutboxCount() == 0
        }
    }

    suspend fun runForeground() = coroutineScope {
        requestSync()
        requestFlush()
        val networkJob = launch {
            networkMonitor.isOnline.collect { online ->
                if (online) {
                    requestSync()
                    requestFlush()
                }
            }
        }
        val syncJob = launch {
            for (request in syncRequests) {
                if (sessionManager.currentSession() != null) {
                    syncMutex.withLock {
                        flushMutex.withLock {
                            try {
                                performSync()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Throwable) {
                                // Сбой синхронизации повторится при следующем запросе или возврате сети.
                            }
                        }
                    }
                }
            }
        }
        val flushJob = launch {
            for (request in flushRequests) {
                if (sessionManager.currentSession() != null) {
                    flushMutex.withLock { flushLoop(once = false) }
                }
            }
        }
        val sseJob = launch { sseLoop() }
        listOf(networkJob, syncJob, flushJob, sseJob).joinAll()
    }

    private suspend fun performSync() {
        val snapshot = api.getSync()
        val invites = runCatching { api.getInvites() }.getOrNull()
        val defaultsCreated = database.withTransaction {
            applySnapshotToDao(dao, snapshot, invites)
            provisionDefaultsIfNeeded()
        }
        if (defaultsCreated) requestFlush()
    }

    private suspend fun provisionDefaultsIfNeeded(): Boolean {
        val session = sessionManager.currentSession() ?: return false
        val userId = session.user.id
        val now = System.currentTimeMillis()
        val start = LocalDate.now().with(DayOfWeek.MONDAY)
        val end = start.plusDays(6)
        var created = false

        if (dao.getActiveLists().isEmpty()) {
            val id = UUID.randomUUID().toString().lowercase()
            val entity = ListEntity(
                id = id,
                ownerId = userId,
                title = "Покупки",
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
            insertOwnerMembership(userId, "list", id, session, now)
            dao.insertOutbox(
                OutboxEntity(
                    entityType = "list",
                    entityId = id,
                    parentId = null,
                    method = "PUT",
                    path = "/api/v1/lists/$id",
                    bodyJson = listPutBody(entity.toDomain(emptyList())).toJsonString(),
                    createdAt = now,
                ),
            )
            created = true
        }

        if (dao.getActiveBaseBaskets().isEmpty()) {
            val id = UUID.randomUUID().toString().lowercase()
            val entity = BaseBasketEntity(
                id = id,
                ownerId = userId,
                title = "Базовая корзина",
                role = "owner",
                migrationStatus = null,
                deleted = false,
                revision = 0,
                createdAt = now,
                updatedAt = now,
                pending = true,
            )
            dao.upsertBaseBaskets(listOf(entity))
            insertOwnerMembership(userId, "base", id, session, now)
            dao.insertOutbox(
                OutboxEntity(
                    entityType = "base",
                    entityId = id,
                    parentId = null,
                    method = "PUT",
                    path = "/api/v1/base-baskets/$id",
                    bodyJson = basePutBody(entity.title).toJsonString(),
                    createdAt = now,
                ),
            )
            created = true
        }

        if (dao.getActivePlans().isEmpty()) {
            val id = UUID.randomUUID().toString().lowercase()
            val entity = PlanEntity(
                id = id,
                ownerId = userId,
                title = "Неделя",
                startDate = start.toString(),
                endDate = end.toString(),
                role = "owner",
                migrationStatus = null,
                deleted = false,
                revision = 0,
                createdAt = now,
                updatedAt = now,
                pending = true,
            )
            dao.upsertPlans(listOf(entity))
            insertOwnerMembership(userId, "plan", id, session, now)
            dao.insertOutbox(
                OutboxEntity(
                    entityType = "plan",
                    entityId = id,
                    parentId = null,
                    method = "PUT",
                    path = "/api/v1/plans/$id",
                    bodyJson = planPutBody(entity.title, entity.startDate, entity.endDate).toJsonString(),
                    createdAt = now,
                ),
            )
            created = true
        }
        return created
    }

    private suspend fun insertOwnerMembership(
        userId: String,
        entityType: String,
        entityId: String,
        session: ru.kitchenflow.core.data.session.Session,
        now: Long,
    ) {
        dao.upsertMemberships(
            listOf(
                MembershipEntity(
                    entityType = entityType,
                    entityId = entityId,
                    userId = userId,
                    email = session.user.email.takeIf { it.isNotBlank() },
                    displayName = session.user.displayName.takeIf { it.isNotBlank() },
                    role = "owner",
                    createdAt = now,
                    updatedAt = now,
                ),
            ),
        )
    }

    private suspend fun flushLoop(once: Boolean) {
        var processed = false
        while (currentCoroutineContext().isActive) {
            if (sessionManager.currentSession() == null) break
            if (!networkMonitor.isOnline.first()) break
            val op = dao.getFirstOutbox() ?: break
            val now = System.currentTimeMillis()
            if (op.nextAttemptAt > now) {
                if (once) break
                delay(op.nextAttemptAt - now)
                continue
            }
            try {
                val response = api.executeMutation(op.method, op.path, op.bodyJson)
                dao.deleteOutbox(op.id)
                val remaining = dao.countOutboxForEntity(op.entityType, op.entityId)
                if (remaining == 0) {
                    if (op.method == "DELETE" || response == null) {
                        markSynced(op.entityType, op.entityId)
                    } else {
                        applyMutationResponse(op.entityType, response)
                    }
                }
                processed = true
            } catch (e: ApiException) {
                if (e.status == 401) break
                if (isRetryable(e)) {
                    val attempts = op.attempts + 1
                    val delayMs = outboxRetryDelayMs(attempts, e.retryAfterSeconds)
                    dao.updateOutbox(
                        op.copy(
                            attempts = attempts,
                            nextAttemptAt = System.currentTimeMillis() + delayMs,
                            lastError = e.code,
                        ),
                    )
                    if (once) break
                    delay(delayMs)
                } else {
                    dao.deleteOutbox(op.id)
                    if (dao.countOutboxForEntity(op.entityType, op.entityId) == 0) {
                        markSynced(op.entityType, op.entityId)
                    }
                    requestSync()
                }
            }
        }
        if (processed && dao.pendingOutboxCount() == 0) requestSync()
    }

    private fun isRetryable(e: ApiException): Boolean =
        e.isNetwork || e.status == 429 || (e.status ?: 0) in 500..599

    private suspend fun applyMutationResponse(entityType: String, body: String) {
        try {
            when (entityType) {
                "recipe" -> dao.upsertRecipes(
                    listOf(json.decodeFromString(RecipeDto.serializer(), body).toEntity(false)),
                )
                "list" -> dao.upsertLists(
                    listOf(json.decodeFromString(ListDto.serializer(), body).toEntity(false)),
                )
                "list_item" -> dao.upsertListItems(
                    listOf(json.decodeFromString(ListItemDto.serializer(), body).toEntity(false)),
                )
                "base" -> dao.upsertBaseBaskets(
                    listOf(json.decodeFromString(BaseBasketDto.serializer(), body).toEntity(false)),
                )
                "base_item" -> dao.upsertBaseItems(
                    listOf(json.decodeFromString(BaseItemDto.serializer(), body).toEntity(false)),
                )
                "plan" -> dao.upsertPlans(
                    listOf(json.decodeFromString(PlanDto.serializer(), body).toEntity(false)),
                )
                "plan_entry" -> dao.upsertPlanEntries(
                    listOf(json.decodeFromString(PlanEntryDto.serializer(), body).toEntity(false)),
                )
                else -> Unit
            }
        } catch (_: Exception) {
            requestSync()
        }
    }

    private suspend fun markSynced(entityType: String, entityId: String) {
        when (entityType) {
            "recipe" -> dao.markRecipeSynced(entityId)
            "list" -> dao.markListSynced(entityId)
            "list_item" -> dao.markListItemSynced(entityId)
            "base" -> dao.markBaseSynced(entityId)
            "base_item" -> dao.markBaseItemSynced(entityId)
            "plan" -> dao.markPlanSynced(entityId)
            "plan_entry" -> dao.markPlanEntrySynced(entityId)
        }
    }

    private suspend fun sseLoop() {
        var backoff = 1_000L
        while (currentCoroutineContext().isActive) {
            if (sessionManager.currentSession() == null) {
                delay(500)
                continue
            }
            if (!networkMonitor.isOnline.first()) {
                networkMonitor.isOnline.first { it }
            }
            try {
                api.consumeEvents(
                    onConnected = { backoff = 1_000L },
                    onChanged = { requestSync() },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (e is ApiException && e.code == "unauthorized") {
                    delay(500)
                    continue
                }
            }
            val wait = backoff
            backoff = (backoff * 2).coerceAtMost(30_000L)
            delay(wait)
        }
    }

    companion object {
        const val BUCKET_INCOMING = "incoming"
        const val BUCKET_SENT = "sent"
        const val AWAITING_MESSAGE = "Ждёт переезда других участников — доступно только чтение"
    }
}


/**
 * Применяет снимок `/sync`, не затирая локальные неотправленные сущности (pending = 1)
 * и их членство: такие записи остаются под управлением outbox до подтверждения сервером.
 */
internal suspend fun applySnapshotToDao(
    dao: LocalDao,
    snapshot: SyncSnapshotDto,
    invites: InviteListsDto?,
) {
    val pendingRecipes = dao.pendingRecipeIds().toSet()
    val pendingLists = dao.pendingListIds().toSet()
    val pendingListItems = dao.pendingListItemIds().toSet()
    val pendingBases = dao.pendingBaseIds().toSet()
    val pendingBaseItems = dao.pendingBaseItemIds().toSet()
    val pendingPlans = dao.pendingPlanIds().toSet()
    val pendingPlanEntries = dao.pendingPlanEntryIds().toSet()
    val pendingEntityIds = pendingRecipes + pendingLists + pendingListItems +
        pendingBases + pendingBaseItems + pendingPlans + pendingPlanEntries

    val localMemberships = dao.getAllMemberships().filter { it.entityId in pendingEntityIds }

    dao.deleteNonPendingRecipes()
    dao.upsertRecipes(snapshot.recipes.filter { it.id.lowercase() !in pendingRecipes }.map { it.toEntity(false) })

    dao.deleteNonPendingLists()
    dao.upsertLists(snapshot.lists.filter { it.id.lowercase() !in pendingLists }.map { it.toEntity(false) })

    dao.deleteNonPendingListItems()
    dao.upsertListItems(
        snapshot.listItems.filter { it.id.lowercase() !in pendingListItems }.map { it.toEntity(false) },
    )

    dao.deleteNonPendingBaseBaskets()
    dao.upsertBaseBaskets(
        snapshot.baseBaskets.filter { it.id.lowercase() !in pendingBases }.map { it.toEntity(false) },
    )

    dao.deleteNonPendingBaseItems()
    dao.upsertBaseItems(
        snapshot.baseItems.filter { it.id.lowercase() !in pendingBaseItems }.map { it.toEntity(false) },
    )

    dao.deleteNonPendingPlans()
    dao.upsertPlans(snapshot.plans.filter { it.id.lowercase() !in pendingPlans }.map { it.toEntity(false) })

    dao.deleteNonPendingPlanEntries()
    dao.upsertPlanEntries(
        snapshot.planEntries.filter { it.id.lowercase() !in pendingPlanEntries }.map { it.toEntity(false) },
    )

    dao.clearMemberships()
    val serverMemberships = snapshot.memberships.map { it.toEntity() }
    val preserved = localMemberships.filter { local ->
        serverMemberships.none {
            it.entityType == local.entityType && it.entityId == local.entityId && it.userId == local.userId
        }
    }
    dao.upsertMemberships(serverMemberships + preserved)

    if (invites != null) {
        dao.clearInviteBucket(SyncManager.BUCKET_INCOMING)
        dao.clearInviteBucket(SyncManager.BUCKET_SENT)
        val rows = invites.incoming.map { inviteToEntity(SyncManager.BUCKET_INCOMING, it) } +
            invites.sent.map { inviteToEntity(SyncManager.BUCKET_SENT, it) }
        if (rows.isNotEmpty()) dao.upsertInvites(rows)
    }
}

internal fun outboxRetryDelayMs(attempts: Int, retryAfterSeconds: Int?): Long {
    if (retryAfterSeconds != null) {
        return (retryAfterSeconds * 1000L).coerceIn(1_000L, 60_000L)
    }
    val exp = 1_000L shl (attempts - 1).coerceIn(0, 5)
    return exp.coerceAtMost(30_000L)
}
