package ru.kitchenflow.core.data

import kotlinx.coroutines.flow.Flow
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.ShoppingList
import ru.kitchenflow.core.domain.ShoppingListPreview
import ru.kitchenflow.core.domain.ShoppingListSummary
import ru.kitchenflow.core.domain.Unit

interface ShoppingListRepository {
    val list: Flow<ShoppingList?>

    /** Все списки пользователя, включая личный и общие семейные. */
    fun observeLists(): Flow<List<ShoppingListSummary>>

    suspend fun toggle(itemId: String): Result<kotlin.Unit>
    suspend fun addItem(
        name: String,
        qty: Double?,
        unit: Unit,
        category: Category,
        listId: String? = null,
    ): Result<kotlin.Unit>
    suspend fun updateItem(id: String, name: String, qty: Double?, unit: Unit): Result<kotlin.Unit>
    suspend fun deleteItem(itemId: String): Result<kotlin.Unit>
    suspend fun addRecipe(recipe: Recipe, servings: Int): Result<Int>
    suspend fun applyPreview(preview: ShoppingListPreview): Result<kotlin.Unit>
    suspend fun refresh(): Result<kotlin.Unit>

    /** Создаёт новый личный список и делает его активным. */
    suspend fun createList(title: String): Result<kotlin.Unit>

    /** Удаляет список целиком вместе с продуктами. Доступно владельцу. */
    suspend fun deleteList(listId: String): Result<kotlin.Unit>

    /** Запоминает выбранный список и переподписывает слушатели на него. */
    suspend fun activateList(listId: String): Result<kotlin.Unit>
}
