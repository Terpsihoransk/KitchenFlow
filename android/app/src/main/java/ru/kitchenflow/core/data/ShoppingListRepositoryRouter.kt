package ru.kitchenflow.core.data

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import ru.kitchenflow.core.auth.AuthRepository
import ru.kitchenflow.core.data.demo.DemoShoppingListRepository
import ru.kitchenflow.core.data.backend.BackendShoppingListRepository
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.ShoppingList
import ru.kitchenflow.core.domain.ShoppingListPreview
import ru.kitchenflow.core.domain.ShoppingListSummary
import ru.kitchenflow.core.domain.Unit

@Singleton
class ShoppingListRepositoryRouter @Inject constructor(
    private val backend: BackendShoppingListRepository,
    private val demo: DemoShoppingListRepository,
    private val authRepository: AuthRepository,
) : ShoppingListRepository {

    /** uid аккаунта, для которого читаем Firestore; null — демо-режим. */
    private val remoteAccount: Flow<String?> = authRepository.account
        .map { account -> account?.uid?.takeIf { backend.isAvailable } }
        .distinctUntilChanged()

    private val useFirestore: Flow<Boolean> = remoteAccount.map { it != null }

    /**
     * При смене аккаунта или удалении активного списка сначала отдаём `null`:
     * интерфейс показывает загрузку, а не данные предыдущего списка.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    override val list: Flow<ShoppingList?> = remoteAccount
        .flatMapLatest { uid ->
            flow {
                emit(null)
                emitAll(
                    if (uid != null) backend.list.catch { emit(null) } else demo.list,
                )
            }
        }
        .onStart { emit(null) }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeLists(): Flow<List<ShoppingListSummary>> =
        remoteAccount.flatMapLatest { uid ->
            if (uid != null) {
                backend.observeLists().catch { emit(emptyList()) }
            } else {
                demo.observeLists()
            }
        }

    override suspend fun toggle(itemId: String): Result<kotlin.Unit> =
        if (useFirestore.first()) backend.toggle(itemId) else demo.toggle(itemId)

    override suspend fun addItem(
        name: String,
        qty: Double?,
        unit: Unit,
        category: Category,
        listId: String?,
    ): Result<kotlin.Unit> =
        if (useFirestore.first()) {
            backend.addItem(name, qty, unit, category, listId)
        } else {
            demo.addItem(name, qty, unit, category, listId)
        }

    override suspend fun updateItem(
        id: String,
        name: String,
        qty: Double?,
        unit: Unit,
    ): Result<kotlin.Unit> = if (useFirestore.first()) {
        backend.updateItem(id, name, qty, unit)
    } else {
        demo.updateItem(id, name, qty, unit)
    }

    override suspend fun deleteItem(itemId: String): Result<kotlin.Unit> =
        if (useFirestore.first()) backend.deleteItem(itemId) else demo.deleteItem(itemId)

    override suspend fun addRecipe(recipe: Recipe, servings: Int): Result<Int> =
        if (useFirestore.first()) {
            backend.addRecipe(recipe, servings)
        } else {
            demo.addRecipe(recipe, servings)
        }

    override suspend fun applyPreview(preview: ShoppingListPreview): Result<kotlin.Unit> =
        if (useFirestore.first()) {
            backend.applyPreview(preview)
        } else {
            demo.applyPreview(preview)
        }

    override suspend fun refresh(): Result<kotlin.Unit> =
        if (useFirestore.first()) backend.refresh() else demo.refresh()

    override suspend fun createList(title: String): Result<kotlin.Unit> =
        if (useFirestore.first()) backend.createList(title) else demo.createList(title)

    override suspend fun deleteList(listId: String): Result<kotlin.Unit> =
        if (useFirestore.first()) backend.deleteList(listId) else demo.deleteList(listId)

    override suspend fun activateList(listId: String): Result<kotlin.Unit> =
        if (useFirestore.first()) {
            backend.activateList(listId)
        } else {
            demo.activateList(listId)
        }
}
