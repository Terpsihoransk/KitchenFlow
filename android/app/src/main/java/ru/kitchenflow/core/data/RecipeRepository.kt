package ru.kitchenflow.core.data

import kotlinx.coroutines.flow.Flow
import ru.kitchenflow.core.domain.Recipe

interface RecipeRepository {
    val recipes: Flow<List<Recipe>>
    fun observeRecipe(id: String): Flow<Recipe?>
    suspend fun saveRecipe(recipe: Recipe): Result<Unit>
    suspend fun deleteRecipe(id: String): Result<Unit>
}
