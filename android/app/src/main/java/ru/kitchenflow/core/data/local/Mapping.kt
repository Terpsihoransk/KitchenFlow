package ru.kitchenflow.core.data.local

import java.time.Instant
import java.time.OffsetDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import ru.kitchenflow.core.domain.BaseItem
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.DishGroup
import ru.kitchenflow.core.domain.Ingredient
import ru.kitchenflow.core.domain.ItemSource
import ru.kitchenflow.core.domain.MealSlot
import ru.kitchenflow.core.domain.NoteType
import ru.kitchenflow.core.domain.Plan
import ru.kitchenflow.core.domain.PlanEntry
import ru.kitchenflow.core.domain.ProductNameNormalizer
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.RecipeNote
import ru.kitchenflow.core.domain.RecipeStep
import ru.kitchenflow.core.domain.ShareRole
import ru.kitchenflow.core.domain.ShoppingItem
import ru.kitchenflow.core.domain.ShoppingList
import ru.kitchenflow.core.domain.SourceType
import ru.kitchenflow.core.domain.Unit
import ru.kitchenflow.core.domain.apiShareEntityType
import ru.kitchenflow.core.domain.apiShareRole
import ru.kitchenflow.core.domain.toApiValue
import ru.kitchenflow.core.domain.looksLikeEmail
import ru.kitchenflow.core.network.BaseBasketDto
import ru.kitchenflow.core.network.BaseItemDto
import ru.kitchenflow.core.network.InviteDto
import ru.kitchenflow.core.network.ListDto
import ru.kitchenflow.core.network.ListItemDto
import ru.kitchenflow.core.network.MembershipDto
import ru.kitchenflow.core.network.PlanDto
import ru.kitchenflow.core.network.PlanEntryDto
import ru.kitchenflow.core.network.RecipeDto
import ru.kitchenflow.core.network.UserDto

internal val mapJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    coerceInputValues = true
    explicitNulls = true
}

const val MIGRATION_AWAITING = "awaiting"

fun parseInstantMillis(value: String?): Long {
    if (value.isNullOrBlank()) return 0L
    return runCatching { Instant.parse(value) }
        .recoverCatching { OffsetDateTime.parse(value).toInstant() }
        .getOrNull()
        ?.toEpochMilli()
        ?: 0L
}

fun nowMillis(): Long = System.currentTimeMillis()

fun tagsToJson(tags: List<String>): String =
    mapJson.encodeToString(ListSerializer(String.serializer()), tags)

fun tagsFromJson(raw: String): List<String> =
    runCatching { mapJson.decodeFromString(ListSerializer(String.serializer()), raw) }
        .getOrDefault(emptyList())

@Serializable
data class SourceJson(
    val type: String = SourceType.MANUAL.name,
    val id: String = "manual",
    val title: String = "Вручную",
    val colorIndex: Int = 7,
)

fun JsonObject.toSourceJson(): SourceJson = SourceJson(
    type = this["type"]?.let { it as? JsonPrimitive }?.contentOrNull ?: SourceType.MANUAL.name,
    id = this["id"]?.let { it as? JsonPrimitive }?.contentOrNull ?: "",
    title = this["title"]?.let { it as? JsonPrimitive }?.contentOrNull ?: "",
    colorIndex = (this["colorIndex"] as? JsonPrimitive)?.intOrNull ?: 0,
)

fun SourceJson.toItemSource(): ItemSource = ItemSource(
    type = runCatching { SourceType.valueOf(type) }.getOrDefault(SourceType.MANUAL),
    id = id,
    title = title,
    colorIndex = colorIndex,
)

fun SourceJson.toJsonObject(): JsonObject = buildJsonObject {
    put("type", type)
    put("id", id)
    put("title", title)
    put("colorIndex", colorIndex)
}

fun encodeSources(sources: List<SourceJson>): String =
    mapJson.encodeToString(ListSerializer(SourceJson.serializer()), sources)

fun decodeSources(raw: String): List<SourceJson> =
    runCatching { mapJson.decodeFromString(ListSerializer(SourceJson.serializer()), raw) }
        .getOrDefault(emptyList())

fun ItemSource.toSourceJson(): SourceJson = SourceJson(
    type = type.name,
    id = id,
    title = title,
    colorIndex = colorIndex,
)

@Serializable
data class IngredientPayload(
    val id: String = "",
    val name: String = "",
    val normalizedName: String = "",
    val qty: Double? = null,
    val qtyMax: Double? = null,
    val unit: String = Unit.TO_TASTE.name,
    val note: String? = null,
    val group: String? = null,
    val optional: Boolean = false,
)

