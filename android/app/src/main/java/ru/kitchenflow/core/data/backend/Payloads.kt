package ru.kitchenflow.core.data.backend

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import ru.kitchenflow.core.data.local.mapJson
import ru.kitchenflow.core.data.local.toPayloadJsonObject
import ru.kitchenflow.core.data.local.toSourceJson
import ru.kitchenflow.core.data.local.toJsonObject
import ru.kitchenflow.core.domain.BaseItem
import ru.kitchenflow.core.domain.Ingredient
import ru.kitchenflow.core.domain.PlanEntry
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.ShoppingItem
import ru.kitchenflow.core.domain.ShoppingList
import ru.kitchenflow.core.domain.apiShareRole
import ru.kitchenflow.core.domain.SourceType

fun JsonObject.toJsonString(): String = mapJson.encodeToString(JsonObject.serializer(), this)

fun String.nullableJson(): JsonElement = if (this.isBlank()) JsonNull else kotlinx.serialization.json.JsonPrimitive(this)

fun recipePutBody(recipe: Recipe): JsonObject = buildJsonObject {
    put("title", recipe.title)
    put("dish_group", recipe.dishGroup.name)
    if (recipe.cookMinutes != null) put("cook_minutes", recipe.cookMinutes) else put("cook_minutes", JsonNull)
    if (recipe.prepMinutes != null) put("prep_minutes", recipe.prepMinutes) else put("prep_minutes", JsonNull)
    put("servings", recipe.servings)
    put("tags", buildJsonArray { recipe.tags.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
    put("description", recipe.description)
    put("payload", recipe.toPayloadJsonObject())
}

fun recipePatchBody(before: Recipe, after: Recipe): JsonObject? = buildJsonObject {
    if (before.title != after.title) put("title", after.title)
    if (before.dishGroup != after.dishGroup) put("dish_group", after.dishGroup.name)
    if (before.cookMinutes != after.cookMinutes) {
        if (after.cookMinutes == null) put("cook_minutes", JsonNull) else put("cook_minutes", after.cookMinutes)
    }
    if (before.prepMinutes != after.prepMinutes) {
        if (after.prepMinutes == null) put("prep_minutes", JsonNull) else put("prep_minutes", after.prepMinutes)
    }
    if (before.servings != after.servings) put("servings", after.servings)
    if (before.tags != after.tags) {
        put("tags", buildJsonArray { after.tags.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
    }
    if (before.description != after.description) put("description", after.description)
    if (before.toPayloadJsonObject() != after.toPayloadJsonObject()) {
        put("payload", after.toPayloadJsonObject())
    }
}.takeIf { it.isNotEmpty() }

fun listPutBody(list: ShoppingList, status: String = "ACTIVE", planId: String? = null): JsonObject =
    buildJsonObject {
        put("title", list.title)
        put("period_start", list.periodStart)
        put("period_end", list.periodEnd)
        put("status", status)
        if (planId.isNullOrBlank()) put("plan_id", JsonNull) else put("plan_id", planId)
    }

fun listItemPutBody(item: ShoppingItem): JsonObject = buildJsonObject {
    put("name", item.name)
    put("normalized_name", item.normalizedName)
    if (item.qty == null) put("qty", JsonNull) else put("qty", item.qty)
    if (item.qtyMax == null) put("qty_max", JsonNull) else put("qty_max", item.qtyMax)
    put("unit", item.unit.name)
    put("checked", item.checked)
    if (item.checkedBy.isNullOrBlank()) put("checked_by", JsonNull) else put("checked_by", item.checkedBy)
    put("checked_at", JsonNull)
    put("note", item.note.orEmpty())
    put("category", item.category.name)
    put(
        "sources",
        buildJsonArray { item.sources.forEach { add(it.toSourceJson().toJsonObject()) } },
    )
    put("removed_by_user", item.removedByUser)
    put("sort_order", 0)
}

fun basePutBody(title: String): JsonObject = buildJsonObject { put("title", title) }

fun baseItemPutBody(item: BaseItem): JsonObject = buildJsonObject {
    put("name", item.name)
    put("normalized_name", item.normalizedName)
    if (item.qty == null) put("qty", JsonNull) else put("qty", item.qty)
    if (item.qtyMax == null) put("qty_max", JsonNull) else put("qty_max", item.qtyMax)
    put("unit", item.unit.name)
    put("category", item.category.name)
    put("include_by_default", item.includeByDefault)
    put("frequency", "WEEKLY")
    put("note", item.note.orEmpty())
    put("sort_order", 0)
}

fun baseItemPatchBody(before: BaseItem, after: BaseItem): JsonObject? = buildJsonObject {
    if (before.name != after.name) {
        put("name", after.name)
        put("normalized_name", after.normalizedName)
    }
    if (before.qty != after.qty) {
        if (after.qty == null) put("qty", JsonNull) else put("qty", after.qty)
    }
    if (before.qtyMax != after.qtyMax) {
        if (after.qtyMax == null) put("qty_max", JsonNull) else put("qty_max", after.qtyMax)
    }
    if (before.unit != after.unit) put("unit", after.unit.name)
    if (before.category != after.category) put("category", after.category.name)
    if (before.includeByDefault != after.includeByDefault) {
        put("include_by_default", after.includeByDefault)
    }
    if (before.note != after.note) put("note", after.note.orEmpty())
}.takeIf { it.isNotEmpty() }

fun planPutBody(title: String, startDate: String, endDate: String): JsonObject = buildJsonObject {
    put("title", title)
    put("start_date", startDate)
    put("end_date", endDate)
}

fun planEntryPutBody(entry: PlanEntry): JsonObject = buildJsonObject {
    put("date", entry.date)
    put("slot", entry.slot.name)
    if (entry.recipeId.isBlank()) put("recipe_id", JsonNull) else put("recipe_id", entry.recipeId)
    put("recipe_title", entry.recipeTitle)
    put("dish_group", entry.dishGroup.name)
    put("servings", entry.servings)
    if (entry.minutes == null) put("minutes", JsonNull) else put("minutes", entry.minutes)
    put("ingredient_count", entry.ingredientCount)
}

fun listItemPatchCheckedBody(checked: Boolean, checkedBy: String?): JsonObject = buildJsonObject {
    put("checked", checked)
    if (checkedBy.isNullOrBlank()) put("checked_by", JsonNull) else put("checked_by", checkedBy)
}
