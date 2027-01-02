package ru.kitchenflow.feature.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import ru.kitchenflow.core.data.RecipeRepository
import ru.kitchenflow.core.data.sync.SyncManager
import ru.kitchenflow.core.domain.DishGroup
import ru.kitchenflow.core.domain.Recipe

data class RecipesUiState(
    val recipes: List<Recipe> = emptyList(),
    val total: Int = 0,
    val loading: Boolean = true,
)

@HiltViewModel
class RecipesViewModel @Inject constructor(
    repository: RecipeRepository,
    syncManager: SyncManager,
) : ViewModel() {

    init {
        syncManager.requestSync()
        syncManager.requestFlush()
    }

    private val query = MutableStateFlow("")
    private val dishGroup = MutableStateFlow<DishGroup?>(null)

    val queryText: StateFlow<String> = query.asStateFlow()
    val selectedDishGroup: StateFlow<DishGroup?> = dishGroup.asStateFlow()

    val uiState: StateFlow<RecipesUiState> = combine(
        repository.recipes.catch { emit(emptyList()) },
        query,
        dishGroup,
    ) { recipes, text, group ->
        RecipesUiState(
            recipes = filterRecipes(recipes, text, group),
            total = recipes.size,
            loading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RecipesUiState(),
    )

    fun setQuery(value: String) {
        query.value = value
    }

    fun setDishGroup(value: DishGroup?) {
        dishGroup.value = value
    }
}

internal fun filterRecipes(
    recipes: List<Recipe>,
    query: String,
    dishGroup: DishGroup?,
): List<Recipe> {
    val normalized = query.trim().lowercase()
    return recipes.filter { recipe ->
        recipe.matchesQuery(normalized) && (dishGroup == null || recipe.dishGroup == dishGroup)
    }
}

private fun Recipe.matchesQuery(query: String): Boolean {
    if (query.isBlank()) return true
    return title.lowercase().contains(query) ||
        description.lowercase().contains(query) ||
        tags.any { it.lowercase().contains(query) } ||
        ingredients.any { it.name.lowercase().contains(query) }
}
