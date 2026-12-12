package ru.kitchenflow.core.data.firestore

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import java.time.Instant
import java.util.Date
import ru.kitchenflow.core.domain.DishGroup
import ru.kitchenflow.core.domain.Ingredient
import ru.kitchenflow.core.domain.NoteType
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.RecipeNote
import ru.kitchenflow.core.domain.RecipeStep
import ru.kitchenflow.core.domain.Unit

data class RecipeDto(
    val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val roles: Map<String, String> = emptyMap(),
    val title: String = "",
    val description: String = "",
    val servings: Int = 1,
    val prepMinutes: Int? = null,
    val cookMinutes: Int? = null,
    val dishGroup: String = DishGroup.OTHER.name,
    val ingredients: List<Map<String, Any?>> = emptyList(),
    val steps: List<Map<String, Any?>> = emptyList(),
    val notes: List<Map<String, Any?>> = emptyList(),
    val tags: List<String> = emptyList(),
    val photoUrl: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    val deleted: Boolean = false,
) {
    fun toDomain(): Recipe = Recipe(
        id = id,
        ownerUid = ownerUid,
        memberUids = memberUids,
        title = title,
        description = description,
        servings = servings,
        prepMinutes = prepMinutes,
        cookMinutes = cookMinutes,
        dishGroup = runCatching { DishGroup.valueOf(dishGroup) }.getOrDefault(DishGroup.OTHER),
        ingredients = ingredients.map { it.toIngredient() },
        steps = steps.map { it.toStep() },
        notes = notes.map { it.toNote() },
        tags = tags,
        photoUrl = photoUrl,
        createdAt = createdAt?.toDate()?.toInstant() ?: Instant.EPOCH,
        updatedAt = updatedAt?.toDate()?.toInstant() ?: Instant.EPOCH,
    )

    fun toMap(): Map<String, Any?> = mapOf(
        "ownerUid" to ownerUid,
        "memberUids" to memberUids,
        "roles" to roles,
        "title" to title,
        "description" to description,
        "servings" to servings,
        "prepMinutes" to prepMinutes,
        "cookMinutes" to cookMinutes,
        "dishGroup" to dishGroup,
        "ingredients" to ingredients,
        "steps" to steps,
        "notes" to notes,
        "tags" to tags,
        "photoUrl" to photoUrl,
        "createdAt" to (createdAt ?: Timestamp.now()),
        "updatedAt" to (updatedAt ?: Timestamp.now()),
        "deleted" to deleted,
    )

    private fun Map<String, Any?>.toIngredient() = Ingredient(
        id = string("id"),
        name = string("name"),
        qty = double("qty"),
        qtyMax = double("qtyMax"),
        unit = runCatching { Unit.valueOf(string("unit")) }.getOrDefault(Unit.TO_TASTE),
        note = string("note").takeIf { it.isNotBlank() },
        group = string("group").takeIf { it.isNotBlank() },
        optional = this["optional"] as? Boolean ?: false,
    )

    private fun Map<String, Any?>.toStep() = RecipeStep(
        id = string("id"),
        order = (this["order"] as? Number)?.toInt() ?: 0,
        text = string("text"),
    )

    private fun Map<String, Any?>.toNote() = RecipeNote(
        id = string("id"),
        type = runCatching { NoteType.valueOf(string("type")) }.getOrDefault(NoteType.TEXT),
        title = string("title"),
        url = string("url").takeIf { it.isNotBlank() },
        text = string("text").takeIf { it.isNotBlank() },
        order = (this["order"] as? Number)?.toInt() ?: 0,
    )

    private fun Map<String, Any?>.string(key: String): String = this[key] as? String ?: ""

    private fun Map<String, Any?>.double(key: String): Double? =
        (this[key] as? Number)?.toDouble()

    companion object {
        fun fromSnapshot(snapshot: DocumentSnapshot): RecipeDto {
            val data = snapshot.data.orEmpty()
            return RecipeDto(
                id = snapshot.id,
                ownerUid = data["ownerUid"] as? String ?: "",
                memberUids = (data["memberUids"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                roles = (data["roles"] as? Map<*, *>)
                    ?.entries
                    ?.associate { it.key.toString() to it.value.toString() }
                    ?: emptyMap(),
                title = data["title"] as? String ?: "",
                description = data["description"] as? String ?: "",
                servings = (data["servings"] as? Number)?.toInt() ?: 1,
                prepMinutes = (data["prepMinutes"] as? Number)?.toInt(),
                cookMinutes = (data["cookMinutes"] as? Number)?.toInt(),
                dishGroup = data["dishGroup"] as? String ?: DishGroup.OTHER.name,
                ingredients = data["ingredients"].asMapList(),
                steps = data["steps"].asMapList(),
                notes = data["notes"].asMapList(),
                tags = (data["tags"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                photoUrl = data["photoUrl"] as? String,
                createdAt = data["createdAt"] as? Timestamp,
                updatedAt = data["updatedAt"] as? Timestamp,
                deleted = data["deleted"] as? Boolean ?: false,
            )
        }

        private fun Any?.asMapList(): List<Map<String, Any?>> =
            (this as? List<*>)?.mapNotNull { item ->
                (item as? Map<*, *>)?.entries?.associate { it.key.toString() to it.value }
            } ?: emptyList()
    }
}

fun Recipe.toDto(): RecipeDto = RecipeDto(
    id = id,
    ownerUid = ownerUid,
    memberUids = memberUids,
    title = title,
    description = description,
    servings = servings,
    prepMinutes = prepMinutes,
    cookMinutes = cookMinutes,
    dishGroup = dishGroup.name,
    ingredients = ingredients.map { ingredient ->
        mapOf(
            "id" to ingredient.id,
            "name" to ingredient.name,
            "normalizedName" to ingredient.normalizedName,
            "qty" to ingredient.qty,
            "qtyMax" to ingredient.qtyMax,
            "unit" to ingredient.unit.name,
            "note" to ingredient.note,
            "group" to ingredient.group,
            "optional" to ingredient.optional,
        )
    },
    steps = steps.map { step ->
        mapOf(
            "id" to step.id,
            "order" to step.order,
            "text" to step.text,
        )
    },
    notes = notes.map { note ->
        mapOf(
            "id" to note.id,
            "type" to note.type.name,
            "title" to note.title,
            "url" to note.url,
            "text" to note.text,
            "order" to note.order,
        )
    },
    tags = tags,
    photoUrl = photoUrl,
    createdAt = Timestamp(Date.from(createdAt)),
    updatedAt = Timestamp(Date.from(updatedAt)),
)
