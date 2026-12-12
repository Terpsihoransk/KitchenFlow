package ru.kitchenflow.core.domain

import kotlin.math.abs

data class AggregatedItem(
    val name: String,
    val normalizedName: String,
    val qty: Double?,
    val qtyMax: Double?,
    val unit: Unit,
    val category: Category,
    val sources: List<ItemSource>,
    val existingId: String? = null,
    val checked: Boolean = false,
    val checkedBy: String? = null,
    val note: String? = null,
    val changed: Boolean = false,
)

data class ShoppingListPreview(
    val items: List<AggregatedItem>,
    val toAdd: List<AggregatedItem>,
    val toUpdate: List<AggregatedItem>,
    val toRemove: List<ShoppingItem>,
    val recipeCount: Int,
    val baseCount: Int,
    val existingCount: Int,
    val missingRecipeCount: Int = 0,
    val includeBase: Boolean = true,
    val keepChecked: Boolean = true,
) {
    val totalCount: Int get() = items.size
    val addCount: Int get() = toAdd.size
    val updateCount: Int get() = toUpdate.size
    val removeCount: Int get() = toRemove.size
    val hasChanges: Boolean get() = toAdd.isNotEmpty() || toUpdate.isNotEmpty() || toRemove.isNotEmpty()
}

fun AggregatedItem.toShoppingItem(id: String): ShoppingItem = ShoppingItem(
    id = id,
    name = name,
    normalizedName = normalizedName,
    qty = qty,
    qtyMax = qtyMax,
    unit = unit,
    checked = checked,
    checkedBy = checkedBy,
    category = category,
    sources = sources,
    note = note,
)

