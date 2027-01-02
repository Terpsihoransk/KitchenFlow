package ru.kitchenflow.core.domain

import java.time.Instant

data class Recipe(
    val id: String,
    val ownerUid: String,
    val memberUids: List<String>,
    val title: String,
    val description: String,
    val servings: Int,
    val prepMinutes: Int?,
    val cookMinutes: Int?,
    val dishGroup: DishGroup,
    val ingredients: List<Ingredient>,
    val steps: List<RecipeStep>,
    val notes: List<RecipeNote>,
    val tags: List<String>,
    val photoUrl: String? = null,
    val createdAt: Instant = Instant.EPOCH,
    val updatedAt: Instant = Instant.EPOCH,
    val photoVersion: Long = 0,
    val role: ShareRole = ShareRole.OWNER,
    val migrationAwaiting: Boolean = false,
) {
    val isShared: Boolean get() = memberUids.size > 1
    val totalMinutes: Int? get() = prepMinutes?.let { prep -> cookMinutes?.let { prep + it } ?: prep }
    val canEdit: Boolean get() = role != ShareRole.VIEWER && !migrationAwaiting
}

data class Ingredient(
    val id: String,
    val name: String,
    val normalizedName: String = ProductNameNormalizer.normalize(name),
    val qty: Double?,
    val qtyMax: Double? = null,
    val unit: Unit,
    val note: String? = null,
    val group: String? = null,
    val optional: Boolean = false,
)

data class RecipeStep(
    val id: String,
    val order: Int,
    val text: String,
)

data class RecipeNote(
    val id: String,
    val type: NoteType,
    val title: String,
    val url: String? = null,
    val text: String? = null,
    val order: Int = 0,
)

enum class NoteType { LINK, VIDEO, TEXT }
