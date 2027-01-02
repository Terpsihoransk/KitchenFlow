package ru.kitchenflow.feature.base

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.kitchenflow.core.data.BaseBasketRepository
import ru.kitchenflow.core.data.sync.SyncManager
import ru.kitchenflow.core.data.sync.SyncStatus
import ru.kitchenflow.core.data.SharingRepository
import ru.kitchenflow.core.domain.BaseItem
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.ProductNameNormalizer
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.core.domain.Unit

data class BaseBasketUiState(
    val items: List<BaseItem> = emptyList(),
    val loading: Boolean = true,
    val migrationAwaiting: Boolean = false,
    val canEdit: Boolean = true,
    val syncStatus: SyncStatus = SyncStatus.SYNCED,
) {
    val includedCount: Int get() = items.count { it.includeByDefault }
}

@HiltViewModel
class BaseBasketViewModel @Inject constructor(
    private val repository: BaseBasketRepository,
    private val sharingRepository: SharingRepository,
    private val syncManager: SyncManager,
) : ViewModel() {

    init {
        syncManager.requestSync()
        syncManager.requestFlush()
    }

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val uiState: StateFlow<BaseBasketUiState> = combine(
        repository.items,
        repository.awaiting,
        repository.canEdit,
        syncManager.status,
    ) { items, awaiting, canEdit, syncStatus ->
        BaseBasketUiState(
            items = items,
            loading = false,
            migrationAwaiting = awaiting,
            canEdit = canEdit,
            syncStatus = syncStatus,
        )
    }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = BaseBasketUiState(),
        )

    fun toggle(id: String) {
        if (!checkEditable()) return
        viewModelScope.launch {
            repository.toggle(id).onFailure {
                _events.emit(it.message ?: "Не удалось изменить продукт")
            }
        }
    }

    private fun checkEditable(): Boolean {
        val state = uiState.value
        if (state.migrationAwaiting) {
            viewModelScope.launch {
                _events.emit("Ждёт переезда других участников — доступно только для чтения")
            }
            return false
        }
        if (!state.canEdit) {
            viewModelScope.launch { _events.emit("Только просмотр — недостаточно прав") }
            return false
        }
        return true
    }

    fun add(name: String, qty: Double?, unit: Unit) {
        if (!checkEditable()) return
        val cleaned = name.trim()
        if (cleaned.isBlank()) return
        viewModelScope.launch {
            repository.save(
                BaseItem(
                    id = UUID.randomUUID().toString(),
                    name = cleaned,
                    qty = qty,
                    unit = unit,
                    category = Category.OTHER,
                ),
            ).onFailure { _events.emit(it.message ?: "Не удалось добавить продукт") }
        }
    }

    fun update(item: BaseItem, name: String, qty: Double?, unit: Unit) {
        if (!checkEditable()) return
        val cleaned = name.trim()
        if (cleaned.isBlank()) return
        viewModelScope.launch {
            repository.save(
                item.copy(
                    name = cleaned,
                    normalizedName = ProductNameNormalizer.normalize(cleaned),
                    qty = qty,
                    unit = unit,
                ),
            ).onFailure { _events.emit(it.message ?: "Не удалось сохранить продукт") }
        }
    }

    fun delete(id: String) {
        if (!checkEditable()) return
        viewModelScope.launch {
            repository.delete(id).onFailure {
                _events.emit(it.message ?: "Не удалось удалить продукт")
            }
        }
    }

    /** id текущей базы для перехода в «Семью»; null — репозиторий найдёт базу по членству. */
    suspend fun currentEntityId(): String? = runCatching {
        sharingRepository.currentEntityId(ShareEntityType.BASE)
    }.getOrNull()
}
