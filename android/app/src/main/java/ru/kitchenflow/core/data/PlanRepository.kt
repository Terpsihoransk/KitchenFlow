package ru.kitchenflow.core.data

import kotlinx.coroutines.flow.Flow
import ru.kitchenflow.core.domain.MealSlot
import ru.kitchenflow.core.domain.Plan
import ru.kitchenflow.core.domain.Recipe

interface PlanRepository {
    val plan: Flow<Plan?>

    suspend fun addRecipe(
        date: String,
        slot: MealSlot,
        recipe: Recipe,
        servings: Int,
    ): Result<Unit>

    suspend fun removeEntry(entryId: String): Result<Unit>
    suspend fun updateServings(entryId: String, servings: Int): Result<Unit>
}
