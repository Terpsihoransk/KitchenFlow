package ru.kitchenflow.core.data.local

import ru.kitchenflow.core.domain.BaseItem
import ru.kitchenflow.core.domain.PlanEntry
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.ShareRole
import ru.kitchenflow.core.domain.ShoppingItem
import ru.kitchenflow.core.domain.apiShareRole
import ru.kitchenflow.core.domain.toApiRole

fun Recipe.toEntity(
    pending: Boolean,
    ownerId: String = ownerUid,
    role: ShareRole = this.role,
    revision: Long = 0,
    createdAtMillis: Long = createdAt.toEpochMilli(),
    updatedAtMillis: Long = updatedAt.toEpochMilli(),
): RecipeEntity {
    val status = if (migrationAwaiting) MIGRATION_AWAITING else null
    return RecipeEntity(
        id = id.lowercase(),
        ownerId = ownerId,
        title = title,
        description = description,
        servings = servings,
        prepMinutes = prepMinutes,
        cookMinutes = cookMinutes,
        dishGroup = dishGroup.name,
        tagsJson = tagsToJson(tags),
        payloadJson = toPayloadJson(),
        photoVersion = photoVersion,
        role = role.toApiRole(),
        migrationStatus = status,
        deleted = false,
        revision = revision,
        createdAt = createdAtMillis,
        updatedAt = updatedAtMillis,
        pending = pending,
    )
}

fun ShoppingItem.toEntity(
    listId: String,
    pending: Boolean,
    checkedByUserId: String? = checkedBy,
    revision: Long = 0,
    createdAtMillis: Long = nowMillis(),
    updatedAtMillis: Long = nowMillis(),
    deleted: Boolean = false,
    sortOrder: Int = 0,
): ListItemEntity = ListItemEntity(
    id = id.lowercase(),
    listId = listId.lowercase(),
    name = name,
    normalizedName = normalizedName,
    qty = qty,
    qtyMax = qtyMax,
    unit = unit.name,
    checked = checked,
    checkedBy = checkedByUserId,
    checkedAt = if (checked) updatedAtMillis else null,
    note = note.orEmpty(),
    category = category.name,
    sourcesJson = encodeSources(sources.map { it.toSourceJson() }),
    removedByUser = removedByUser,
    sortOrder = sortOrder,
    deleted = deleted,
    revision = revision,
    createdAt = createdAtMillis,
    updatedAt = updatedAtMillis,
    pending = pending,
)

fun BaseItem.toEntity(
    baseId: String,
    pending: Boolean,
    revision: Long = 0,
    createdAtMillis: Long = nowMillis(),
    updatedAtMillis: Long = nowMillis(),
    deleted: Boolean = false,
    frequency: String = "WEEKLY",
    sortOrder: Int = 0,
): BaseItemEntity = BaseItemEntity(
    id = id.lowercase(),
    baseId = baseId.lowercase(),
    name = name,
    normalizedName = normalizedName,
    qty = qty,
    qtyMax = qtyMax,
    unit = unit.name,
    category = category.name,
    includeByDefault = includeByDefault,
    frequency = frequency,
    note = note.orEmpty(),
    sortOrder = sortOrder,
    deleted = deleted,
    revision = revision,
    createdAt = createdAtMillis,
    updatedAt = updatedAtMillis,
    pending = pending,
)

fun PlanEntry.toEntity(
    planId: String,
    pending: Boolean,
    revision: Long = 0,
    createdAtMillis: Long = nowMillis(),
    updatedAtMillis: Long = nowMillis(),
    deleted: Boolean = false,
): PlanEntryEntity = PlanEntryEntity(
    id = id.lowercase(),
    planId = planId.lowercase(),
    date = date,
    slot = slot.name,
    recipeId = recipeId.takeIf { it.isNotBlank() }?.lowercase(),
    recipeTitle = recipeTitle,
    dishGroup = dishGroup.name,
    servings = servings,
    minutes = minutes,
    ingredientCount = ingredientCount,
    deleted = deleted,
    revision = revision,
    createdAt = createdAtMillis,
    updatedAt = updatedAtMillis,
    pending = pending,
)

fun ListItemEntity.toDomainItem(uid: String?, memberships: List<MembershipEntity>): ShoppingItem {
    val checkedByName = checkedBy?.let { id ->
        if (id == uid) "Вы" else {
            val membership = memberships.firstOrNull { it.userId == id }
            membership?.displayName?.takeIf { it.isNotBlank() }
                ?: membership?.email
                ?: id
        }
    }
    return toDomain(checkedByName)
}

fun MembershipEntity.toMember(uid: String?): ru.kitchenflow.core.domain.Member =
    ru.kitchenflow.core.domain.Member(
        uid = userId,
        email = email,
        displayName = if (userId == uid) "Вы" else displayName?.takeIf { it.isNotBlank() } ?: email?.substringBefore("@"),
        role = apiShareRole(role),
        isCurrentUser = userId == uid,
    )
