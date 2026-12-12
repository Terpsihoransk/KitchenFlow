package ru.kitchenflow.core.data.firestore

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import ru.kitchenflow.core.data.ActiveListStore
import ru.kitchenflow.core.data.ListSelection
import ru.kitchenflow.core.data.MembershipSignal
import ru.kitchenflow.core.data.ShoppingListRepository
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.ItemSource
import ru.kitchenflow.core.domain.ProductNameNormalizer
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.ShoppingItem
import ru.kitchenflow.core.domain.ShoppingList
import ru.kitchenflow.core.domain.ShoppingListMerger
import ru.kitchenflow.core.domain.ShoppingListPreview
import ru.kitchenflow.core.domain.ShoppingListSummary
import ru.kitchenflow.core.domain.SourceType
import ru.kitchenflow.core.domain.Unit
import ru.kitchenflow.core.domain.toShoppingItem

@Singleton
class FirestoreShoppingListRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val membershipSignal: MembershipSignal,
    private val activeListStore: ActiveListStore,
) : ShoppingListRepository {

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
    override val list: Flow<ShoppingList?> = membershipSignal.changed.flatMapLatest {
        flow {
            val db = firestore
            val uid = currentUid()
            if (db == null || uid == null) {
                emit(null)
                return@flow
            }
            emitAll(observeList(db, resolveListId(db, uid)))
        }
    }

    override fun observeLists(): Flow<List<ShoppingListSummary>> = callbackFlow {
        val db = firestore
        val uid = currentUid()
        if (db == null || uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }
        val registration: ListenerRegistration = db.collection(LISTS)
            .whereArrayContains(FIELD_MEMBERS, uid)
            .whereEqualTo("deleted", false)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val summaries = snapshot?.documents
                    ?.map { document ->
                        val list = ShoppingListDto.fromSnapshot(document)
                        ShoppingListSummary(
                            id = list.id,
                            title = list.title.ifBlank { DEFAULT_TITLE },
                            isOwner = list.ownerUid == uid,
                            memberCount = list.memberUids.size,
                        )
                    }
                    ?.sortedBy { it.title }
                    .orEmpty()
                trySend(summaries)
            }
        awaitClose { registration.remove() }
    }

    override suspend fun toggle(itemId: String): Result<kotlin.Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        return runCatching {
            val currentListId = resolveListId(db, uid)
            val ref = itemRef(db, currentListId, itemId)
            db.runTransaction { transaction ->
                val snapshot = transaction.get(ref)
                if (!snapshot.exists()) return@runTransaction
                val checked = snapshot.getBoolean("checked") ?: false
                val now = Timestamp.now()
                transaction.update(
                    ref,
                    mapOf(
                        "checked" to !checked,
                        "checkedBy" to if (!checked) displayName() else null,
                        "checkedAt" to if (!checked) now else null,
                        "updatedAt" to now,
                        "updatedBy" to uid,
                    ),
                )
            }.await()
            kotlin.Unit
        }
    }

    override suspend fun addItem(
        name: String,
        qty: Double?,
        unit: Unit,
        category: Category,
        listId: String?,
    ): Result<kotlin.Unit> {
        val cleaned = name.trim()
        if (cleaned.isBlank()) return Result.success(kotlin.Unit)
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        return runCatching {
            val targetListId = if (listId == null) {
                resolveListId(db, uid)
            } else {
                if (!isMember(db, listId, uid)) {
                    throw IllegalStateException("Нет доступа к списку")
                }
                listId
            }
            val item = ShoppingItem(
                id = UUID.randomUUID().toString(),
                name = cleaned,
                qty = qty,
                unit = unit,
                category = category,
                sources = listOf(ItemSource(SourceType.MANUAL, "manual", "Вручную", 7)),
            )
            itemRef(db, targetListId, item.id)
                .set(item.toDto().toMap() + mapOf("updatedBy" to uid))
                .await()
            kotlin.Unit
        }
    }

    override suspend fun updateItem(
        id: String,
        name: String,
        qty: Double?,
        unit: Unit,
    ): Result<kotlin.Unit> {
        val cleaned = name.trim()
        if (cleaned.isBlank()) {
            return Result.failure(IllegalArgumentException("Укажите название"))
        }
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        return runCatching {
            val currentListId = resolveListId(db, uid)
            itemRef(db, currentListId, id)
                .update(
                    mapOf(
                        "name" to cleaned,
                        "normalizedName" to ProductNameNormalizer.normalize(cleaned),
                        "qty" to qty,
                        "qtyMax" to null,
                        "unit" to unit.name,
                        "updatedAt" to Timestamp.now(),
                        "updatedBy" to uid,
                    ),
                )
                .await()
            kotlin.Unit
        }
    }

    override suspend fun deleteItem(itemId: String): Result<kotlin.Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        return runCatching {
            val currentListId = resolveListId(db, uid)
            itemRef(db, currentListId, itemId)
                .update(
                    mapOf(
                        "deleted" to true,
                        "updatedAt" to Timestamp.now(),
                        "updatedBy" to uid,
                    ),
                )
                .await()
            kotlin.Unit
        }
    }

    override suspend fun addRecipe(recipe: Recipe, servings: Int): Result<Int> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        val currentListId = resolveListId(db, uid)
        return runCatching {
            val listRef = db.collection(LISTS).document(currentListId)
            val itemsRef = listRef.collection(ITEMS)
            val snapshot = itemsRef.whereEqualTo("deleted", false).get().await()
            val existingItems = snapshot.documents.map {
                ShoppingItemDto.fromSnapshot(it).toDomain()
            }
            val existingById = snapshot.documents.associateBy { it.id }
            val merged = ShoppingListMerger.addRecipe(existingItems, recipe, servings)
            val now = Timestamp.now()
            val batch = db.batch()

            merged.items.forEach { item ->
                val document = existingById[item.id]
                if (document == null) {
                    batch.set(
                        itemsRef.document(item.id),
                        item.toDto().toMap() + mapOf(
                            "updatedAt" to now,
                            "updatedBy" to uid,
                        ),
                    )
                } else {
                    val before = ShoppingItemDto.fromSnapshot(document).toDomain()
                    if (before != item) {
                        batch.update(
                            document.reference,
                            mapOf(
                                "name" to item.name,
                                "normalizedName" to item.normalizedName,
                                "qty" to item.qty,
                                "qtyMax" to item.qtyMax,
                                "unit" to item.unit.name,
                                "category" to item.category.name,
                                "sources" to item.sources.map { it.toDto().toMap() },
                                "updatedAt" to now,
                                "updatedBy" to uid,
                            ),
                        )
                    }
                }
            }

            batch.update(listRef, mapOf("updatedAt" to now))
            batch.commit().await()
            merged.addedCount
        }
    }

    override suspend fun refresh(): Result<kotlin.Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        return runCatching {
            val currentListId = resolveListId(db, uid)
            val listRef = db.collection(LISTS).document(currentListId)
            listRef.get(Source.SERVER).await()
            listRef.collection(ITEMS).whereEqualTo("deleted", false).get(Source.SERVER).await()
            kotlin.Unit
        }
    }

    override suspend fun createList(title: String): Result<kotlin.Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        return runCatching {
            val id = newListId()
            val start = LocalDate.now().with(DayOfWeek.MONDAY)
            val end = start.plusDays(6)
            val now = Timestamp.now()
            db.collection(LISTS)
                .document(id)
                .set(
                    ShoppingListDto(
                        id = id,
                        ownerUid = uid,
                        memberUids = listOf(uid),
                        roles = mapOf(uid to "owner"),
                        title = title.trim().ifBlank { DEFAULT_TITLE },
                        periodStart = start.toString(),
                        periodEnd = end.toString(),
                        status = "ACTIVE",
                        createdAt = now,
                        updatedAt = now,
                        deleted = false,
                    ).toMap(),
                )
                .await()
            activeListStore.set(uid, id)
            membershipSignal.notifyChanged()
            kotlin.Unit
        }
    }

    override suspend fun deleteList(listId: String): Result<kotlin.Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        return runCatching {
            val snapshot = db.collection(LISTS).document(listId).get().await()
            if (!snapshot.exists()) throw IllegalStateException("Список не найден")
            val list = ShoppingListDto.fromSnapshot(snapshot)
            if (list.ownerUid != uid) {
                throw IllegalStateException("Удалить список может только владелец")
            }

            val itemsRef = db.collection(LISTS).document(listId).collection(ITEMS)
            val documents = itemsRef.get().await().documents
            documents.chunked(BATCH_SIZE).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            db.collection(LISTS).document(listId).delete().await()

            if (activeListStore.get(uid) == listId) {
                activeListStore.set(uid, null)
                membershipSignal.notifyChanged()
            }
            kotlin.Unit
        }
    }

    override suspend fun activateList(listId: String): Result<kotlin.Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        return runCatching {
            if (!isMember(db, listId, uid)) {
                throw IllegalStateException("Нет доступа к списку")
            }
            activeListStore.set(uid, listId)
            membershipSignal.notifyChanged()
            kotlin.Unit
        }
    }

    override suspend fun applyPreview(preview: ShoppingListPreview): Result<kotlin.Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        val currentListId = resolveListId(db, uid)
        return runCatching {
            val listRef = db.collection(LISTS).document(currentListId)
            val itemsRef = listRef.collection(ITEMS)
            val now = Timestamp.now()
            val batch = db.batch()

            preview.toAdd.forEach { item ->
                val shoppingItem = item.toShoppingItem(UUID.randomUUID().toString())
                batch.set(
                    itemsRef.document(shoppingItem.id),
                    shoppingItem.toDto().toMap() + mapOf(
                        "updatedAt" to now,
                        "updatedBy" to uid,
                    ),
                )
            }

            preview.toUpdate.forEach { item ->
                val id = item.existingId ?: return@forEach
                val shoppingItem = item.toShoppingItem(id)
                val updates = mutableMapOf<String, Any?>(
                    "name" to shoppingItem.name,
                    "normalizedName" to shoppingItem.normalizedName,
                    "qty" to shoppingItem.qty,
                    "qtyMax" to shoppingItem.qtyMax,
                    "unit" to shoppingItem.unit.name,
                    "note" to shoppingItem.note,
                    "category" to shoppingItem.category.name,
                    "sources" to shoppingItem.sources.map { it.toDto().toMap() },
                    "updatedAt" to now,
                    "updatedBy" to uid,
                )
                if (!preview.keepChecked) {
                    updates["checked"] = false
                    updates["checkedBy"] = null
                    updates["checkedAt"] = null
                }
                batch.update(itemsRef.document(id), updates)
            }

            preview.toRemove.forEach { item ->
                batch.update(
                    itemsRef.document(item.id),
                    mapOf(
                        "deleted" to true,
                        "removedByUser" to true,
                        "updatedAt" to now,
                        "updatedBy" to uid,
                    ),
                )
            }

            if (preview.hasChanges) {
                batch.update(listRef, mapOf("updatedAt" to now))
                batch.commit().await()
            }
            kotlin.Unit
        }
    }

    private fun observeList(db: FirebaseFirestore, listId: String): Flow<ShoppingList?> = combine(
        observeListDocument(db, listId),
        observeItems(db, listId),
    ) { list, items ->
        list?.toDomain(items)
    }

    private fun observeListDocument(
        db: FirebaseFirestore,
        listId: String,
    ): Flow<ShoppingListDto?> = callbackFlow {
        val registration: ListenerRegistration = db.collection(LISTS)
            .document(listId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot
                    ?.takeIf { it.exists() }
                    ?.let { ShoppingListDto.fromSnapshot(it) }
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    private fun observeItems(
        db: FirebaseFirestore,
        listId: String,
    ): Flow<List<ShoppingItem>> = callbackFlow {
        val registration: ListenerRegistration = db.collection(LISTS)
            .document(listId)
            .collection(ITEMS)
            .whereEqualTo("deleted", false)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents
                    ?.map { ShoppingItemDto.fromSnapshot(it).toDomain() }
                    ?.sortedWith(compareBy({ it.category.order }, { it.name }))
                    .orEmpty()
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    private suspend fun resolveListId(db: FirebaseFirestore, uid: String): String {
        val storedId = activeListStore.get(uid)
        val candidates = if (storedId != null && hasAccess(db, storedId, uid)) {
            listOf(storedId)
        } else {
            findListIds(db, uid)
        }

        val chosenId = ListSelection.choose(storedId, candidates)
        if (chosenId != null) {
            if (chosenId != storedId) activeListStore.set(uid, chosenId)
            return chosenId
        }

        val id = listId(uid)
        val ref = db.collection(LISTS).document(id)
        val start = LocalDate.now().with(DayOfWeek.MONDAY)
        val end = start.plusDays(6)
        val now = Timestamp.now()
        ref.set(
            ShoppingListDto(
                id = id,
                ownerUid = uid,
                memberUids = listOf(uid),
                roles = mapOf(uid to "owner"),
                title = "Покупки",
                periodStart = start.toString(),
                periodEnd = end.toString(),
                status = "ACTIVE",
                createdAt = now,
                updatedAt = now,
                deleted = false,
            ).toMap(),
        ).await()
        activeListStore.set(uid, id)
        return id
    }

    private suspend fun findListIds(db: FirebaseFirestore, uid: String): List<String> =
        db.collection(LISTS)
            .whereArrayContains("memberUids", uid)
            .whereEqualTo("deleted", false)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(1)
            .get()
            .await()
            .documents
            .map { it.id }

    /** Сохранённый id мог устареть: список удалили или доступ отозвали. */
    private suspend fun hasAccess(
        db: FirebaseFirestore,
        listId: String,
        uid: String,
    ): Boolean = try {
        isMember(db, listId, uid)
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        false
    }

    private suspend fun isMember(
        db: FirebaseFirestore,
        listId: String,
        uid: String,
    ): Boolean {
        val snapshot = db.collection(LISTS).document(listId).get().await()
        if (!snapshot.exists()) return false
        val list = ShoppingListDto.fromSnapshot(snapshot)
        return !list.deleted && uid in list.memberUids
    }

    private fun itemRef(db: FirebaseFirestore, listId: String, itemId: String) = db
        .collection(LISTS)
        .document(listId)
        .collection(ITEMS)
        .document(itemId)

    private fun listId(uid: String): String = "$LIST_PREFIX$uid"

    private fun newListId(): String = "$LIST_PREFIX${UUID.randomUUID()}"

    private fun displayName(): String = runCatching {
        FirebaseAuth.getInstance().currentUser?.displayName?.takeIf { it.isNotBlank() }
    }.getOrNull() ?: "Вы"

    private fun currentUid(): String? = runCatching {
        FirebaseAuth.getInstance().currentUser?.uid
    }.getOrNull()

    private companion object {
        const val LISTS = "lists"
        const val ITEMS = "items"
        const val LIST_PREFIX = "list_"
        const val FIELD_MEMBERS = "memberUids"
        const val DEFAULT_TITLE = "Покупки"
        const val BATCH_SIZE = 400
    }
}