@Serializable
data class StepPayload(
    val id: String = "",
    val order: Int = 0,
    val text: String = "",
)

@Serializable
data class NotePayload(
    val id: String = "",
    val type: String = NoteType.TEXT.name,
    val title: String = "",
    val url: String? = null,
    val text: String? = null,
    val order: Int = 0,
)

@Serializable
data class RecipePayload(
    val ingredients: List<IngredientPayload> = emptyList(),
    val steps: List<StepPayload> = emptyList(),
    val notes: List<NotePayload> = emptyList(),
)

fun RecipePayload.toDomainIngredients(): List<Ingredient> = ingredients.map { item ->
    Ingredient(
        id = item.id,
        name = item.name,
        normalizedName = item.normalizedName.ifBlank { ProductNameNormalizer.normalize(item.name) },
        qty = item.qty,
        qtyMax = item.qtyMax,
        unit = runCatching { Unit.valueOf(item.unit) }.getOrDefault(Unit.TO_TASTE),
        note = item.note?.takeIf { it.isNotBlank() },
        group = item.group?.takeIf { it.isNotBlank() },
        optional = item.optional,
    )
}

fun RecipePayload.toDomainSteps(): List<RecipeStep> = steps.map { item ->
    RecipeStep(id = item.id, order = item.order, text = item.text)
}

fun RecipePayload.toDomainNotes(): List<RecipeNote> = notes.map { item ->
    RecipeNote(
        id = item.id,
        type = runCatching { NoteType.valueOf(item.type) }.getOrDefault(NoteType.TEXT),
        title = item.title,
        url = item.url?.takeIf { it.isNotBlank() },
        text = item.text?.takeIf { it.isNotBlank() },
        order = item.order,
    )
}

fun Recipe.toPayload(): RecipePayload = RecipePayload(
    ingredients = ingredients.map { ingredient ->
        IngredientPayload(
            id = ingredient.id,
            name = ingredient.name,
            normalizedName = ingredient.normalizedName,
            qty = ingredient.qty,
            qtyMax = ingredient.qtyMax,
            unit = ingredient.unit.name,
            note = ingredient.note,
            group = ingredient.group,
            optional = ingredient.optional,
        )
    },
    steps = steps.map { step ->
        StepPayload(id = step.id, order = step.order, text = step.text)
    },
    notes = notes.map { note ->
        NotePayload(
            id = note.id,
            type = note.type.name,
            title = note.title,
            url = note.url,
            text = note.text,
            order = note.order,
        )
    },
)

fun Recipe.toPayloadJson(): String =
    mapJson.encodeToString(RecipePayload.serializer(), toPayload())

fun Recipe.toPayloadJsonObject(): JsonObject {
    val element = mapJson.encodeToJsonElement(RecipePayload.serializer(), toPayload())
    return element.jsonObject
}

fun parseRecipePayload(raw: String): RecipePayload =
    runCatching { mapJson.decodeFromString(RecipePayload.serializer(), raw) }
        .getOrDefault(RecipePayload())

fun RecipeDto.toEntity(pending: Boolean = false): RecipeEntity = RecipeEntity(
    id = id.lowercase(),
    ownerId = ownerId,
    title = title,
    description = description,
    servings = servings,
    prepMinutes = prepMinutes,
    cookMinutes = cookMinutes,
    dishGroup = dishGroup.ifBlank { DishGroup.OTHER.name },
    tagsJson = tagsToJson(tags),
    payloadJson = mapJson.encodeToString(JsonObject.serializer(), payload),
    photoVersion = photoVersion,
    role = role,
    migrationStatus = migrationStatus,
    deleted = deleted,
    revision = revision,
    createdAt = parseInstantMillis(createdAt),
    updatedAt = parseInstantMillis(updatedAt),
    pending = pending,
)

fun RecipeEntity.toPayload(): RecipePayload = parseRecipePayload(payloadJson)

