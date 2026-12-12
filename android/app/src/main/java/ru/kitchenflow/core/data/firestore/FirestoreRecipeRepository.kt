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
import kotlinx.coroutines.tasks.await
import ru.kitchenflow.core.data.RecipeRepository
import ru.kitchenflow.core.domain.Recipe

@Singleton
class FirestoreRecipeRepository @Inject constructor(
    @ApplicationContext context: Context,
) : RecipeRepository {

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

    override val recipes: Flow<List<Recipe>> = callbackFlow {
        val db = firestore
        val uid = currentUid()
        if (db == null || uid == null) {
            trySend(emptyList())
            awaitClose { }
            return@callbackFlow
        }

        val registration: ListenerRegistration = db.collection("recipes")
            .whereArrayContains("memberUids", uid)
            .whereEqualTo("deleted", false)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents
                    ?.map { RecipeDto.fromSnapshot(it).toDomain() }
                    .orEmpty()
                trySend(items)
            }

        awaitClose { registration.remove() }
    }

    override fun observeRecipe(id: String): Flow<Recipe?> = callbackFlow {
        val db = firestore
        val uid = currentUid()
        if (db == null || uid == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }

        val registration = db.collection("recipes").document(id)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val recipe = snapshot
                    ?.takeIf { it.exists() }
                    ?.let { RecipeDto.fromSnapshot(it).toDomain() }
                trySend(recipe)
            }

        awaitClose { registration.remove() }
    }

    override suspend fun saveRecipe(recipe: Recipe): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        val uid = currentUid() ?: return Result.failure(IllegalStateException("Нет пользователя"))
        val prepared = recipe.copy(
            ownerUid = recipe.ownerUid.ifBlank { uid },
            memberUids = recipe.memberUids.ifEmpty { listOf(uid) },
        )
        return runCatching {
            val ref = db.collection("recipes").document(prepared.id)
            val existing = ref.get().await()
            val dto = prepared.toDto().copy(updatedAt = Timestamp.now())
            val toSave = if (existing.exists()) {
                val ownerUid = existing.getString("ownerUid") ?: dto.ownerUid
                val memberUids = (existing.get("memberUids") as? List<*>)
                    ?.filterIsInstance<String>()
                    ?: dto.memberUids
                val roles = (existing.get("roles") as? Map<*, *>)
                    ?.entries
                    ?.associate { it.key.toString() to it.value.toString() }
                    ?: mapOf(ownerUid to "owner")
                dto.copy(
                    ownerUid = ownerUid,
                    memberUids = memberUids,
                    roles = roles,
                    createdAt = existing.getTimestamp("createdAt") ?: dto.createdAt,
                )
            } else {
                dto.copy(roles = mapOf(dto.ownerUid to "owner"))
            }
            val data = toSave.toMap().toMutableMap()
            // memberProfiles пишут приглашения; полная перезапись документа их не теряет.
            (existing.get("memberProfiles") as? Map<*, *>)?.let { data["memberProfiles"] = it }
            ref.set(data).await()
            Unit
        }
    }

    override suspend fun deleteRecipe(id: String): Result<Unit> {
        val db = firestore ?: return Result.failure(IllegalStateException("Firebase не настроен"))
        return runCatching {
            db.collection("recipes")
                .document(id)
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

    private fun currentUid(): String? = runCatching {
        FirebaseAuth.getInstance().currentUser?.uid
    }.getOrNull()
}
