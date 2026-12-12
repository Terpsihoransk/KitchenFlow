package ru.kitchenflow.feature.list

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
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.kitchenflow.core.data.ShoppingListRepository
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.ShoppingList
import ru.kitchenflow.core.domain.ShoppingListSummary
import ru.kitchenflow.core.domain.Unit

enum class ListFilter(val label: String) {
    ALL("Все"),
    REMAINING("Осталось"),
    BOUGHT("Куплено"),
}

data class ListUiState(
    val list: ShoppingList? = null,
    val lists: List<ShoppingListSummary> = emptyList(),
    val filter: ListFilter = ListFilter.ALL,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
) {
    val activeListId: String? get() = list?.id
    val activeList: ShoppingListSummary? get() = lists.firstOrNull { it.id == list?.id }
}

@HiltViewModel
class ListViewModel @Inject constructor(
    private val repository: ShoppingListRepository,
) : ViewModel() {

    private val filter = MutableStateFlow(ListFilter.ALL)
    val selectedFilter: StateFlow<ListFilter> = filter.asStateFlow()

    private val refreshing = MutableStateFlow(false)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val lists: StateFlow<List<ShoppingListSummary>> = repository.observeLists()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val uiState: StateFlow<ListUiState> = combine(
        repository.list,
        lists,
        filter,
        refreshing,
    ) { list, summaries, activeFilter, isRefreshing ->
        ListUiState(
            list = list,
            lists = summaries,
            filter = activeFilter,
            loading = list == null,
            refreshing = isRefreshing,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ListUiState(),
    )

    fun setFilter(value: ListFilter) {
        filter.value = value
    }

    fun selectList(listId: String) {
        if (uiState.value.activeListId == listId) return
        viewModelScope.launch {
            repository.activateList(listId)
                .onFailure { _events.emit("Не удалось открыть список") }
        }
    }

    fun createList(title: String) {
        viewModelScope.launch {
            repository.createList(title)
                .onSuccess { _events.emit("Список создан") }
                .onFailure { _events.emit(it.message ?: "Не удалось создать список") }
        }
    }

    fun deleteList(listId: String) {
        viewModelScope.launch {
            repository.deleteList(listId)
                .onSuccess { _events.emit("Список удалён") }
                .onFailure { _events.emit(it.message ?: "Не удалось удалить список") }
        }
    }

    fun refresh() {
        if (refreshing.value) return
        viewModelScope.launch {
            refreshing.value = true
            repository.refresh()
                .onFailure { _events.emit("Не удалось синхронизировать список") }
            refreshing.value = false
        }
    }

    fun toggle(itemId: String) {
        viewModelScope.launch {
            repository.toggle(itemId).onFailure { _events.emit("Не удалось обновить продукт") }
        }
    }

    fun delete(itemId: String) {
        viewModelScope.launch {
            repository.deleteItem(itemId).onFailure { _events.emit("Не удалось удалить продукт") }
        }
    }

    fun update(id: String, name: String, qty: Double?, unit: Unit) {
        viewModelScope.launch {
            repository.updateItem(id, name, qty, unit)
                .onFailure { error ->
                    _events.emit(error.message ?: "Не удалось сохранить продукт")
                }
        }
    }

    fun add(
        name: String,
        qty: Double?,
        unit: Unit,
        listId: String? = null,
        category: Category = Category.OTHER,
    ) {
        viewModelScope.launch {
            repository.addItem(name, qty, unit, category, listId)
                .onFailure { _events.emit("Не удалось добавить продукт") }
        }
    }
}
