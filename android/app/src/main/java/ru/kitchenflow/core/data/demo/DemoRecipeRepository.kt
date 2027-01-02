package ru.kitchenflow.core.data.demo

import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import ru.kitchenflow.core.data.RecipeRepository
import ru.kitchenflow.core.domain.Recipe

@Singleton
class DemoRecipeRepository @Inject constructor() : RecipeRepository {
    private val state = MutableStateFlow(DemoRecipes.all)
    private val photos = mutableMapOf<String, ByteArray>()

    override val recipes: Flow<List<Recipe>> = state.asStateFlow()

    override fun observeRecipe(id: String): Flow<Recipe?> = state.map { recipes ->
        recipes.firstOrNull { it.id == id }
    }

    override suspend fun saveRecipe(recipe: Recipe): Result<Unit> {
        val stamped = recipe.copy(updatedAt = Instant.now())
        state.value = state.value
            .filterNot { it.id == stamped.id }
            .plus(stamped)
            .sortedByDescending { it.updatedAt }
        return Result.success(Unit)
    }

    override suspend fun deleteRecipe(id: String): Result<Unit> {
        state.value = state.value.filterNot { it.id == id }
        photos.remove(id)
        return Result.success(Unit)
    }

    override suspend fun uploadPhoto(recipeId: String, jpeg: ByteArray): Result<Long> {
        if (jpeg.size > 1_000_000) return Result.failure(IllegalArgumentException("Фото больше 1 МиБ"))
        val recipe = state.value.firstOrNull { it.id == recipeId }
            ?: return Result.failure(IllegalStateException("Рецепт не найден"))
        val version = recipe.photoVersion + 1
        photos[recipeId] = jpeg
        state.value = state.value.map {
            if (it.id == recipeId) it.copy(photoVersion = version) else it
        }
        return Result.success(version)
    }

    override suspend fun deletePhoto(recipeId: String): Result<Unit> {
        photos.remove(recipeId)
        state.value = state.value.map {
            if (it.id == recipeId) it.copy(photoVersion = it.photoVersion + 1) else it
        }
        return Result.success(Unit)
    }

    override suspend fun loadPhoto(recipeId: String, version: Long): Result<ByteArray?> {
        val recipe = state.value.firstOrNull { it.id == recipeId } ?: return Result.success(null)
        if (recipe.photoVersion != version) return Result.success(null)
        return Result.success(photos[recipeId])
    }
}
