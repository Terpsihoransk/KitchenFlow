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
import ru.kitchenflow.core.domain.ProductNameNormalizer
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.ShoppingItem
import ru.kitchenflow.core.domain.ShoppingList
import ru.kitchenflow.core.domain.ShoppingListMerger
import ru.kitchenflow.core.domain.ShoppingListPreview
import ru.kitchenflow.core.domain.SourceType
import ru.kitchenflow.core.domain.Unit
import ru.kitchenflow.core.domain.toShoppingItem

@Singleton
class DemoShoppingListRepository @Inject constructor() : ShoppingListRepository {
    private val state = MutableStateFlow<ShoppingList?>(DemoShoppingList.list)

    override val list: Flow<ShoppingList?> = state.asStateFlow()

    override suspend fun toggle(itemId: String): Result<kotlin.Unit> {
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
        return Result.success(kotlin.Unit)
    }

    override suspend fun addItem(
        name: String,
        qty: Double?,
        unit: Unit,
        category: Category,
    ): Result<kotlin.Unit> {
        val cleaned = name.trim()
        if (cleaned.isBlank()) return Result.success(kotlin.Unit)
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
        return Result.success(kotlin.Unit)
    }

    override suspend fun updateItem(
        id: String,
        name: String,
        qty: Double?,
        unit: Unit,
    ): Result<kotlin.Unit> {
        val cleaned = name.trim()
        if (cleaned.isBlank()) {
            return Result.failure(IllegalArgumentException("Укажите название"))
        }
        state.update { current ->
            current?.copy(
                items = current.items.map { item ->
                    if (item.id != id) {
                        item
                    } else {
                        item.copy(
                            name = cleaned,
                            normalizedName = ProductNameNormalizer.normalize(cleaned),
                            qty = qty,
                            qtyMax = null,
                            unit = unit,
                        )
                    }
                },
            )
        }
        return Result.success(kotlin.Unit)
    }

    override suspend fun deleteItem(itemId: String): Result<kotlin.Unit> {
        state.update { current ->
            current?.copy(items = current.items.filterNot { it.id == itemId })
        }
        return Result.success(kotlin.Unit)
    }

    override suspend fun addRecipe(recipe: Recipe, servings: Int): Result<Int> {
        var added = 0
        state.update { current ->
            val base = current ?: emptyShoppingList()
            val merged = ShoppingListMerger.addRecipe(base.items, recipe, servings)
            added = merged.addedCount
            base.copy(items = merged.items)
        }
        return Result.success(added)
    }

    override suspend fun refresh(): Result<kotlin.Unit> = Result.success(kotlin.Unit)

    override suspend fun activateList(listId: String): Result<kotlin.Unit> =
        Result.success(kotlin.Unit)

    override suspend fun applyPreview(preview: ShoppingListPreview): Result<kotlin.Unit> {
        val current = state.value ?: emptyShoppingList()
        val updates = preview.toUpdate
            .mapNotNull { item -> item.existingId?.let { id -> id to item } }
            .toMap()
        val removals = preview.toRemove.map { it.id }.toSet()
        val updated = current.items
            .filterNot { it.id in removals }
            .map { item ->
                val target = updates[item.id] ?: return@map item
                target.toShoppingItem(item.id)
            } + preview.toAdd.map { it.toShoppingItem(UUID.randomUUID().toString()) }

        state.value = current.copy(
            items = updated.sortedWith(compareBy({ it.category.order }, { it.name })),
        )
        return Result.success(kotlin.Unit)
    }

    private fun emptyShoppingList(periodSource: ShoppingList? = null) = ShoppingList(
        id = periodSource?.id ?: "demo-list",
        title = "Покупки",
        periodStart = "2026-12-07",
        periodEnd = "2026-12-13",
        items = emptyList(),
    )
}
