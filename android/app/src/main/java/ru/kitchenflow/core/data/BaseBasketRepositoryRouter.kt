package ru.kitchenflow.core.data

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import ru.kitchenflow.core.auth.AuthRepository
import ru.kitchenflow.core.data.demo.DemoBaseBasketRepository
import ru.kitchenflow.core.data.backend.BackendBaseBasketRepository
import ru.kitchenflow.core.domain.BaseItem

@Singleton
class BaseBasketRepositoryRouter @Inject constructor(
    private val backend: BackendBaseBasketRepository,
    private val demo: DemoBaseBasketRepository,
    private val authRepository: AuthRepository,
) : BaseBasketRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val useFirestore: Flow<Boolean> = authRepository.account
        .map { it != null && backend.isAvailable }
        .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    override val items: Flow<List<BaseItem>> = useFirestore.flatMapLatest { useRemote ->
        if (useRemote) {
            backend.items.catch { emit(emptyList()) }
        } else {
            demo.items
        }
    }

    override val awaiting: Flow<Boolean> = useFirestore.flatMapLatest { useRemote ->
        if (useRemote) backend.awaiting else demo.awaiting
    }

    override val canEdit: Flow<Boolean> = useFirestore.flatMapLatest { useRemote ->
        if (useRemote) backend.canEdit else demo.canEdit
    }

    override suspend fun toggle(id: String): Result<Unit> =
        if (useFirestore.first()) backend.toggle(id) else demo.toggle(id)

    override suspend fun save(item: BaseItem): Result<Unit> =
        if (useFirestore.first()) backend.save(item) else demo.save(item)

    override suspend fun delete(id: String): Result<Unit> =
        if (useFirestore.first()) backend.delete(id) else demo.delete(id)
}
