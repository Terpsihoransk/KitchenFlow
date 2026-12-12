package ru.kitchenflow.core.data

import kotlinx.coroutines.flow.Flow
import ru.kitchenflow.core.domain.Member
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.core.domain.ShareRole

interface SharingRepository {
    fun observeMembers(entityType: ShareEntityType): Flow<List<Member>>

    suspend fun invite(
        entityType: ShareEntityType,
        email: String,
        role: ShareRole,
    ): Result<Unit>

    /** Принимает все ожидающие приглашения на email текущего пользователя. */
    suspend fun acceptPendingInvites(): Result<Int>
}
