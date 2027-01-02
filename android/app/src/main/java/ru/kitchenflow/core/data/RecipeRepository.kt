package ru.kitchenflow.core.data

import kotlinx.coroutines.flow.Flow
import ru.kitchenflow.core.domain.Recipe

interface RecipeRepository {
    val recipes: Flow<List<Recipe>>
    fun observeRecipe(id: String): Flow<Recipe?>
    suspend fun saveRecipe(recipe: Recipe): Result<Unit>
    suspend fun deleteRecipe(id: String): Result<Unit>

    suspend fun uploadPhoto(recipeId: String, jpeg: ByteArray): Result<Long>
    suspend fun deletePhoto(recipeId: String): Result<Unit>
    suspend fun loadPhoto(recipeId: String, version: Long): Result<ByteArray?>
}
