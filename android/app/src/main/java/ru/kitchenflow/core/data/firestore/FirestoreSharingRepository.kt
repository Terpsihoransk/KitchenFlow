package ru.kitchenflow.core.data.firestore

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import ru.kitchenflow.core.data.ActiveListStore
import ru.kitchenflow.core.data.MembershipSignal
import ru.kitchenflow.core.data.SharingRepository
import ru.kitchenflow.core.domain.Member
import ru.kitchenflow.core.domain.PendingInvite
import ru.kitchenflow.core.domain.SentInvite
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.core.domain.ShareRole
import ru.kitchenflow.core.domain.looksLikeEmail

@Singleton
class FirestoreSharingRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val membershipSignal: MembershipSignal,
    private val activeListStore: ActiveListStore,
) : SharingRepository {

    private val firestore: FirebaseFirestore? by lazy {
        runCatching {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                FirebaseFirestore.getInstance()
            } else {
                null
            }
        }.getOrNull()
    }

    val isAvailable: Boolean get() = firestore != null

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeMembers(
        entityType: ShareEntityType,
        entityId: String?,
    ): Flow<List<Member>> = membershipSignal.changed.flatMapLatest {
        flow {
            val db = firestore
            val uid = currentUid()
            if (db == null || uid == null) {
                emit(emptyList())
                return@flow
            }
            val targetId = entityId ?: resolveEntityId(db, entityType, uid)
            if (targetId == null) {
                emit(emptyList())
                return@flow
            }
            emitAll(observeEntity(db, entityType, targetId, uid))
        }
    }

    override suspend fun invite(
        entityType: ShareEntityType,
        entityId: String?,
        email: String,
        role: ShareRole,
    ): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        val normalized = email.trim().lowercase()
        if (!normalized.looksLikeEmail()) {
            return Result.failure(IllegalArgumentException("Укажите email"))
        }
        if (role == ShareRole.OWNER) {
            return Result.failure(IllegalArgumentException("Владелец уже есть"))
        }
        val targetId = entityId ?: resolveEntityId(db, entityType, uid)
            ?: return Result.failure(IllegalStateException(missingEntityMessage(entityType)))
        return runCatching {
            val snapshot = db.collection(collection(entityType)).document(targetId).get().await()
            val knownEmails = (snapshot.get("memberProfiles") as? Map<*, *>)
                ?.values
                ?.mapNotNull { (it as? Map<*, *>)?.get("email") as? String }
                ?.map { it.lowercase() }
                .orEmpty()
            if (normalized in knownEmails) {
                throw IllegalStateException("Этот человек уже в списке")
            }

            val now = Timestamp.now()
            val inviteId = "${entityType.name}_${targetId}_$normalized"
            db.collection(INVITES).document(inviteId)
                .set(
                    mapOf(
                        "entityType" to entityType.name,
                        "entityId" to targetId,
                        "toEmailLower" to normalized,
                        "toUid" to null,
                        "role" to role.name.lowercase(),
                        "fromUid" to uid,
                        "fromEmail" to currentEmail(),
                        "fromName" to displayName(),
                        "status" to "PENDING",
                        "createdAt" to now,
                        "updatedAt" to now,
                        "expiresAt" to Timestamp(Date(System.currentTimeMillis() + INVITE_TTL_MS)),
                    ),
                )
                .await()
            Unit
        }.recoverCatching { error ->
            throw IllegalStateException(
                error.message?.takeIf { it.isNotBlank() } ?: "Не удалось отправить приглашение",
            )
        }
    }

    override suspend fun currentEntityId(entityType: ShareEntityType): String? {
        val db = firestore ?: return null
        val uid = currentUid() ?: return null
        return resolveEntityId(db, entityType, uid)
    }

    override suspend fun removeMember(
        entityType: ShareEntityType,
        entityId: String,
        memberUid: String,
    ): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        val result = runCatching {
            val ref = db.collection(collection(entityType)).document(entityId)
            val snapshot = ref.get().await()
            if (!snapshot.exists()) throw IllegalStateException(missingEntityMessage(entityType))
            val ownerUid = snapshot.getString("ownerUid")
                ?: throw IllegalStateException("У сущности нет владельца")
            if (ownerUid != uid) {
                throw IllegalStateException("Удалять участников может только владелец")
            }
            if (memberUid == ownerUid) {
                throw IllegalStateException("Владельца удалить нельзя")
            }
            val members = (snapshot.get("memberUids") as? List<*>)
                ?.filterIsInstance<String>()
                .orEmpty()
            if (memberUid !in members) {
                throw IllegalStateException("Участник не найден")
            }
            db.batch()
                .update(
                    ref,
                    mapOf(
                        "memberUids" to FieldValue.arrayRemove(memberUid),
                        "roles.$memberUid" to FieldValue.delete(),
                        "memberProfiles.$memberUid" to FieldValue.delete(),
                        "updatedAt" to Timestamp.now(),
                    ),
                )
                .commit()
                .await()
            Unit
        }
        if (result.isSuccess) membershipSignal.notifyChanged()
        return result.recoverCatching { error ->
            throw IllegalStateException(
                error.message?.takeIf { it.isNotBlank() } ?: "Не удалось удалить участника",
            )
        }
    }

    override suspend fun leave(entityType: ShareEntityType): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        val result = runCatching {
            val entityId = resolveEntityId(db, entityType, uid)
                ?: throw IllegalStateException(missingEntityMessage(entityType))
            val ref = db.collection(collection(entityType)).document(entityId)
            val snapshot = ref.get().await()
            if (!snapshot.exists()) throw IllegalStateException(missingEntityMessage(entityType))
            if (snapshot.getString("ownerUid") == uid) {
                throw IllegalStateException("Владелец не может выйти")
            }
            val members = (snapshot.get("memberUids") as? List<*>)
                ?.filterIsInstance<String>()
                .orEmpty()
            if (uid !in members) throw IllegalStateException("Вы не участник")
            db.batch()
                .update(
                    ref,
                    mapOf(
                        "memberUids" to FieldValue.arrayRemove(uid),
                        "roles.$uid" to FieldValue.delete(),
                        "memberProfiles.$uid" to FieldValue.delete(),
                        "updatedAt" to Timestamp.now(),
                    ),
                )
                .commit()
                .await()
            Unit
        }
        if (result.isSuccess) {
            if (entityType == ShareEntityType.LIST) activeListStore.set(uid, null)
            membershipSignal.notifyChanged()
        }
        return result.recoverCatching { error ->
            throw IllegalStateException(
                error.message?.takeIf { it.isNotBlank() } ?: "Не удалось выйти",
            )
        }
    }

    override fun observePendingInvites(): Flow<List<PendingInvite>> = callbackFlow {
        val db = firestore
        val email = currentEmail()
        if (db == null || email == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val registration: ListenerRegistration = db.collection(INVITES)
            .whereEqualTo("toEmailLower", email)
            .whereEqualTo("status", "PENDING")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents?.mapNotNull { it.toPendingInvite() }.orEmpty())
            }
        awaitClose { registration.remove() }
    }

    override fun observeSentInvites(): Flow<List<SentInvite>> = callbackFlow {
        val db = firestore
        val uid = currentUid()
        if (db == null || uid == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val registration: ListenerRegistration = db.collection(INVITES)
            .whereEqualTo("fromUid", uid)
            .whereEqualTo("status", "PENDING")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents?.mapNotNull { it.toSentInvite() }.orEmpty())
            }
        awaitClose { registration.remove() }
    }

    override suspend fun acceptInvite(inviteId: String): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val email = currentEmail() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        var joinedListId: String? = null
        val result = runCatching {
            val inviteRef = db.collection(INVITES).document(inviteId)
            val invite = inviteRef.get().await()
            if (!invite.exists()) throw IllegalStateException("Приглашение не найдено")
            if (invite.getString("toEmailLower") != email) {
                throw IllegalStateException("Приглашение отправлено на другой адрес")
            }
            if (invite.getString("status") != "PENDING") {
                throw IllegalStateException("Приглашение уже обработано")
            }
            val entityType = invite.getString("entityType")
                ?.let { runCatching { ShareEntityType.valueOf(it) }.getOrNull() }
                ?: throw IllegalStateException("Неизвестный тип объекта")
            val entityId = invite.getString("entityId")
                ?: throw IllegalStateException("Объект не найден")
            val role = invite.getString("role") ?: "viewer"
            val fromUid = invite.getString("fromUid")
            val entityRef = db.collection(collection(entityType)).document(entityId)
            val entity = entityRef.get().await()
            if (!entity.exists()) throw IllegalStateException("Объект больше не доступен")

            val members = (entity.get("memberUids") as? List<*>)
                ?.filterIsInstance<String>()
                .orEmpty()
            val profiles = entity.get("memberProfiles") as? Map<*, *>
            val now = Timestamp.now()
            val batch = db.batch()
            if (uid !in members) {
                val updates = mutableMapOf<String, Any?>(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "roles.$uid" to role,
                    "updatedAt" to now,
                )
                if (profiles?.containsKey(uid) != true) {
                    updates["memberProfiles.$uid"] = mapOf(
                        "email" to email,
                        "displayName" to displayName(),
                    )
                }
                if (fromUid != null && profiles?.containsKey(fromUid) != true) {
                    updates["memberProfiles.$fromUid"] = mapOf(
                        "email" to invite.getString("fromEmail"),
                        "displayName" to invite.getString("fromName"),
                    )
                }
                batch.update(entityRef, updates)
            }
            batch.update(
                inviteRef,
                mapOf(
                    "status" to "ACCEPTED",
                    "toUid" to uid,
                    "updatedAt" to now,
                ),
            )
            batch.commit().await()
            if (entityType == ShareEntityType.LIST) joinedListId = entityId
            Unit
        }
        if (result.isSuccess) {
            joinedListId?.let { activeListStore.set(uid, it) }
            membershipSignal.notifyChanged()
        }
        return result.recoverCatching { error ->
            throw IllegalStateException(
                error.message?.takeIf { it.isNotBlank() } ?: "Не удалось принять приглашение",
            )
        }
    }

    override suspend fun declineInvite(inviteId: String): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        return runCatching {
            db.collection(INVITES).document(inviteId)
                .update(
                    mapOf(
                        "status" to "DECLINED",
                        "updatedAt" to Timestamp.now(),
                    ),
                )
                .await()
            Unit
        }.recoverCatching { error ->
            throw IllegalStateException(
                error.message?.takeIf { it.isNotBlank() } ?: "Не удалось отклонить приглашение",
            )
        }
    }

    override suspend fun cancelInvite(inviteId: String): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        return runCatching {
            db.collection(INVITES).document(inviteId).delete().await()
            Unit
        }.recoverCatching { error ->
            throw IllegalStateException(
                error.message?.takeIf { it.isNotBlank() } ?: "Не удалось отменить приглашение",
            )
        }
    }

    private fun DocumentSnapshot.toPendingInvite(): PendingInvite? {
        val entityType = getString("entityType")
            ?.let { runCatching { ShareEntityType.valueOf(it) }.getOrNull() }
            ?: return null
        val entityId = getString("entityId") ?: return null
        val role = getString("role")
            ?.let { runCatching { ShareRole.valueOf(it.uppercase()) }.getOrNull() }
            ?: ShareRole.VIEWER
        return PendingInvite(
            id = id,
            entityType = entityType,
            entityId = entityId,
            fromName = getString("fromName"),
            fromEmail = getString("fromEmail"),
            role = role,
            createdAt = getTimestamp("createdAt")?.toDate()?.toInstant(),
        )
    }

    private fun DocumentSnapshot.toSentInvite(): SentInvite? {
        val entityType = getString("entityType")
            ?.let { runCatching { ShareEntityType.valueOf(it) }.getOrNull() }
            ?: return null
        val role = getString("role")
            ?.let { runCatching { ShareRole.valueOf(it.uppercase()) }.getOrNull() }
            ?: ShareRole.VIEWER
        return SentInvite(
            id = id,
            toEmail = getString("toEmailLower").orEmpty(),
            role = role,
            entityType = entityType,
            status = getString("status") ?: "PENDING",
            createdAt = getTimestamp("createdAt")?.toDate()?.toInstant(),
        )
    }

    private fun observeEntity(
        db: FirebaseFirestore,
        entityType: ShareEntityType,
        entityId: String,
        uid: String,
    ): Flow<List<Member>> = callbackFlow {
        val registration: ListenerRegistration = db.collection(collection(entityType))
            .document(entityId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val data = snapshot?.takeIf { it.exists() }?.data
                trySend(mapMembers(data, uid))
            }
        awaitClose { registration.remove() }
    }

    private suspend fun resolveEntityId(
        db: FirebaseFirestore,
        entityType: ShareEntityType,
        uid: String,
    ): String? = db.collection(collection(entityType))
        .whereArrayContains("memberUids", uid)
        .whereEqualTo("deleted", false)
        .orderBy("updatedAt", Query.Direction.DESCENDING)
        .limit(1)
        .get()
        .await()
        .documents
        .firstOrNull()
        ?.id

    private fun mapMembers(data: Map<String, Any?>?, currentUid: String): List<Member> {
        if (data == null) return emptyList()
        val ownerUid = data["ownerUid"] as? String
        val memberUids = (data["memberUids"] as? List<*>)
            ?.filterIsInstance<String>()
            .orEmpty()
        val roles = (data["roles"] as? Map<*, *>)
            ?.entries
            ?.associate { it.key.toString() to it.value.toString() }
            .orEmpty()
        val profiles = (data["memberProfiles"] as? Map<*, *>)
            ?.entries
            ?.associate { entry ->
                entry.key.toString() to (entry.value as? Map<*, *>)
                    ?.entries
                    ?.associate { it.key.toString() to it.value }
                    .orEmpty()
            }
            .orEmpty()

        return memberUids.map { uid ->
            val profile = profiles[uid].orEmpty()
            val role = roles[uid]
                ?.let { runCatching { ShareRole.valueOf(it.uppercase()) }.getOrNull() }
                ?: if (uid == ownerUid) ShareRole.OWNER else ShareRole.VIEWER
            Member(
                uid = uid,
                email = profile["email"] as? String
                    ?: if (uid == currentUid) currentEmail() else null,
                displayName = if (uid == currentUid) {
                    "Вы"
                } else {
                    profile["displayName"] as? String
                },
                role = role,
                isCurrentUser = uid == currentUid,
            )
        }.sortedWith(
            compareBy(
                { it.role != ShareRole.OWNER },
                { it.displayName ?: it.email ?: it.uid },
            ),
        )
    }

    private fun collection(entityType: ShareEntityType): String = when (entityType) {
        ShareEntityType.LIST -> "lists"
        ShareEntityType.BASE -> "baseBaskets"
        ShareEntityType.PLAN -> "plans"
        ShareEntityType.RECIPE -> "recipes"
    }

    private fun missingEntityMessage(entityType: ShareEntityType): String = when (entityType) {
        ShareEntityType.LIST -> "Сначала создайте список"
        ShareEntityType.BASE -> "Сначала откройте «Базу»"
        ShareEntityType.PLAN -> "Сначала откройте «План»"
        ShareEntityType.RECIPE -> "Сначала откройте рецепт"
    }

    private fun currentUid(): String? = runCatching {
        FirebaseAuth.getInstance().currentUser?.uid
    }.getOrNull()

    private fun currentEmail(): String? = runCatching {
        FirebaseAuth.getInstance().currentUser?.email?.lowercase()
    }.getOrNull()

    private fun displayName(): String = runCatching {
        FirebaseAuth.getInstance().currentUser?.displayName?.takeIf { it.isNotBlank() }
    }.getOrNull() ?: "Участник"

    private companion object {
        const val INVITES = "invites"
        const val INVITE_TTL_MS = 14L * 24 * 60 * 60 * 1000
    }
}
