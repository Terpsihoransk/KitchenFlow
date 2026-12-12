package ru.kitchenflow.core.data.firestore

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import ru.kitchenflow.core.domain.DishGroup
import ru.kitchenflow.core.domain.MealSlot
import ru.kitchenflow.core.domain.Plan
import ru.kitchenflow.core.domain.PlanEntry

data class PlanDocumentDto(
    val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val roles: Map<String, String> = emptyMap(),
    val title: String = "Неделя",
    val startDate: String = "",
    val endDate: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    val deleted: Boolean = false,
) {
    fun toDomain(entries: List<PlanEntry>): Plan = Plan(
        id = id,
        title = title,
        startDate = startDate,
        endDate = endDate,
        entries = entries,
    )

    fun toMap(): Map<String, Any?> = mapOf(
        "ownerUid" to ownerUid,
        "memberUids" to memberUids,
        "roles" to roles,
        "title" to title,
        "startDate" to startDate,
        "endDate" to endDate,
        "createdAt" to (createdAt ?: Timestamp.now()),
        "updatedAt" to (updatedAt ?: Timestamp.now()),
        "deleted" to deleted,
    )

    companion object {
        fun fromSnapshot(snapshot: DocumentSnapshot): PlanDocumentDto {
            val data = snapshot.data.orEmpty()
            return PlanDocumentDto(
                id = snapshot.id,
                ownerUid = data["ownerUid"] as? String ?: "",
                memberUids = (data["memberUids"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                roles = (data["roles"] as? Map<*, *>)
                    ?.entries
                    ?.associate { it.key.toString() to it.value.toString() }
                    ?: emptyMap(),
                title = data["title"] as? String ?: "Неделя",
                startDate = data["startDate"] as? String ?: "",
                endDate = data["endDate"] as? String ?: "",
                createdAt = data["createdAt"] as? Timestamp,
                updatedAt = data["updatedAt"] as? Timestamp,
                deleted = data["deleted"] as? Boolean ?: false,
            )
        }
    }
}

data class PlanEntryDto(
    val id: String = "",
    val date: String = "",
    val slot: String = MealSlot.BREAKFAST.name,
    val recipeId: String = "",
    val recipeTitle: String = "",
    val dishGroup: String = DishGroup.OTHER.name,
    val servings: Int = 1,
    val minutes: Int? = null,
    val ingredientCount: Int = 0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toDomain(): PlanEntry = PlanEntry(
        id = id,
        date = date,
        slot = runCatching { MealSlot.valueOf(slot) }.getOrDefault(MealSlot.BREAKFAST),
        recipeId = recipeId,
        recipeTitle = recipeTitle,
        dishGroup = runCatching { DishGroup.valueOf(dishGroup) }.getOrDefault(DishGroup.OTHER),
        servings = servings,
        minutes = minutes,
        ingredientCount = ingredientCount,
    )

    fun toMap(): Map<String, Any?> = mapOf(
        "date" to date,
        "slot" to slot,
        "recipeId" to recipeId,
        "recipeTitle" to recipeTitle,
        "dishGroup" to dishGroup,
        "servings" to servings,
        "minutes" to minutes,
        "ingredientCount" to ingredientCount,
        "createdAt" to (createdAt ?: Timestamp.now()),
        "updatedAt" to (updatedAt ?: Timestamp.now()),
    )

    companion object {
        fun fromSnapshot(snapshot: DocumentSnapshot): PlanEntryDto {
            val data = snapshot.data.orEmpty()
            return PlanEntryDto(
                id = snapshot.id,
                date = data["date"] as? String ?: "",
                slot = data["slot"] as? String ?: MealSlot.BREAKFAST.name,
                recipeId = data["recipeId"] as? String ?: "",
                recipeTitle = data["recipeTitle"] as? String ?: "",
                dishGroup = data["dishGroup"] as? String ?: DishGroup.OTHER.name,
                servings = (data["servings"] as? Number)?.toInt() ?: 1,
                minutes = (data["minutes"] as? Number)?.toInt(),
                ingredientCount = (data["ingredientCount"] as? Number)?.toInt() ?: 0,
                createdAt = data["createdAt"] as? Timestamp,
                updatedAt = data["updatedAt"] as? Timestamp,
            )
        }
    }
}

fun PlanEntry.toDto(): PlanEntryDto = PlanEntryDto(
    id = id,
    date = date,
    slot = slot.name,
    recipeId = recipeId,
    recipeTitle = recipeTitle,
    dishGroup = dishGroup.name,
    servings = servings,
    minutes = minutes,
    ingredientCount = ingredientCount,
)

/** Порядок в плане: по дате, внутри дня — завтрак, обед, ужин. */
fun List<PlanEntryDto>.toSortedDomain(): List<PlanEntry> =
    map { it.toDomain() }.sortedWith(compareBy({ it.date }, { it.slot.order }))