object ShoppingListAggregator {
    fun preview(
        entries: List<PlanEntry>,
        recipes: Map<String, Recipe>,
        baseItems: List<BaseItem>,
        existing: List<ShoppingItem>,
        includeBase: Boolean = true,
        keepChecked: Boolean = true,
    ): ShoppingListPreview {
        val groups = linkedMapOf<String, Group>()
        var missingRecipes = 0

        entries.groupBy { it.recipeId }.forEach { (recipeId, planEntries) ->
            val recipe = recipes[recipeId]
            if (recipe == null) {
                missingRecipes += planEntries.size
            } else {
                val totalServings = planEntries.sumOf { it.servings }
                val factor = if (recipe.servings > 0) {
                    totalServings.toDouble() / recipe.servings
                } else {
                    1.0
                }
                val source = ItemSource(
                    type = SourceType.RECIPE,
                    id = recipe.id,
                    title = recipe.title,
                    colorIndex = abs(recipe.id.hashCode()) % 6,
                )
                recipe.ingredients.forEach { ingredient ->
                    groups.add(
                        key = key(ingredient.normalizedName, ingredient.unit),
                        name = ingredient.name,
                        normalizedName = ingredient.normalizedName,
                        qty = ingredient.qty?.times(factor),
                        qtyMax = ingredient.qtyMax?.times(factor),
                        unit = ingredient.unit,
                        category = null,
                        source = source,
                    )
                }
            }
        }

        if (includeBase) {
            baseItems.filter { it.includeByDefault }.forEach { item ->
                groups.add(
                    key = key(item.normalizedName, item.unit),
                    name = item.name,
                    normalizedName = item.normalizedName,
                    qty = item.qty,
                    qtyMax = item.qtyMax,
                    unit = item.unit,
                    category = item.category,
                    source = ItemSource(SourceType.BASE, "base", "База", 6),
                )
            }
        }

        existing.filterNot { it.removedByUser }
            .filter { item -> item.sources.any { it.type == SourceType.MANUAL } }
            .forEach { item ->
                val group = groups.getOrPut(key(item.normalizedName, item.unit)) {
                    Group(
                        name = item.name,
                        normalizedName = item.normalizedName,
                        unit = UnitConverter.canonical(item.unit),
                    )
                }
                group.addQty(
                    UnitConverter.toCanonical(item.qty, item.unit),
                    UnitConverter.toCanonical(item.qtyMax, item.unit),
                )
                group.addCategory(item.category)
                item.sources.forEach(group::addSource)
            }

        val removedKeys = existing
            .filter { it.removedByUser }
            .map { key(it.normalizedName, it.unit) }
            .toSet()
        val targetGroups = groups.filterKeys { it !in removedKeys }
        val existingByKey = existing
            .filterNot { it.removedByUser }
            .groupBy { key(it.normalizedName, it.unit) }
        val target = targetGroups.map { (groupKey, group) ->
            val current = existingByKey[groupKey]?.firstOrNull()
            val category = group.category ?: current?.category ?: Category.OTHER
            val checked = keepChecked && (current?.checked ?: false)
            val sources = group.sources.toList()
            val changed = current == null ||
                current.qty != group.qty ||
                current.qtyMax != group.resolvedQtyMax ||
                current.name != group.name ||
                current.category != category ||
                current.checked != checked ||
                current.sources.toSet() != sources.toSet()

            AggregatedItem(
                name = group.name,
                normalizedName = group.normalizedName,
                qty = group.qty,
                qtyMax = group.resolvedQtyMax,
                unit = group.unit,
                category = category,
                sources = sources,
                existingId = current?.id,
                checked = checked,
                checkedBy = if (checked) current.checkedBy else null,
                note = current?.note,
                changed = changed,
            )
        }

        val targetKeys = targetGroups.keys
        val toRemove = existing.filter { item ->
            !item.removedByUser &&
                item.sources.none { it.type == SourceType.MANUAL } &&
                key(item.normalizedName, item.unit) !in targetKeys
        }

        return ShoppingListPreview(
            items = target,
            toAdd = target.filter { it.existingId == null },
            toUpdate = target.filter { it.existingId != null && it.changed },
            toRemove = toRemove,
            recipeCount = entries.map { it.recipeId }.distinct().size,
            baseCount = if (includeBase) baseItems.count { it.includeByDefault } else 0,
            existingCount = existing.size,
            missingRecipeCount = missingRecipes,
            includeBase = includeBase,
            keepChecked = keepChecked,
        )
    }

    private fun key(normalizedName: String, unit: Unit): String =
        "$normalizedName|${UnitConverter.canonical(unit).name}"

    private fun MutableMap<String, Group>.add(
        key: String,
        name: String,
        normalizedName: String,
        qty: Double?,
        qtyMax: Double?,
        unit: Unit,
        category: Category?,
        source: ItemSource,
    ) {
        val group = getOrPut(key) { Group(name, normalizedName, UnitConverter.canonical(unit)) }
        group.addQty(
            UnitConverter.toCanonical(qty, unit),
            UnitConverter.toCanonical(qtyMax, unit),
        )
        group.addCategory(category)
        group.addSource(source)
    }

    private class Group(
        var name: String,
        val normalizedName: String,
        val unit: Unit,
    ) {
        var qty: Double? = null
        var category: Category? = null
        val sources = mutableListOf<ItemSource>()
        private var upperSum: Double? = null
        private var hasRange = false

        val resolvedQtyMax: Double? get() = if (hasRange) upperSum else null

        fun addQty(value: Double?, max: Double?) {
            qty = sum(qty, value)
            upperSum = sum(upperSum, max ?: value)
            if (max != null) hasRange = true
        }

        fun addCategory(value: Category?) {
            if (value != null && (category == null || category == Category.OTHER)) {
                category = value
            }
        }

        fun addSource(value: ItemSource) {
            if (sources.none { it.type == value.type && it.id == value.id }) {
                sources += value
            }
        }

        private fun sum(left: Double?, right: Double?): Double? = when {
            left == null -> right
            right == null -> left
            else -> left + right
        }
    }
}
