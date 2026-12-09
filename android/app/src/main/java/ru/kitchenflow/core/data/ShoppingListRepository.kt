package ru.kitchenflow.core.data

import kotlinx.coroutines.flow.Flow
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.ShoppingList
import ru.kitchenflow.core.domain.Unit

interface ShoppingListRepository {
    val list: Flow<ShoppingList?>

    suspend fun toggle(itemId: String)
    suspend fun addItem(name: String, qty: Double?, unit: Unit, category: Category)
    suspend fun deleteItem(itemId: String)
    suspend fun addRecipe(recipe: Recipe, servings: Int): Int
}
