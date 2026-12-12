package ru.kitchenflow.core.domain

import java.util.UUID
import kotlin.math.abs

data class RecipeMergeResult(
    val items: List<ShoppingItem>,
    val addedCount: Int,
)

object ShoppingListMerger {
    fun addRecipe(
        existing: List<ShoppingItem>,
        recipe: Recipe,
        servings: Int,
        newItemId: () -> String = { UUID.randomUUID().toString() },
    ): RecipeMergeResult {
        val factor = if (recipe.servings > 0) servings.toDouble() / recipe.servings else 1.0
        val source = ItemSource(
            type = SourceType.RECIPE,
            id = recipe.id,
            title = recipe.title,
            colorIndex = abs(recipe.id.hashCode()) % 6,
        )
        var added = 0
        val items = existing.toMutableList()

        recipe.ingredients.forEach { ingredient ->
            val unit = UnitConverter.canonical(ingredient.unit)
            val qty = UnitConverter.toCanonical(ingredient.qty?.times(factor), ingredient.unit)
            val qtyMax = UnitConverter.toCanonical(ingredient.qtyMax?.times(factor), ingredient.unit)
            val index = items.indexOfFirst {
                it.normalizedName == ingredient.normalizedName &&
                    UnitConverter.canonical(it.unit) == unit
            }
            if (index >= 0) {
                val current = items[index]
                val mergedSources = if (current.sources.any {
                        it.type == source.type && it.id == source.id
                    }
                ) {
                    current.sources
                } else {
                    current.sources + source
                }
                val currentQty = UnitConverter.toCanonical(current.qty, current.unit)
                val currentUpper = UnitConverter.toCanonical(current.qtyMax ?: current.qty, current.unit)
                val incomingUpper = qtyMax ?: qty
                val hasRange = current.qtyMax != null || ingredient.qtyMax != null
                items[index] = current.copy(
                    qty = when {
                        currentQty != null && qty != null -> currentQty + qty
                        currentQty != null -> currentQty
                        else -> qty
                    },
                    qtyMax = if (!hasRange) {
                        null
                    } else {
                        (currentUpper ?: 0.0) + (incomingUpper ?: 0.0)
                    },
                    unit = unit,
                    sources = mergedSources,
                )
            } else {
                items += ShoppingItem(
                    id = newItemId(),
                    name = ingredient.name,
                    qty = qty,
                    qtyMax = qtyMax,
                    unit = unit,
                    category = Category.OTHER,
                    sources = listOf(source),
                )
                added += 1
            }
        }

        return RecipeMergeResult(
            items = items.sortedWith(compareBy({ it.category.order }, { it.name })),
            addedCount = added,
        )
    }
}
