package ru.kitchenflow.core.data

import kotlinx.coroutines.flow.Flow
import ru.kitchenflow.core.domain.BaseItem

interface BaseBasketRepository {
    val items: Flow<List<BaseItem>>

    /** Ждёт переезда других участников из Firebase: запись запрещена. */
    val awaiting: Flow<Boolean>

    /** Текущая роль позволяет менять базу (не читатель). */
    val canEdit: Flow<Boolean>

    suspend fun toggle(id: String): Result<Unit>
    suspend fun save(item: BaseItem): Result<Unit>
    suspend fun delete(id: String): Result<Unit>
}
