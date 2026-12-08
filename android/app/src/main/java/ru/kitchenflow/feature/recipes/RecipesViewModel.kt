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
import ru.kitchenflow.core.domain.Recipe

enum class RecipeFilter(val label: String) {
    ALL("Все"),
    QUICK("Быстро"),
    DINNER("Ужин"),
    BREAKFAST("Завтрак"),
    SHARED("Общие"),
}

data class RecipesUiState(
    val recipes: List<Recipe> = emptyList(),
    val total: Int = 0,
    val loading: Boolean = true,
)

@HiltViewModel
class RecipesViewModel @Inject constructor(
    repository: RecipeRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(RecipeFilter.ALL)

    val queryText: StateFlow<String> = query.asStateFlow()
    val selectedFilter: StateFlow<RecipeFilter> = filter.asStateFlow()

    val uiState: StateFlow<RecipesUiState> = combine(
        repository.recipes.catch { emit(emptyList()) },
        query,
        filter,
    ) { recipes, text, activeFilter ->
        val normalized = text.trim().lowercase()
        val filtered = recipes.filter { recipe ->
            recipe.matches(normalized) && recipe.matches(activeFilter)
        }
        RecipesUiState(
            recipes = filtered,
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

    fun setFilter(value: RecipeFilter) {
        filter.value = value
    }

    private fun Recipe.matches(query: String): Boolean {
        if (query.isBlank()) return true
        return title.lowercase().contains(query) ||
            description.lowercase().contains(query) ||
            tags.any { it.lowercase().contains(query) } ||
            ingredients.any { it.name.lowercase().contains(query) }
    }

    private fun Recipe.matches(filter: RecipeFilter): Boolean = when (filter) {
        RecipeFilter.ALL -> true
        RecipeFilter.QUICK -> totalMinutes?.let { it <= 30 } ?: false
        RecipeFilter.DINNER -> tags.any { it.equals("Ужин", ignoreCase = true) }
        RecipeFilter.BREAKFAST -> tags.any { it.equals("Завтрак", ignoreCase = true) }
        RecipeFilter.SHARED -> isShared
    }
}