fun RecipeEntity.toDomain(members: List<MembershipEntity>): Recipe {
    val payload = toPayload()
    val memberIds = members.map { it.userId }.distinct().ifEmpty { listOf(ownerId) }
    return Recipe(
        id = id,
        ownerUid = ownerId,
        memberUids = memberIds,
        title = title,
        description = description,
        servings = servings,
        prepMinutes = prepMinutes,
        cookMinutes = cookMinutes,
        dishGroup = runCatching { DishGroup.valueOf(dishGroup) }.getOrDefault(DishGroup.OTHER),
        ingredients = payload.toDomainIngredients(),
        steps = payload.toDomainSteps(),
        notes = payload.toDomainNotes(),
        tags = tagsFromJson(tagsJson),
        photoUrl = null,
        createdAt = Instant.ofEpochMilli(createdAt),
        updatedAt = Instant.ofEpochMilli(updatedAt),
        photoVersion = photoVersion,
        role = apiShareRole(role),
        migrationAwaiting = migrationStatus == MIGRATION_AWAITING,
    )
}

fun ListDto.toEntity(pending: Boolean = false): ListEntity = ListEntity(
    id = id.lowercase(),
    ownerId = ownerId,
    title = title.ifBlank { "Покупки" },
    periodStart = periodStart,
    periodEnd = periodEnd,
    status = status,
    planId = planId,
    role = role,
    migrationStatus = migrationStatus,
    deleted = deleted,
    revision = revision,
    createdAt = parseInstantMillis(createdAt),
    updatedAt = parseInstantMillis(updatedAt),
    pending = pending,
)

fun ListItemDto.toEntity(pending: Boolean = false): ListItemEntity = ListItemEntity(
    id = id.lowercase(),
    listId = listId.lowercase(),
    name = name,
    normalizedName = normalizedName.ifBlank { ProductNameNormalizer.normalize(name) },
    qty = qty,
    qtyMax = qtyMax,
    unit = unit.ifBlank { Unit.PIECE.name },
    checked = checked,
    checkedBy = checkedBy,
    checkedAt = checkedAt?.let(::parseInstantMillis),
    note = note,
    category = category.ifBlank { Category.OTHER.name },
    sourcesJson = encodeSources(sources.map { it.toSourceJson() }),
    removedByUser = removedByUser,
    sortOrder = sortOrder,
    deleted = deleted,
    revision = revision,
    createdAt = parseInstantMillis(createdAt),
    updatedAt = parseInstantMillis(updatedAt),
    pending = pending,
)

fun ListItemEntity.toDomain(checkedByName: String? = null): ShoppingItem = ShoppingItem(
    id = id,
    name = name,
    normalizedName = normalizedName.ifBlank { ProductNameNormalizer.normalize(name) },
    qty = qty,
    qtyMax = qtyMax,
    unit = runCatching { Unit.valueOf(unit) }.getOrDefault(Unit.PIECE),
    checked = checked,
    checkedBy = checkedByName ?: checkedBy,
    category = runCatching { Category.valueOf(category) }.getOrDefault(Category.OTHER),
    sources = decodeSources(sourcesJson).map { it.toItemSource() },
    note = note.takeIf { it.isNotBlank() },
    removedByUser = removedByUser,
)

fun ListEntity.toDomain(items: List<ShoppingItem>): ShoppingList = ShoppingList(
    id = id,
    title = title.ifBlank { "Покупки" },
    periodStart = periodStart,
    periodEnd = periodEnd,
    items = items,
    role = apiShareRole(role),
    migrationAwaiting = migrationStatus == MIGRATION_AWAITING,
)

fun BaseBasketDto.toEntity(pending: Boolean = false): BaseBasketEntity = BaseBasketEntity(
    id = id.lowercase(),
    ownerId = ownerId,
    title = title.ifBlank { "Базовая корзина" },
    role = role,
    migrationStatus = migrationStatus,
    deleted = deleted,
    revision = revision,
    createdAt = parseInstantMillis(createdAt),
    updatedAt = parseInstantMillis(updatedAt),
    pending = pending,
)

fun BaseItemDto.toEntity(pending: Boolean = false): BaseItemEntity = BaseItemEntity(
    id = id.lowercase(),
    baseId = baseId.lowercase(),
    name = name,
    normalizedName = normalizedName.ifBlank { ProductNameNormalizer.normalize(name) },
    qty = qty,
    qtyMax = qtyMax,
    unit = unit.ifBlank { Unit.PIECE.name },
    category = category.ifBlank { Category.OTHER.name },
    includeByDefault = includeByDefault,
    frequency = frequency.ifBlank { "WEEKLY" },
    note = note,
    sortOrder = sortOrder,
    deleted = deleted,
    revision = revision,
    createdAt = parseInstantMillis(createdAt),
    updatedAt = parseInstantMillis(updatedAt),
    pending = pending,
)

