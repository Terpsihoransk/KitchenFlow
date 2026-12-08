package ru.kitchenflow.feature.recipes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import ru.kitchenflow.core.data.RecipeRepository
import ru.kitchenflow.core.domain.Recipe

data class RecipeDetailUiState(
    val recipe: Recipe? = null,
    val loading: Boolean = true,
    val error: String? = null,
)

@HiltViewModel
class RecipeDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: RecipeRepository,
) : ViewModel() {

    private val recipeId: String = checkNotNull(savedStateHandle["recipeId"])

    val uiState: StateFlow<RecipeDetailUiState> = repository.observeRecipe(recipeId)
        .map { recipe -> RecipeDetailUiState(recipe = recipe, loading = false) }
        .catch { error ->
            emit(
                RecipeDetailUiState(
                    loading = false,
                    error = error.message ?: "Не удалось загрузить рецепт",
                ),
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RecipeDetailUiState(),
        )
}
