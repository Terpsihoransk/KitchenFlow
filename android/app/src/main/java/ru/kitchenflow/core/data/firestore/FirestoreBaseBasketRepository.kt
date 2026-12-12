package ru.kitchenflow.core.data.firestore

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import ru.kitchenflow.core.data.BaseBasketRepository
import ru.kitchenflow.core.domain.BaseItem

@Singleton
class FirestoreBaseBasketRepository @Inject constructor(
    @ApplicationContext context: Context,
) : BaseBasketRepository {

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

    override val items: Flow<List<BaseItem>> = flow {
        val db = firestore
        val uid = currentUid()
        if (db == null || uid == null) {
            emit(emptyList())
            return@flow
        }
        emitAll(observeItems(db, resolveBasketId(db, uid)))
    }

    override suspend fun toggle(id: String): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        return runCatching {
            val basketId = resolveBasketId(db, uid)
            val ref = itemRef(db, basketId, id)
            db.runTransaction { transaction ->
                val snapshot = transaction.get(ref)
                if (!snapshot.exists()) return@runTransaction
                val included = snapshot.getBoolean("includeByDefault") ?: true
                transaction.update(
                    ref,
                    mapOf(
                        "includeByDefault" to !included,
                        "updatedAt" to Timestamp.now(),
                    ),
                )
            }.await()
            Unit
        }
    }

    override suspend fun save(item: BaseItem): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        return runCatching {
            val basketId = resolveBasketId(db, uid)
            itemRef(db, basketId, item.id)
                .set(item.toDto().toMap())
                .await()
            Unit
        }
    }

    override suspend fun delete(id: String): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        return runCatching {
            val basketId = resolveBasketId(db, uid)
            itemRef(db, basketId, id)
                .update(
                    mapOf(
                        "deleted" to true,
                        "updatedAt" to Timestamp.now(),
                    ),
                )
                .await()
            Unit
        }
    }

    private fun observeItems(db: FirebaseFirestore, basketId: String): Flow<List<BaseItem>> =
        callbackFlow {
            val registration: ListenerRegistration = db.collection(BASKETS)
                .document(basketId)
                .collection(ITEMS)
                .whereEqualTo("deleted", false)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(error)
                        return@addSnapshotListener
                    }
                    val items = snapshot?.documents
                        ?.map { BaseItemDto.fromSnapshot(it).toDomain() }
                        ?.sortedWith(compareBy({ it.category.order }, { it.name }))
                        .orEmpty()
                    trySend(items)
                }
            awaitClose { registration.remove() }
        }

    private suspend fun resolveBasketId(db: FirebaseFirestore, uid: String): String {
        val existing = db.collection(BASKETS)
            .whereArrayContains("memberUids", uid)
            .whereEqualTo("deleted", false)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(1)
            .get()
            .await()
        existing.documents.firstOrNull()?.id?.let { return it }

        val basketId = "$BASKET_PREFIX$uid"
        val ref = db.collection(BASKETS).document(basketId)
        val now = Timestamp.now()
        ref.set(
            mapOf(
                "ownerUid" to uid,
                "memberUids" to listOf(uid),
                "roles" to mapOf(uid to "owner"),
                "title" to "Базовая корзина",
                "createdAt" to now,
                "updatedAt" to now,
                "deleted" to false,
            ),
        ).await()
        return basketId
    }

    private fun itemRef(db: FirebaseFirestore, basketId: String, itemId: String) = db
        .collection(BASKETS)
        .document(basketId)
        .collection(ITEMS)
        .document(itemId)

    private fun currentUid(): String? = runCatching {
        FirebaseAuth.getInstance().currentUser?.uid
    }.getOrNull()

    private companion object {
        const val BASKETS = "baseBaskets"
        const val ITEMS = "items"
        const val BASKET_PREFIX = "base_"
    }
}
