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
import ru.kitchenflow.core.domain.SentInvite
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.core.domain.ShareRole
import ru.kitchenflow.core.domain.looksLikeEmail

@Singleton
class DemoSharingRepository @Inject constructor() : SharingRepository {
    private var currentUid: String = OWNER_UID

    private val membersByType: Map<ShareEntityType, MutableStateFlow<List<Member>>> =
        ShareEntityType.entries.associateWith { MutableStateFlow(initialMembers()) }

    private val pendingInvites = MutableStateFlow<List<PendingInvite>>(emptyList())
    private val sentInvites = MutableStateFlow<List<SentInvite>>(emptyList())

    internal constructor(initialInvites: List<PendingInvite>) : this(initialInvites, OWNER_UID)

    internal constructor(
        initialInvites: List<PendingInvite>,
        currentUid: String,
    ) : this(initialInvites, currentUid, emptyList())

    internal constructor(
        initialInvites: List<PendingInvite>,
        currentUid: String,
        initialSentInvites: List<SentInvite>,
    ) : this() {
        this.currentUid = currentUid
        pendingInvites.value = initialInvites
        sentInvites.value = initialSentInvites
        membersByType.values.forEach { members -> members.value = initialMembers() }
    }

    override fun observeMembers(
        entityType: ShareEntityType,
        entityId: String?,
    ): Flow<List<Member>> = membersByType.getValue(entityType).asStateFlow()

    override fun observePendingInvites(): Flow<List<PendingInvite>> =
        pendingInvites.asStateFlow()

    override fun observeSentInvites(): Flow<List<SentInvite>> =
        sentInvites.asStateFlow()

    override fun observeAwaiting(entityType: ShareEntityType, entityId: String?): Flow<Boolean> =
        MutableStateFlow(false)

    override suspend fun currentEntityId(entityType: ShareEntityType): String =
        "demo_${entityType.name.lowercase()}"

    override suspend fun refresh(): Result<Unit> = Result.success(Unit)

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

    override suspend fun removeMember(
        entityType: ShareEntityType,
        entityId: String,
        memberUid: String,
    ): Result<Unit> {
        val members = membersByType.getValue(entityType)
        val me = members.value.firstOrNull { it.uid == currentUid }
        if (me?.role != ShareRole.OWNER) {
            return Result.failure(IllegalStateException("Удалять участников может только владелец"))
        }
        val target = members.value.firstOrNull { it.uid == memberUid }
            ?: return Result.failure(IllegalStateException("Участник не найден"))
        if (target.role == ShareRole.OWNER) {
            return Result.failure(IllegalStateException("Владельца удалить нельзя"))
        }
        members.update { current -> current.filterNot { it.uid == memberUid } }
        return Result.success(Unit)
    }

    override suspend fun changeMemberRole(
        entityType: ShareEntityType,
        entityId: String,
        memberUid: String,
        role: ShareRole,
    ): Result<Unit> {
        val members = membersByType.getValue(entityType)
        val me = members.value.firstOrNull { it.uid == currentUid }
        if (me?.role != ShareRole.OWNER) {
            return Result.failure(IllegalStateException("Менять роли может только владелец"))
        }
        val target = members.value.firstOrNull { it.uid == memberUid }
            ?: return Result.failure(IllegalStateException("Участник не найден"))
        if (target.role == ShareRole.OWNER) {
            return Result.failure(IllegalStateException("Роль владельца изменить нельзя"))
        }
        members.update { current ->
            current.map { if (it.uid == memberUid) it.copy(role = role) else it }
        }
        return Result.success(Unit)
    }

    override suspend fun leave(entityType: ShareEntityType): Result<Unit> {
        val members = membersByType.getValue(entityType)
        val me = members.value.firstOrNull { it.uid == currentUid }
            ?: return Result.failure(IllegalStateException("Вы не участник"))
        if (me.role == ShareRole.OWNER) {
            return Result.failure(IllegalStateException("Владелец не может выйти"))
        }
        members.update { current -> current.filterNot { it.uid == currentUid } }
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

    override suspend fun cancelInvite(inviteId: String): Result<Unit> {
        val wasSent = sentInvites.value.any { it.id == inviteId }
        sentInvites.update { invites -> invites.filterNot { it.id == inviteId } }
        val wasPending = pendingInvites.value.any { it.id == inviteId }
        pendingInvites.update { invites -> invites.filterNot { it.id == inviteId } }
        return if (wasSent || wasPending) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException("Приглашение не найдено"))
        }
    }

    private fun initialMembers(): List<Member> = listOf(
        Member(
            uid = OWNER_UID,
            email = "you@example.com",
            displayName = if (currentUid == OWNER_UID) "Вы" else "Анна",
            role = ShareRole.OWNER,
            isCurrentUser = currentUid == OWNER_UID,
        ),
        Member(
            uid = EDITOR_UID,
            email = "maxim@example.com",
            displayName = if (currentUid == EDITOR_UID) "Вы" else "Максим",
            role = ShareRole.EDITOR,
            isCurrentUser = currentUid == EDITOR_UID,
        ),
    )

    private companion object {
        const val OWNER_UID = "demo-owner"
        const val EDITOR_UID = "demo-editor"
    }
}
