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
import ru.kitchenflow.core.data.demo.DemoPlanRepository
import ru.kitchenflow.core.data.firestore.FirestorePlanRepository
import ru.kitchenflow.core.domain.MealSlot
import ru.kitchenflow.core.domain.Plan
import ru.kitchenflow.core.domain.Recipe

@Singleton
class PlanRepositoryRouter @Inject constructor(
    private val firestore: FirestorePlanRepository,
    private val demo: DemoPlanRepository,
    private val authRepository: AuthRepository,
) : PlanRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val useFirestore: Flow<Boolean> = authRepository.account
        .map { it != null && firestore.isAvailable }
        .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    override val plan: Flow<Plan?> = useFirestore.flatMapLatest { useRemote ->
        if (useRemote) {
            firestore.plan.catch { emit(null) }
        } else {
            demo.plan
        }
    }

    override suspend fun addRecipe(
        date: String,
        slot: MealSlot,
        recipe: Recipe,
        servings: Int,
    ): Result<Unit> =
        if (useFirestore.first()) {
            firestore.addRecipe(date, slot, recipe, servings)
        } else {
            demo.addRecipe(date, slot, recipe, servings)
        }

    override suspend fun removeEntry(entryId: String): Result<Unit> =
        if (useFirestore.first()) firestore.removeEntry(entryId) else demo.removeEntry(entryId)

    override suspend fun updateServings(entryId: String, servings: Int): Result<Unit> =
        if (useFirestore.first()) {
            firestore.updateServings(entryId, servings)
        } else {
            demo.updateServings(entryId, servings)
        }
}
