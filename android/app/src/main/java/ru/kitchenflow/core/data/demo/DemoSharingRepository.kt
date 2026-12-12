package ru.kitchenflow.core.data.demo

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ru.kitchenflow.core.data.SharingRepository
import ru.kitchenflow.core.domain.Member
import ru.kitchenflow.core.domain.PendingInvite
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.core.domain.ShareRole
import ru.kitchenflow.core.domain.looksLikeEmail

@Singleton
class DemoSharingRepository @Inject constructor() : SharingRepository {
    private val membersByType: Map<ShareEntityType, MutableStateFlow<List<Member>>> =
        ShareEntityType.entries.associateWith { MutableStateFlow(initialMembers()) }

    private val pendingInvites = MutableStateFlow<List<PendingInvite>>(emptyList())

    internal constructor(initialInvites: List<PendingInvite>) : this() {
        pendingInvites.value = initialInvites
    }

    override fun observeMembers(entityType: ShareEntityType): Flow<List<Member>> =
        membersByType.getValue(entityType).asStateFlow()

    override fun observePendingInvites(): Flow<List<PendingInvite>> =
        pendingInvites.asStateFlow()

    override suspend fun invite(
        entityType: ShareEntityType,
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
        membersByType.getValue(entityType).update { current ->
            if (current.any { it.email?.lowercase() == normalized }) {
                current.map {
                    if (it.email?.lowercase() == normalized) it.copy(role = role) else it
                }
            } else {
                current + Member(
                    uid = "demo-${normalized.hashCode()}",
                    email = normalized,
                    displayName = normalized.substringBefore("@"),
                    role = role,
                )
            }
        }
        return Result.success(Unit)
    }

    override suspend fun acceptInvite(inviteId: String): Result<Unit> {
        pendingInvites.update { invites -> invites.filterNot { it.id == inviteId } }
        return Result.success(Unit)
    }

    override suspend fun declineInvite(inviteId: String): Result<Unit> {
        pendingInvites.update { invites -> invites.filterNot { it.id == inviteId } }
        return Result.success(Unit)
    }

    private fun initialMembers(): List<Member> = listOf(
        Member(
            uid = "demo-owner",
            email = "you@example.com",
            displayName = "Вы",
            role = ShareRole.OWNER,
            isCurrentUser = true,
        ),
        Member(
            uid = "demo-editor",
            email = "maxim@example.com",
            displayName = "Максим",
            role = ShareRole.EDITOR,
        ),
    )
}
