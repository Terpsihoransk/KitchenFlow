package ru.kitchenflow.core.data

import kotlinx.coroutines.flow.Flow
import ru.kitchenflow.core.domain.BaseItem

interface BaseBasketRepository {
    val items: Flow<List<BaseItem>>
    suspend fun toggle(id: String)
    suspend fun save(item: BaseItem)
    suspend fun delete(id: String)
}
