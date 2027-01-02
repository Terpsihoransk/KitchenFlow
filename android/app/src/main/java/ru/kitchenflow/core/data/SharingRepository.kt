package ru.kitchenflow.core.data

import kotlinx.coroutines.flow.Flow
import ru.kitchenflow.core.domain.Member
import ru.kitchenflow.core.domain.PendingInvite
import ru.kitchenflow.core.domain.SentInvite
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.core.domain.ShareRole

interface SharingRepository {
    /**
     * Участники конкретной сущности. Если [entityId] не передан, берётся самая свежая
     * сущность, где текущий пользователь состоит в memberUids.
     */
    fun observeMembers(entityType: ShareEntityType, entityId: String? = null): Flow<List<Member>>

    fun observePendingInvites(): Flow<List<PendingInvite>>

    fun observeSentInvites(): Flow<List<SentInvite>>

    /** Ждёт переезда других участников: участники, приглашения и роли только для чтения. */
    fun observeAwaiting(entityType: ShareEntityType, entityId: String? = null): Flow<Boolean>

    suspend fun currentEntityId(entityType: ShareEntityType): String?

    suspend fun refresh(): Result<Unit>

    suspend fun invite(
        entityType: ShareEntityType,
        entityId: String? = null,
        email: String,
        role: ShareRole,
    ): Result<Unit>

    suspend fun removeMember(
        entityType: ShareEntityType,
        entityId: String,
        memberUid: String,
    ): Result<Unit>

    suspend fun changeMemberRole(
        entityType: ShareEntityType,
        entityId: String,
        memberUid: String,
        role: ShareRole,
    ): Result<Unit>

    suspend fun leave(entityType: ShareEntityType): Result<Unit>

    suspend fun acceptInvite(inviteId: String): Result<Unit>

    suspend fun declineInvite(inviteId: String): Result<Unit>

    suspend fun cancelInvite(inviteId: String): Result<Unit>
}
