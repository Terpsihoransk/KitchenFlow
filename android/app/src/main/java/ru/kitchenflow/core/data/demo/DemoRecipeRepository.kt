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
        return Result.success(Unit)
    }
}