fun BaseItemEntity.toDomain(): BaseItem = BaseItem(
    id = id,
    name = name,
    normalizedName = normalizedName.ifBlank { ProductNameNormalizer.normalize(name) },
    qty = qty,
    qtyMax = qtyMax,
    unit = runCatching { Unit.valueOf(unit) }.getOrDefault(Unit.PIECE),
    category = runCatching { Category.valueOf(category) }.getOrDefault(Category.OTHER),
    includeByDefault = includeByDefault,
    note = note.takeIf { it.isNotBlank() },
)

fun PlanDto.toEntity(pending: Boolean = false): PlanEntity = PlanEntity(
    id = id.lowercase(),
    ownerId = ownerId,
    title = title.ifBlank { "Неделя" },
    startDate = startDate,
    endDate = endDate,
    role = role,
    migrationStatus = migrationStatus,
    deleted = deleted,
    revision = revision,
    createdAt = parseInstantMillis(createdAt),
    updatedAt = parseInstantMillis(updatedAt),
    pending = pending,
)

fun PlanEntryDto.toEntity(pending: Boolean = false): PlanEntryEntity = PlanEntryEntity(
    id = id.lowercase(),
    planId = planId.lowercase(),
    date = date,
    slot = slot.ifBlank { MealSlot.BREAKFAST.name },
    recipeId = recipeId?.lowercase()?.takeIf { it.isNotBlank() },
    recipeTitle = recipeTitle,
    dishGroup = dishGroup.ifBlank { DishGroup.OTHER.name },
    servings = servings,
    minutes = minutes,
    ingredientCount = ingredientCount,
    deleted = deleted,
    revision = revision,
    createdAt = parseInstantMillis(createdAt),
    updatedAt = parseInstantMillis(updatedAt),
    pending = pending,
)

fun PlanEntryEntity.toDomain(): PlanEntry = PlanEntry(
    id = id,
    date = date,
    slot = runCatching { MealSlot.valueOf(slot) }.getOrDefault(MealSlot.BREAKFAST),
    recipeId = recipeId.orEmpty(),
    recipeTitle = recipeTitle,
    dishGroup = runCatching { DishGroup.valueOf(dishGroup) }.getOrDefault(DishGroup.OTHER),
    servings = servings,
    minutes = minutes,
    ingredientCount = ingredientCount,
)

fun PlanEntity.toDomain(entries: List<PlanEntry>): Plan = Plan(
    id = id,
    title = title.ifBlank { "Неделя" },
    startDate = startDate,
    endDate = endDate,
    entries = entries.sortedWith(compareBy({ it.date }, { it.slot.order })),
    role = apiShareRole(role),
    migrationAwaiting = migrationStatus == MIGRATION_AWAITING,
)

fun MembershipDto.toEntity(): MembershipEntity = MembershipEntity(
    entityType = apiShareEntityType(entityType).toApiValue(),
    entityId = entityId.lowercase(),
    userId = userId,
    email = email,
    displayName = displayName,
    role = apiShareRole(role).name.lowercase(),
    createdAt = parseInstantMillis(createdAt),
    updatedAt = parseInstantMillis(updatedAt),
)

fun MembershipEntity.apiRole(): ShareRole = apiShareRole(role)

fun inviteToEntity(bucket: String, dto: InviteDto): InviteEntity = InviteEntity(
    bucket = bucket,
    id = dto.id.lowercase(),
    entityType = apiShareEntityType(dto.entityType).toApiValue(),
    entityId = dto.entityId.lowercase(),
    fromUserId = dto.fromUserId,
    fromEmail = dto.fromEmail,
    fromDisplayName = dto.fromDisplayName,
    toEmail = dto.toEmail,
    role = apiShareRole(dto.role).name.lowercase(),
    status = dto.status,
    expiresAt = parseInstantMillis(dto.expiresAt),
    acceptedBy = dto.acceptedBy,
    createdAt = parseInstantMillis(dto.createdAt),
    updatedAt = parseInstantMillis(dto.updatedAt),
)

fun UserDto.displayLabel(): String =
    displayName.takeIf { it.isNotBlank() }
        ?: email.takeIf { it.isNotBlank() }
        ?: "Участник"

@Suppress("unused")
private fun String.isEmailOrBlank(): Boolean = isBlank() || looksLikeEmail()


fun RecipeEntity.apiRole(): ShareRole = apiShareRole(role)
fun ListEntity.apiRole(): ShareRole = apiShareRole(role)
fun BaseBasketEntity.apiRole(): ShareRole = apiShareRole(role)
fun PlanEntity.apiRole(): ShareRole = apiShareRole(role)
