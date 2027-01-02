package ru.kitchenflow.feature.recipes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.kitchenflow.core.data.PlanRepository
import ru.kitchenflow.core.data.RecipeRepository
import ru.kitchenflow.core.data.ShoppingListRepository
import ru.kitchenflow.core.data.sync.SyncManager
import ru.kitchenflow.core.domain.MealSlot
import ru.kitchenflow.core.domain.Plan
import ru.kitchenflow.core.domain.QuantityFormatter
import ru.kitchenflow.core.domain.Recipe

data class RecipeDetailUiState(
    val recipe: Recipe? = null,
    val loading: Boolean = true,
    val error: String? = null,
)

@HiltViewModel
class RecipeDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: RecipeRepository,
    private val shoppingListRepository: ShoppingListRepository,
    private val planRepository: PlanRepository,
    private val syncManager: SyncManager,
) : ViewModel() {

    init {
        syncManager.requestSync()
        syncManager.requestFlush()
    }

    private val recipeId: String = checkNotNull(savedStateHandle["recipeId"])

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val plan: StateFlow<Plan?> = planRepository.plan.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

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

    suspend fun loadPhoto(recipeId: String, version: Long): Result<ByteArray?> =
        repository.loadPhoto(recipeId, version)

    fun addToList() {
        val recipe = uiState.value.recipe ?: return
        viewModelScope.launch {
            shoppingListRepository.addRecipe(recipe, recipe.servings).fold(
                onSuccess = { added ->
                    _events.emit(
                        if (added > 0) {
                            "Добавлено ${QuantityFormatter.products(added)} в список"
                        } else {
                            "Список обновлён"
                        },
                    )
                },
                onFailure = { error ->
                    _events.emit(error.message ?: "Не удалось добавить в список")
                },
            )
        }
    }

    fun addToPlan(date: String, slot: MealSlot, servings: Int) {
        val recipe = uiState.value.recipe ?: return
        viewModelScope.launch {
            planRepository.addRecipe(date, slot, recipe, servings).fold(
                onSuccess = { _events.emit("Добавлено в план") },
                onFailure = { error ->
                    _events.emit(error.message ?: "Не удалось добавить в план")
                },
            )
        }
    }
}
