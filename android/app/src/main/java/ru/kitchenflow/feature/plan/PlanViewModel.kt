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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.kitchenflow.core.data.PlanRepository
import ru.kitchenflow.core.data.RecipeRepository
import ru.kitchenflow.core.data.ShoppingListRepository
import ru.kitchenflow.core.domain.MealSlot
import ru.kitchenflow.core.domain.Plan
import ru.kitchenflow.core.domain.PlanDay
import ru.kitchenflow.core.domain.PlanEntry
import ru.kitchenflow.core.domain.QuantityFormatter
import ru.kitchenflow.core.domain.Recipe

data class PlanUiState(
    val plan: Plan? = null,
    val days: List<PlanDay> = emptyList(),
    val selectedDate: String = "",
    val entries: List<PlanEntry> = emptyList(),
    val recipes: List<Recipe> = emptyList(),
    val loading: Boolean = true,
    val collecting: Boolean = false,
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
) : ViewModel() {

    private val selectedDate = MutableStateFlow<String?>(null)
    private val collecting = MutableStateFlow(false)

    private val _events = MutableSharedFlow<PlanEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<PlanEvent> = _events.asSharedFlow()

    val uiState: StateFlow<PlanUiState> = combine(
        planRepository.plan,
        selectedDate,
        collecting,
        recipeRepository.recipes,
    ) { plan, requestedDate, isCollecting, recipes ->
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
            collecting = isCollecting,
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

    fun collectList() {
        val snapshot = uiState.value
        val plan = snapshot.plan ?: return
        if (snapshot.collecting || plan.entries.isEmpty()) {
            if (plan.entries.isEmpty()) {
                viewModelScope.launch { _events.emit(PlanEvent.Message("В плане пока нет блюд")) }
            }
            return
        }

        viewModelScope.launch {
            collecting.value = true
            val recipes = snapshot.recipes.associateBy { it.id }
            var added = 0
            var missing = 0
            var failed = 0

            plan.entries.groupBy { it.recipeId }.forEach { (recipeId, entries) ->
                val recipe = recipes[recipeId]
                if (recipe == null) {
                    missing += entries.size
                } else {
                    shoppingListRepository.addRecipe(
                        recipe = recipe,
                        servings = entries.sumOf { it.servings },
                    ).fold(
                        onSuccess = { added += it },
                        onFailure = { failed += 1 },
                    )
                }
            }

            collecting.value = false
            when {
                failed > 0 -> _events.emit(PlanEvent.Message("Не удалось добавить часть продуктов"))
                missing > 0 -> _events.emit(
                    PlanEvent.Message("Часть рецептов не найдена: $missing"),
                )
                added > 0 -> _events.emit(
                    PlanEvent.Message("Добавлено ${QuantityFormatter.products(added)} в список"),
                )
                else -> _events.emit(PlanEvent.Message("Список обновлён"))
            }
            _events.emit(PlanEvent.OpenList)
        }
    }
}
