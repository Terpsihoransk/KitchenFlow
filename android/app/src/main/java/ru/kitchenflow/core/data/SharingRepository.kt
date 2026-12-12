package ru.kitchenflow.core.data

import kotlinx.coroutines.flow.Flow
import ru.kitchenflow.core.domain.Member
import ru.kitchenflow.core.domain.PendingInvite
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.core.domain.ShareRole

interface SharingRepository {
    fun observeMembers(entityType: ShareEntityType): Flow<List<Member>>

    fun observePendingInvites(): Flow<List<PendingInvite>>

    suspend fun invite(
        entityType: ShareEntityType,
        email: String,
        role: ShareRole,
    ): Result<Unit>

    suspend fun acceptInvite(inviteId: String): Result<Unit>

    suspend fun declineInvite(inviteId: String): Result<Unit>
}
