package ru.kitchenflow.core.data.demo

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kitchenflow.core.domain.MealSlot

class DemoPlanRepositoryTest {
    @Test
    fun `adding a recipe replaces the same slot`() = runBlocking {
        val repository = DemoPlanRepository()
        val before = repository.plan.first()!!
        val date = before.startDate
        val recipe = DemoRecipes.all.first { it.id == "demo-pasta" }

        assertTrue(repository.addRecipe(date, MealSlot.BREAKFAST, recipe, 4).isSuccess)
        val after = repository.plan.first()!!

        assertEquals(before.mealCount, after.mealCount)
        val entry = after.entriesFor(date).first { it.slot == MealSlot.BREAKFAST }
        assertEquals(recipe.id, entry.recipeId)
        assertEquals(4, entry.servings)
    }

    @Test
    fun `removing an entry drops it from the plan`() = runBlocking {
        val repository = DemoPlanRepository()
        val before = repository.plan.first()!!
        val target = before.entries.first()

        assertTrue(repository.removeEntry(target.id).isSuccess)
        val after = repository.plan.first()!!

        assertEquals(before.mealCount - 1, after.mealCount)
        assertTrue(after.entries.none { it.id == target.id })
    }

    @Test
    fun `updating servings keeps the entry`() = runBlocking {
        val repository = DemoPlanRepository()
        val target = repository.plan.first()!!.entries.first()

        assertTrue(repository.updateServings(target.id, 6).isSuccess)
        val after = repository.plan.first()!!

        assertEquals(6, after.entries.first { it.id == target.id }.servings)
    }
}
