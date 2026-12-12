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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.kitchenflow.core.data.BaseBasketRepository
import ru.kitchenflow.core.data.SharingRepository
import ru.kitchenflow.core.domain.BaseItem
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.ProductNameNormalizer
import ru.kitchenflow.core.domain.ShareEntityType
import ru.kitchenflow.core.domain.Unit

data class BaseBasketUiState(
    val items: List<BaseItem> = emptyList(),
    val loading: Boolean = true,
) {
    val includedCount: Int get() = items.count { it.includeByDefault }
}

@HiltViewModel
class BaseBasketViewModel @Inject constructor(
    private val repository: BaseBasketRepository,
    private val sharingRepository: SharingRepository,
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val uiState: StateFlow<BaseBasketUiState> = repository.items
        .map { items -> BaseBasketUiState(items = items, loading = false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = BaseBasketUiState(),
        )

    fun toggle(id: String) {
        viewModelScope.launch {
            repository.toggle(id).onFailure { _events.emit("Не удалось изменить продукт") }
        }
    }

    fun add(name: String, qty: Double?, unit: Unit) {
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
            ).onFailure { _events.emit("Не удалось добавить продукт") }
        }
    }

    fun update(item: BaseItem, name: String, qty: Double?, unit: Unit) {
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
            ).onFailure { _events.emit("Не удалось сохранить продукт") }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            repository.delete(id).onFailure { _events.emit("Не удалось удалить продукт") }
        }
    }

    /** id текущей базы для перехода в «Семью»; null — репозиторий найдёт базу по членству. */
    suspend fun currentEntityId(): String? = runCatching {
        sharingRepository.currentEntityId(ShareEntityType.BASE)
    }.getOrNull()
}
