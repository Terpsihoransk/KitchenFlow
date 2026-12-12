package ru.kitchenflow.core.data.firestore

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import ru.kitchenflow.core.data.MembershipSignal
import ru.kitchenflow.core.data.PlanRepository
import ru.kitchenflow.core.domain.MealSlot
import ru.kitchenflow.core.domain.Plan
import ru.kitchenflow.core.domain.PlanEntry
import ru.kitchenflow.core.domain.Recipe

@Singleton
class FirestorePlanRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val membershipSignal: MembershipSignal,
) : PlanRepository {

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
    override val plan: Flow<Plan?> = membershipSignal.changed.flatMapLatest {
        flow {
            val db = firestore
            val uid = currentUid()
            if (db == null || uid == null) {
                emit(null)
                return@flow
            }
            emitAll(observePlan(db, resolvePlanId(db, uid)))
        }
    }

    override suspend fun addRecipe(
        date: String,
        slot: MealSlot,
        recipe: Recipe,
        servings: Int,
    ): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        return runCatching {
            val planRef = planRef(db, resolvePlanId(db, uid))
            val entriesRef = planRef.collection(ENTRIES)
            val existing = entriesRef.whereEqualTo("date", date)
                .get()
                .await()
                .documents
                .firstOrNull { it.getString("slot") == slot.name }
            val now = Timestamp.now()
            val batch = db.batch()

            if (existing != null) {
                batch.update(
                    existing.reference,
                    mapOf(
                        "recipeId" to recipe.id,
                        "recipeTitle" to recipe.title,
                        "dishGroup" to recipe.dishGroup.name,
                        "servings" to servings,
                        "minutes" to recipe.totalMinutes,
                        "ingredientCount" to recipe.ingredients.size,
                        "updatedAt" to now,
                    ),
                )
            } else {
                val entry = PlanEntryDto(
                    id = UUID.randomUUID().toString(),
                    date = date,
                    slot = slot.name,
                    recipeId = recipe.id,
                    recipeTitle = recipe.title,
                    dishGroup = recipe.dishGroup.name,
                    servings = servings,
                    minutes = recipe.totalMinutes,
                    ingredientCount = recipe.ingredients.size,
                    createdAt = now,
                    updatedAt = now,
                )
                batch.set(entriesRef.document(entry.id), entry.toMap())
            }

            batch.update(planRef, mapOf("updatedAt" to now))
            batch.commit().await()
            Unit
        }
    }

    override suspend fun removeEntry(entryId: String): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        return runCatching {
            val planRef = planRef(db, resolvePlanId(db, uid))
            val batch = db.batch()
            batch.delete(planRef.collection(ENTRIES).document(entryId))
            batch.update(planRef, mapOf("updatedAt" to Timestamp.now()))
            batch.commit().await()
            Unit
        }
    }

    override suspend fun updateServings(entryId: String, servings: Int): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        return runCatching {
            val planRef = planRef(db, resolvePlanId(db, uid))
            val now = Timestamp.now()
            val batch = db.batch()
            batch.update(
                planRef.collection(ENTRIES).document(entryId),
                mapOf(
                    "servings" to servings,
                    "updatedAt" to now,
                ),
            )
            batch.update(planRef, mapOf("updatedAt" to now))
            batch.commit().await()
            Unit
        }
    }

    private fun observePlan(db: FirebaseFirestore, planId: String): Flow<Plan?> = combine(
        observePlanDocument(db, planId),
        observeEntries(db, planId),
    ) { document, entries ->
        document?.toDomain(entries)
    }

    private fun observePlanDocument(
        db: FirebaseFirestore,
        planId: String,
    ): Flow<PlanDocumentDto?> = callbackFlow {
        val registration: ListenerRegistration = db.collection(PLANS)
            .document(planId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val document = snapshot
                    ?.takeIf { it.exists() }
                    ?.let { PlanDocumentDto.fromSnapshot(it) }
                trySend(document)
            }
        awaitClose { registration.remove() }
    }

    private fun observeEntries(
        db: FirebaseFirestore,
        planId: String,
    ): Flow<List<PlanEntry>> = callbackFlow {
        val registration: ListenerRegistration = db.collection(PLANS)
            .document(planId)
            .collection(ENTRIES)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val entries = snapshot?.documents
                    ?.map { PlanEntryDto.fromSnapshot(it) }
                    ?.toSortedDomain()
                    .orEmpty()
                trySend(entries)
            }
        awaitClose { registration.remove() }
    }

    private suspend fun resolvePlanId(db: FirebaseFirestore, uid: String): String {
        val existing = db.collection(PLANS)
            .whereArrayContains("memberUids", uid)
            .whereEqualTo("deleted", false)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(1)
            .get()
            .await()
        existing.documents.firstOrNull()?.id?.let { return it }

        val planId = "$PLAN_PREFIX$uid"
        val start = LocalDate.now().with(DayOfWeek.MONDAY)
        val end = start.plusDays(6)
        val now = Timestamp.now()
        db.collection(PLANS).document(planId)
            .set(
                PlanDocumentDto(
                    id = planId,
                    ownerUid = uid,
                    memberUids = listOf(uid),
                    roles = mapOf(uid to "owner"),
                    title = "Неделя",
                    startDate = start.toString(),
                    endDate = end.toString(),
                    createdAt = now,
                    updatedAt = now,
                    deleted = false,
                ).toMap(),
            )
            .await()
        return planId
    }

    private fun planRef(db: FirebaseFirestore, planId: String) =
        db.collection(PLANS).document(planId)

    private fun currentUid(): String? = runCatching {
        FirebaseAuth.getInstance().currentUser?.uid
    }.getOrNull()

    private companion object {
        const val PLANS = "plans"
        const val ENTRIES = "entries"
        const val PLAN_PREFIX = "plan_"
    }
}
