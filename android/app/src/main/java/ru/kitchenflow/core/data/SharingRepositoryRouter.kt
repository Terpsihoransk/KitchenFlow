package ru.kitchenflow.core.data

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import ru.kitchenflow.core.auth.AuthRepository
import ru.kitchenflow.core.data.demo.DemoSharingRepository
import ru.kitchenflow.core.data.firestore.FirestoreSharingRepository
import ru.kitchenflow.core.domain.Member
import ru.kitchenflow.core.domain.PendingInvite
import ru.kitchenflow.core.domain.SentInvite
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.core.domain.ShareRole

@Singleton
class SharingRepositoryRouter @Inject constructor(
    private val firestore: FirestoreSharingRepository,
    private val demo: DemoSharingRepository,
    private val authRepository: AuthRepository,
) : SharingRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val useFirestore: Flow<Boolean> = authRepository.account
        .map { it != null && firestore.isAvailable }
        .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeMembers(
        entityType: ShareEntityType,
        entityId: String?,
    ): Flow<List<Member>> = useFirestore.flatMapLatest { useRemote ->
        if (useRemote) {
            firestore.observeMembers(entityType, entityId).catch { emit(emptyList()) }
        } else {
            demo.observeMembers(entityType, entityId)
        }
    }

    override suspend fun invite(
        entityType: ShareEntityType,
        entityId: String?,
        email: String,
        role: ShareRole,
    ): Result<Unit> =
        if (useFirestore.first()) {
            firestore.invite(entityType, entityId, email, role)
        } else {
            demo.invite(entityType, entityId, email, role)
        }

    override suspend fun currentEntityId(entityType: ShareEntityType): String? =
        if (useFirestore.first()) {
            firestore.currentEntityId(entityType)
        } else {
            demo.currentEntityId(entityType)
        }

    override suspend fun removeMember(
        entityType: ShareEntityType,
        entityId: String,
        memberUid: String,
    ): Result<Unit> =
        if (useFirestore.first()) {
            firestore.removeMember(entityType, entityId, memberUid)
        } else {
            demo.removeMember(entityType, entityId, memberUid)
        }

    override suspend fun leave(entityType: ShareEntityType): Result<Unit> =
        if (useFirestore.first()) {
            firestore.leave(entityType)
        } else {
            demo.leave(entityType)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observePendingInvites(): Flow<List<PendingInvite>> =
        useFirestore.flatMapLatest { useRemote ->
            if (useRemote) {
                firestore.observePendingInvites().catch { emit(emptyList()) }
            } else {
                demo.observePendingInvites()
            }
        }

    override suspend fun acceptInvite(inviteId: String): Result<Unit> =
        if (useFirestore.first()) {
            firestore.acceptInvite(inviteId)
        } else {
            demo.acceptInvite(inviteId)
        }

    override suspend fun declineInvite(inviteId: String): Result<Unit> =
        if (useFirestore.first()) {
            firestore.declineInvite(inviteId)
        } else {
            demo.declineInvite(inviteId)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeSentInvites(): Flow<List<SentInvite>> =
        useFirestore.flatMapLatest { useRemote ->
            if (useRemote) {
                firestore.observeSentInvites().catch { emit(emptyList()) }
            } else {
                demo.observeSentInvites()
            }
        }

    override suspend fun cancelInvite(inviteId: String): Result<Unit> =
        if (useFirestore.first()) {
            firestore.cancelInvite(inviteId)
        } else {
            demo.cancelInvite(inviteId)
        }
}
