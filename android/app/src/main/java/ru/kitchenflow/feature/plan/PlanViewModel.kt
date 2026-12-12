package ru.kitchenflow.feature.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.kitchenflow.core.data.BaseBasketRepository
import ru.kitchenflow.core.data.PlanRepository
import ru.kitchenflow.core.data.RecipeRepository
import ru.kitchenflow.core.data.ShoppingListRepository
import ru.kitchenflow.core.domain.BaseItem
import ru.kitchenflow.core.domain.MealSlot
import ru.kitchenflow.core.domain.Plan
import ru.kitchenflow.core.domain.PlanDay
import ru.kitchenflow.core.domain.PlanEntry
import ru.kitchenflow.core.domain.QuantityFormatter
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.ShoppingItem
import ru.kitchenflow.core.domain.ShoppingListAggregator
import ru.kitchenflow.core.domain.ShoppingListPreview

data class PlanUiState(
    val plan: Plan? = null,
    val days: List<PlanDay> = emptyList(),
    val selectedDate: String = "",
    val entries: List<PlanEntry> = emptyList(),
    val recipes: List<Recipe> = emptyList(),
    val loading: Boolean = true,
    val preview: ShoppingListPreview? = null,
    val includeBase: Boolean = true,
    val keepChecked: Boolean = true,
    val previewLoading: Boolean = false,
    val applying: Boolean = false,
)

sealed interface PlanEvent {
    data class Message(val text: String) : PlanEvent
    data object OpenList : PlanEvent
}

@HiltViewModel
class PlanViewModel @Inject constructor(
    private val planRepository: PlanRepository,
    private val recipeRepository: RecipeRepository,
    private val shoppingListRepository: ShoppingListRepository,
    private val baseBasketRepository: BaseBasketRepository,
) : ViewModel() {

    private val selectedDate = MutableStateFlow<String?>(null)
    private val preview = MutableStateFlow<ShoppingListPreview?>(null)
    private val includeBase = MutableStateFlow(true)
    private val keepChecked = MutableStateFlow(true)
    private val previewLoading = MutableStateFlow(false)
    private val applying = MutableStateFlow(false)
    private var previewInput: PreviewInput? = null

    private val _events = MutableSharedFlow<PlanEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<PlanEvent> = _events.asSharedFlow()

    private data class PreviewState(
        val preview: ShoppingListPreview?,
        val includeBase: Boolean,
        val keepChecked: Boolean,
        val loading: Boolean,
        val applying: Boolean,
    )

    private data class PreviewInput(
        val entries: List<PlanEntry>,
        val recipes: Map<String, Recipe>,
        val baseItems: List<BaseItem>,
        val existing: List<ShoppingItem>,
    )

    private val previewState = combine(
        preview,
        includeBase,
        keepChecked,
        previewLoading,
        applying,
    ) { preview, base, checked, loading, isApplying ->
        PreviewState(
            preview = preview,
            includeBase = base,
            keepChecked = checked,
            loading = loading,
            applying = isApplying,
        )
    }

    val uiState: StateFlow<PlanUiState> = combine(
        planRepository.plan,
        selectedDate,
        recipeRepository.recipes,
        previewState,
    ) { plan, requestedDate, recipes, state ->
        val days = plan?.days().orEmpty()
        val activeDate = requestedDate?.takeIf { date -> days.any { it.date == date } }
            ?: days.firstOrNull { it.isToday }?.date
            ?: days.firstOrNull()?.date
            ?: ""
        PlanUiState(
            plan = plan,
            days = days,
            selectedDate = activeDate,
            entries = plan?.entriesFor(activeDate).orEmpty(),
            recipes = recipes.sortedBy { it.title },
            loading = false,
            preview = state.preview,
            includeBase = state.includeBase,
            keepChecked = state.keepChecked,
            previewLoading = state.loading,
            applying = state.applying,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PlanUiState(),
    )

    fun selectDate(date: String) {
        selectedDate.value = date
    }

    fun addRecipe(date: String, slot: MealSlot, recipe: Recipe, servings: Int) {
        viewModelScope.launch {
            planRepository.addRecipe(date, slot, recipe, servings).fold(
                onSuccess = {
                    _events.emit(PlanEvent.Message("Добавлено в ${slot.title.lowercase()}"))
                },
                onFailure = { error ->
                    _events.emit(PlanEvent.Message(error.message ?: "Не удалось добавить в план"))
                },
            )
        }
    }

    fun removeEntry(entryId: String) {
        viewModelScope.launch {
            planRepository.removeEntry(entryId).fold(
                onSuccess = { _events.emit(PlanEvent.Message("Убрано из плана")) },
                onFailure = { error ->
                    _events.emit(PlanEvent.Message(error.message ?: "Не удалось убрать блюдо"))
                },
            )
        }
    }

    fun buildPreview() {
        if (previewLoading.value) return
        viewModelScope.launch {
            previewLoading.value = true
            runCatching {
                val plan = planRepository.plan.first() ?: error("План не загружен")
                val recipes = recipeRepository.recipes.first().associateBy { it.id }
                val baseItems = baseBasketRepository.items.first()
                val existing = shoppingListRepository.list.first()?.items.orEmpty()
                previewInput = PreviewInput(plan.entries, recipes, baseItems, existing)
                computePreview()
            }.onFailure { error ->
                _events.emit(PlanEvent.Message(error.message ?: "Не удалось собрать список"))
            }
            previewLoading.value = false
        }
    }

    fun setIncludeBase(value: Boolean) {
        includeBase.value = value
        computePreview()
    }

    fun setKeepChecked(value: Boolean) {
        keepChecked.value = value
        computePreview()
    }

    fun applyPreview() {
        val current = preview.value ?: return
        if (!current.hasChanges) {
            dismissPreview()
            return
        }
        applying.value = true
        viewModelScope.launch {
            shoppingListRepository.applyPreview(current).fold(
                onSuccess = {
                    preview.value = null
                    previewInput = null
                    _events.emit(
                        PlanEvent.Message(
                            "Список собран: ${QuantityFormatter.products(current.totalCount)}",
                        ),
                    )
                    _events.emit(PlanEvent.OpenList)
                },
                onFailure = { error ->
                    _events.emit(PlanEvent.Message(error.message ?: "Не удалось собрать список"))
                },
            )
            applying.value = false
        }
    }

    fun dismissPreview() {
        preview.value = null
        previewInput = null
    }

    private fun computePreview() {
        val input = previewInput ?: return
        preview.value = ShoppingListAggregator.preview(
            entries = input.entries,
            recipes = input.recipes,
            baseItems = input.baseItems,
            existing = input.existing,
            includeBase = includeBase.value,
            keepChecked = keepChecked.value,
        )
    }
}
