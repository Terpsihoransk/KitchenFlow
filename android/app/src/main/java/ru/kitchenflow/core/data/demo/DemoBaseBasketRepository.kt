package ru.kitchenflow.core.data.demo

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ru.kitchenflow.core.data.BaseBasketRepository
import ru.kitchenflow.core.domain.BaseItem

@Singleton
class DemoBaseBasketRepository @Inject constructor() : BaseBasketRepository {
    private val state = MutableStateFlow(
        DemoBaseBasket.items.sortedWith(compareBy({ it.category.order }, { it.name })),
    )

    override val items: Flow<List<BaseItem>> = state.asStateFlow()

    override suspend fun toggle(id: String) {
        state.update { items ->
            items.map {
                if (it.id == id) it.copy(includeByDefault = !it.includeByDefault) else it
            }
        }
    }

    override suspend fun save(item: BaseItem) {
        state.update { items ->
            items.filterNot { it.id == item.id }
                .plus(item)
                .sortedWith(compareBy({ it.category.order }, { it.name }))
        }
    }

    override suspend fun delete(id: String) {
        state.update { items -> items.filterNot { it.id == id } }
    }
}
