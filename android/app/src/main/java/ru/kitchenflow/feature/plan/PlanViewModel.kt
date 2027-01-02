package ru.kitchenflow.feature.plan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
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
import ru.kitchenflow.core.data.sync.SyncManager
import ru.kitchenflow.core.domain.BaseItem
import ru.kitchenflow.core.domain.DateRangeFormatter
import ru.kitchenflow.core.domain.MealSlot
import ru.kitchenflow.core.domain.Plan
import ru.kitchenflow.core.domain.PlanDay
import ru.kitchenflow.core.domain.PlanEntry
import ru.kitchenflow.core.domain.PlanWeek
import ru.kitchenflow.core.domain.QuantityFormatter
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.ShoppingItem
import ru.kitchenflow.core.domain.ShoppingListAggregator
import ru.kitchenflow.core.domain.ShoppingListPreview

data class PlanUiState(
    val loading: Boolean = true,
    val plan: Plan? = null,
    val weekStart: String = "",
    val weekPeriod: String = "",
    val isCurrentWeek: Boolean = true,
    val days: List<PlanDay> = emptyList(),
    val selectedDate: String = "",
    val entries: List<PlanEntry> = emptyList(),
    val weekEntries: List<PlanEntry> = emptyList(),
    val recipes: List<Recipe> = emptyList(),
    val preview: ShoppingListPreview? = null,
    val includeBase: Boolean = true,
    val keepChecked: Boolean = true,
    val previewLoading: Boolean = false,
    val applying: Boolean = false,
    val migrationAwaiting: Boolean = false,
    val canEdit: Boolean = true,
) {
    val weekMealCount: Int get() = weekEntries.size
    val weekRecipeCount: Int get() = weekEntries.map { it.recipeId }.distinct().size
}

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
    private val syncManager: SyncManager,
) : ViewModel() {

    init {
        syncManager.requestSync()
        syncManager.requestFlush()
    }

    private val weekStart = MutableStateFlow(PlanWeek.startOf(LocalDate.now()))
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
        weekStart,
        selectedDate,
        recipeRepository.recipes,
        previewState,
    ) { plan, start, requestedDate, recipes, state ->
        val today = LocalDate.now()
        val weekDays = PlanWeek.days(start, today)
        val weekStartDate = weekDays.first().date
        val weekEndDate = PlanWeek.endOf(start).toString()
        val activeDate = requestedDate?.takeIf { date -> weekDays.any { it.date == date } }
            ?: weekDays.firstOrNull { it.isToday }?.date
            ?: weekStartDate
        val entries = plan?.entries.orEmpty()
        PlanUiState(
            plan = plan,
            weekStart = weekStartDate,
            weekPeriod = DateRangeFormatter.period(weekStartDate, weekEndDate),
            isCurrentWeek = start == PlanWeek.startOf(today),
            days = weekDays,
            selectedDate = activeDate,
            entries = PlanWeek.dayEntries(entries, activeDate),
            weekEntries = PlanWeek.entries(entries, start),
            recipes = recipes.sortedBy { it.title },
            loading = false,
            preview = state.preview,
            includeBase = state.includeBase,
            keepChecked = state.keepChecked,
            previewLoading = state.loading,
            applying = state.applying,
            migrationAwaiting = plan?.migrationAwaiting == true,
            canEdit = plan?.canEdit ?: true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PlanUiState(),
    )

    fun selectDate(date: String) {
        selectedDate.value = date
    }

    fun previousWeek() = moveToWeek(PlanWeek.shift(weekStart.value, -1))

    fun nextWeek() = moveToWeek(PlanWeek.shift(weekStart.value, 1))

    fun selectWeek(date: String) {
        val start = PlanWeek.startOf(date) ?: return
        moveToWeek(start)
    }

    fun goToCurrentWeek() = moveToWeek(PlanWeek.startOf(LocalDate.now()))

    private fun checkEditable(): Boolean {
        val state = uiState.value
        if (state.migrationAwaiting) {
            viewModelScope.launch {
                _events.emit(
                    PlanEvent.Message("Ждёт переезда других участников — доступно только для чтения"),
                )
            }
            return false
        }
        if (!state.canEdit) {
            viewModelScope.launch { _events.emit(PlanEvent.Message("Только просмотр — недостаточно прав")) }
            return false
        }
        return true
    }

    private fun moveToWeek(start: LocalDate) {
        weekStart.value = start
        selectedDate.value = null
    }

    fun addRecipe(date: String, slot: MealSlot, recipe: Recipe, servings: Int) {
        if (!checkEditable()) return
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
        if (!checkEditable()) return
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
                previewInput = PreviewInput(
                    entries = PlanWeek.entries(plan.entries, weekStart.value),
                    recipes = recipes,
                    baseItems = baseItems,
                    existing = existing,
                )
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
