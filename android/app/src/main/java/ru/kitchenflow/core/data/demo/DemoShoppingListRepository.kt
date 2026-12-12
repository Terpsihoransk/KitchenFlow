package ru.kitchenflow.core.data.demo

import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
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
import ru.kitchenflow.core.domain.ShoppingListSummary
import ru.kitchenflow.core.domain.SourceType
import ru.kitchenflow.core.domain.Unit
import ru.kitchenflow.core.domain.toShoppingItem

@Singleton
class DemoShoppingListRepository @Inject constructor() : ShoppingListRepository {
    private val lists = MutableStateFlow(
        mapOf(DemoShoppingList.list.id to DemoShoppingList.list),
    )
    private val activeListId = MutableStateFlow(DemoShoppingList.list.id)

    override val list: Flow<ShoppingList?> = combine(
        lists,
        activeListId,
    ) { all, id -> all[id] }

    override fun observeLists(): Flow<List<ShoppingListSummary>> = lists.map { all ->
        all.values
            .map { list ->
                ShoppingListSummary(
                    id = list.id,
                    title = list.title,
                    isOwner = true,
                    memberCount = 1,
                )
            }
            .sortedBy { it.title }
    }

    override suspend fun toggle(itemId: String): Result<kotlin.Unit> {
        mutateActive { current ->
            current.copy(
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
        listId: String?,
    ): Result<kotlin.Unit> {
        val cleaned = name.trim()
        if (cleaned.isBlank()) return Result.success(kotlin.Unit)
        val targetId = listId ?: activeListId.value
        if (lists.value[targetId] == null) {
            return Result.failure(IllegalStateException("Список не найден"))
        }
        mutateList(targetId) { current ->
            current.copy(
                items = (current.items + ShoppingItem(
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
        mutateActive { current ->
            current.copy(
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
        mutateActive { current ->
            current.copy(items = current.items.filterNot { it.id == itemId })
        }
        return Result.success(kotlin.Unit)
    }

    override suspend fun addRecipe(recipe: Recipe, servings: Int): Result<Int> {
        var added = 0
        mutateActive { current ->
            val merged = ShoppingListMerger.addRecipe(current.items, recipe, servings)
            added = merged.addedCount
            current.copy(items = merged.items)
        }
        return Result.success(added)
    }

    override suspend fun refresh(): Result<kotlin.Unit> = Result.success(kotlin.Unit)

    override suspend fun createList(title: String): Result<kotlin.Unit> {
        val created = newList(
            id = "demo-${UUID.randomUUID()}",
            title = title.trim().ifBlank { DEFAULT_TITLE },
        )
        lists.update { it + (created.id to created) }
        activeListId.value = created.id
        return Result.success(kotlin.Unit)
    }

    override suspend fun deleteList(listId: String): Result<kotlin.Unit> {
        if (lists.value[listId] == null) {
            return Result.failure(IllegalStateException("Список не найден"))
        }
        lists.update { it - listId }
        if (activeListId.value == listId) {
            val next = lists.value.keys.firstOrNull()
            if (next != null) {
                activeListId.value = next
            } else {
                val restored = newList(id = "demo-${UUID.randomUUID()}", title = DEFAULT_TITLE)
                lists.update { it + (restored.id to restored) }
                activeListId.value = restored.id
            }
        }
        return Result.success(kotlin.Unit)
    }

    override suspend fun activateList(listId: String): Result<kotlin.Unit> {
        if (lists.value[listId] == null) {
            return Result.failure(IllegalStateException("Список не найден"))
        }
        activeListId.value = listId
        return Result.success(kotlin.Unit)
    }

    override suspend fun applyPreview(preview: ShoppingListPreview): Result<kotlin.Unit> {
        mutateActive { current ->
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

            current.copy(
                items = updated.sortedWith(compareBy({ it.category.order }, { it.name })),
            )
        }
        return Result.success(kotlin.Unit)
    }

    private fun mutateActive(transform: (ShoppingList) -> ShoppingList) {
        mutateList(activeListId.value, transform)
    }

    private fun mutateList(listId: String, transform: (ShoppingList) -> ShoppingList) {
        lists.update { all ->
            val current = all[listId] ?: return@update all
            all + (listId to transform(current))
        }
    }

    private fun newList(id: String, title: String) = ShoppingList(
        id = id,
        title = title,
        periodStart = "2026-12-07",
        periodEnd = "2026-12-13",
        items = emptyList(),
    )

    private companion object {
        const val DEFAULT_TITLE = "Покупки"
    }
}
