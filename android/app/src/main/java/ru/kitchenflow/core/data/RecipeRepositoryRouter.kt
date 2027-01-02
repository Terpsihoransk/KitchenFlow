package ru.kitchenflow.core.data

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import ru.kitchenflow.core.auth.AuthRepository
import ru.kitchenflow.core.data.demo.DemoRecipeRepository
import ru.kitchenflow.core.data.backend.BackendRecipeRepository
import ru.kitchenflow.core.domain.Recipe

@Singleton
class RecipeRepositoryRouter @Inject constructor(
    private val backend: BackendRecipeRepository,
    private val demo: DemoRecipeRepository,
    private val authRepository: AuthRepository,
) : RecipeRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val useFirestore: Flow<Boolean> = authRepository.account
        .map { it != null && backend.isAvailable }
        .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    override val recipes: Flow<List<Recipe>> = useFirestore.flatMapLatest { useRemote ->
        if (useRemote) backend.recipes else demo.recipes
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeRecipe(id: String): Flow<Recipe?> = useFirestore.flatMapLatest { useRemote ->
        if (useRemote) backend.observeRecipe(id) else demo.observeRecipe(id)
    }

    override suspend fun saveRecipe(recipe: Recipe): Result<Unit> =
        if (useFirestore.first()) backend.saveRecipe(recipe) else demo.saveRecipe(recipe)

    override suspend fun deleteRecipe(id: String): Result<Unit> =
        if (useFirestore.first()) backend.deleteRecipe(id) else demo.deleteRecipe(id)

    override suspend fun uploadPhoto(recipeId: String, jpeg: ByteArray): Result<Long> =
        if (useFirestore.first()) backend.uploadPhoto(recipeId, jpeg) else demo.uploadPhoto(recipeId, jpeg)

    override suspend fun deletePhoto(recipeId: String): Result<Unit> =
        if (useFirestore.first()) backend.deletePhoto(recipeId) else demo.deletePhoto(recipeId)

    override suspend fun loadPhoto(recipeId: String, version: Long): Result<ByteArray?> =
        if (useFirestore.first()) backend.loadPhoto(recipeId, version) else demo.loadPhoto(recipeId, version)
}
