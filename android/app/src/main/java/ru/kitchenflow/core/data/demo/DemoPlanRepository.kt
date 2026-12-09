package ru.kitchenflow.core.data.demo

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ru.kitchenflow.core.data.PlanRepository
import ru.kitchenflow.core.domain.MealSlot
import ru.kitchenflow.core.domain.Plan
import ru.kitchenflow.core.domain.Recipe

@Singleton
class DemoPlanRepository @Inject constructor() : PlanRepository {
    private val state = MutableStateFlow<Plan?>(DemoPlan.plan)

    override val plan: Flow<Plan?> = state.asStateFlow()

    override suspend fun addRecipe(
        date: String,
        slot: MealSlot,
        recipe: Recipe,
        servings: Int,
    ): Result<Unit> {
        state.update { current ->
            val base = current ?: DemoPlan.plan
            val entry = DemoPlan.entry(date, slot, recipe, servings)
            base.copy(
                entries = (base.entries.filterNot { it.date == date && it.slot == slot } + entry)
                    .sortedWith(compareBy({ it.date }, { it.slot.order })),
            )
        }
        return Result.success(Unit)
    }

    override suspend fun removeEntry(entryId: String): Result<Unit> {
        state.update { current ->
            current?.copy(entries = current.entries.filterNot { it.id == entryId })
        }
        return Result.success(Unit)
    }

    override suspend fun updateServings(entryId: String, servings: Int): Result<Unit> {
        state.update { current ->
            current?.copy(
                entries = current.entries.map { entry ->
                    if (entry.id == entryId) entry.copy(servings = servings) else entry
                },
            )
        }
        return Result.success(Unit)
    }
}
