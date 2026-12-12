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
            val index = items.indexOfFirst {
                it.normalizedName == ingredient.normalizedName && it.unit == ingredient.unit
            }
            val qty = ingredient.qty?.times(factor)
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
                val currentUpper = current.qtyMax ?: current.qty
                val incomingUpper = ingredient.qtyMax?.times(factor) ?: qty
                val hasRange = current.qtyMax != null || ingredient.qtyMax != null
                items[index] = current.copy(
                    qty = when {
                        current.qty != null && qty != null -> current.qty + qty
                        current.qty != null -> current.qty
                        else -> qty
                    },
                    qtyMax = if (!hasRange) {
                        null
                    } else {
                        (currentUpper ?: 0.0) + (incomingUpper ?: 0.0)
                    },
                    sources = mergedSources,
                )
            } else {
                items += ShoppingItem(
                    id = newItemId(),
                    name = ingredient.name,
                    qty = qty,
                    qtyMax = ingredient.qtyMax?.times(factor),
                    unit = ingredient.unit,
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
