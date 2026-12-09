package ru.kitchenflow.core.data.demo

import java.time.DayOfWeek
import java.time.LocalDate
import ru.kitchenflow.core.domain.MealSlot
import ru.kitchenflow.core.domain.Plan
import ru.kitchenflow.core.domain.PlanEntry
import ru.kitchenflow.core.domain.Recipe

object DemoPlan {
    val plan: Plan = create()

    fun create(today: LocalDate = LocalDate.now()): Plan {
        val start = today.with(DayOfWeek.MONDAY)
        val end = start.plusDays(6)
        val recipes = DemoRecipes.all.associateBy { it.id }
        val pattern = listOf(
            Triple(0, MealSlot.BREAKFAST, "demo-oatmeal"),
            Triple(0, MealSlot.LUNCH, "demo-borscht"),
            Triple(0, MealSlot.DINNER, "demo-pasta"),
            Triple(1, MealSlot.BREAKFAST, "demo-oatmeal"),
            Triple(1, MealSlot.LUNCH, "demo-salad"),
            Triple(1, MealSlot.DINNER, "demo-borscht"),
            Triple(2, MealSlot.BREAKFAST, "demo-oatmeal"),
            Triple(2, MealSlot.LUNCH, "demo-pasta"),
            Triple(2, MealSlot.DINNER, "demo-salad"),
            Triple(3, MealSlot.BREAKFAST, "demo-oatmeal"),
            Triple(3, MealSlot.LUNCH, "demo-borscht"),
            Triple(3, MealSlot.DINNER, "demo-pasta"),
            Triple(4, MealSlot.BREAKFAST, "demo-oatmeal"),
            Triple(4, MealSlot.LUNCH, "demo-salad"),
            Triple(4, MealSlot.DINNER, "demo-borscht"),
            Triple(5, MealSlot.BREAKFAST, "demo-oatmeal"),
            Triple(5, MealSlot.LUNCH, "demo-pasta"),
            Triple(5, MealSlot.DINNER, "demo-salad"),
            Triple(6, MealSlot.BREAKFAST, "demo-oatmeal"),
            Triple(6, MealSlot.LUNCH, "demo-borscht"),
            Triple(6, MealSlot.DINNER, "demo-pasta"),
        )

        val entries = pattern.mapNotNull { (offset, slot, recipeId) ->
            val recipe = recipes[recipeId] ?: return@mapNotNull null
            val date = start.plusDays(offset.toLong()).toString()
            recipe.toPlanEntry(date, slot)
        }

        return Plan(
            id = "demo-plan",
            title = "Неделя",
            startDate = start.toString(),
            endDate = end.toString(),
            entries = entries,
        )
    }

    fun entry(date: String, slot: MealSlot, recipe: Recipe, servings: Int = recipe.servings) =
        PlanEntry(
            id = "plan-$date-${slot.name.lowercase()}",
            date = date,
            slot = slot,
            recipeId = recipe.id,
            recipeTitle = recipe.title,
            dishGroup = recipe.dishGroup,
            servings = servings,
            minutes = recipe.totalMinutes,
            ingredientCount = recipe.ingredients.size,
        )

    private fun Recipe.toPlanEntry(date: String, slot: MealSlot) = PlanEntry(
        id = "plan-$date-${slot.name.lowercase()}",
        date = date,
        slot = slot,
        recipeId = id,
        recipeTitle = title,
        dishGroup = dishGroup,
        servings = servings,
        minutes = totalMinutes,
        ingredientCount = ingredients.size,
    )
}
