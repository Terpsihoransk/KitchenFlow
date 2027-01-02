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

    override val awaiting: Flow<Boolean> = MutableStateFlow(false)

    override val canEdit: Flow<Boolean> = MutableStateFlow(true)

    override suspend fun toggle(id: String): Result<Unit> {
        state.update { items ->
            items.map {
                if (it.id == id) it.copy(includeByDefault = !it.includeByDefault) else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun save(item: BaseItem): Result<Unit> {
        state.update { items ->
            items.filterNot { it.id == item.id }
                .plus(item)
                .sortedWith(compareBy({ it.category.order }, { it.name }))
        }
        return Result.success(Unit)
    }

    override suspend fun delete(id: String): Result<Unit> {
        state.update { items -> items.filterNot { it.id == id } }
        return Result.success(Unit)
    }
}
