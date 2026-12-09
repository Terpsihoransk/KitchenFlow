package ru.kitchenflow.core.data.demo

import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ru.kitchenflow.core.data.ShoppingListRepository
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.ItemSource
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.ShoppingItem
import ru.kitchenflow.core.domain.ShoppingList
import ru.kitchenflow.core.domain.SourceType
import ru.kitchenflow.core.domain.Unit

@Singleton
class DemoShoppingListRepository @Inject constructor() : ShoppingListRepository {
    private val state = MutableStateFlow<ShoppingList?>(DemoShoppingList.list)

    override val list: Flow<ShoppingList?> = state.asStateFlow()

    override suspend fun toggle(itemId: String) {
        state.update { current ->
            current?.copy(
                items = current.items.map { item ->
                    if (item.id != itemId) {
                        item
                    } else {
                        item.copy(
                            checked = !item.checked,
                            checkedBy = if (!item.checked) "Вы" else null,
                        )
                    }
                },
            )
        }
    }

    override suspend fun addItem(
        name: String,
        qty: Double?,
        unit: Unit,
        category: Category,
    ) {
        val cleaned = name.trim()
        if (cleaned.isBlank()) return
        state.update { current ->
            val base = current ?: emptyShoppingList(current)
            base.copy(
                items = (base.items + ShoppingItem(
                    id = UUID.randomUUID().toString(),
                    name = cleaned,
                    qty = qty,
                    unit = unit,
                    category = category,
                    sources = listOf(ItemSource(SourceType.MANUAL, "manual", "Вручную", 7)),
                )).sortedWith(compareBy({ it.category.order }, { it.name })),
            )
        }
    }

    override suspend fun deleteItem(itemId: String) {
        state.update { current ->
            current?.copy(items = current.items.filterNot { it.id == itemId })
        }
    }

    override suspend fun addRecipe(recipe: Recipe, servings: Int): Int {
        val factor = if (recipe.servings > 0) servings.toDouble() / recipe.servings else 1.0
        val source = ItemSource(
            type = SourceType.RECIPE,
            id = recipe.id,
            title = recipe.title,
            colorIndex = kotlin.math.abs(recipe.id.hashCode()) % 6,
        )
        var added = 0

        state.update { current ->
            val base = current ?: emptyShoppingList()
            val items = base.items.toMutableList()

            recipe.ingredients.forEach { ingredient ->
                val index = items.indexOfFirst {
                    it.normalizedName == ingredient.normalizedName && it.unit == ingredient.unit
                }
                val qty = ingredient.qty?.times(factor)
                if (index >= 0) {
                    val existing = items[index]
                    val mergedSources = if (existing.sources.any {
                            it.type == source.type && it.id == source.id
                        }
                    ) {
                        existing.sources
                    } else {
                        existing.sources + source
                    }
                    items[index] = existing.copy(
                        qty = when {
                            existing.qty != null && qty != null -> existing.qty + qty
                            existing.qty != null -> existing.qty
                            else -> qty
                        },
                        sources = mergedSources,
                    )
                } else {
                    items += ShoppingItem(
                        id = UUID.randomUUID().toString(),
                        name = ingredient.name,
                        qty = qty,
                        unit = ingredient.unit,
                        category = Category.OTHER,
                        sources = listOf(source),
                    )
                    added += 1
                }
            }

            base.copy(items = items.sortedWith(compareBy({ it.category.order }, { it.name })))
        }
        return added
    }

    private fun emptyShoppingList(periodSource: ShoppingList? = null) = ShoppingList(
        id = periodSource?.id ?: "demo-list",
        title = "Покупки",
        periodStart = "2026-12-08",
        periodEnd = "2026-12-14",
        items = emptyList(),
    )
}
