package ru.kitchenflow.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kitchenflow.core.data.demo.DemoRecipes

class ShoppingListMergerTest {
    private val pasta = DemoRecipes.all.first { it.id == "demo-pasta" }

    @Test
    fun `merging a range with a plain quantity sums both bounds`() {
        val existing = ShoppingItem(
            id = "cheese",
            name = "Сыр",
            qty = 2.0,
            qtyMax = 3.0,
            unit = Unit.GRAM,
            sources = emptyList(),
        )
        val recipe = pasta.copy(
            ingredients = listOf(
                Ingredient(
                    id = "cheese-5",
                    name = "Сыр",
                    qty = 5.0,
                    unit = Unit.GRAM,
                ),
            ),
        )

        val result = ShoppingListMerger.addRecipe(listOf(existing), recipe, recipe.servings)
        val cheese = result.items.first { it.id == "cheese" }

        assertEquals(7.0, cheese.qty ?: 0.0, 0.001)
        assertEquals(8.0, cheese.qtyMax ?: 0.0, 0.001)
    }

    @Test
    fun `adding a recipe merges matching rows and keeps their checkpoint`() {
        val existing = ShoppingItem(
            id = "spaghetti",
            name = "Спагетти",
            qty = 100.0,
            unit = Unit.GRAM,
            checked = true,
            checkedBy = "Вы",
            sources = emptyList(),
        )

        val result = ShoppingListMerger.addRecipe(listOf(existing), pasta, pasta.servings)
        val merged = result.items.first { it.id == "spaghetti" }

        assertEquals(300.0, merged.qty ?: 0.0, 0.001)
        assertTrue(merged.checked)
        assertEquals("Вы", merged.checkedBy)
        assertTrue(merged.sources.any { it.type == SourceType.RECIPE && it.id == pasta.id })
        assertTrue(result.addedCount > 0)
    }

    @Test
    fun `adding the same recipe twice does not duplicate the source`() {
        val once = ShoppingListMerger.addRecipe(emptyList(), pasta, pasta.servings)
        val twice = ShoppingListMerger.addRecipe(once.items, pasta, pasta.servings)

        val spaghetti = twice.items.first { it.normalizedName == "спагетти" }
        assertEquals(1, spaghetti.sources.count { it.id == pasta.id })
    }

    @Test
    fun `grams in the list merge with kilograms from the recipe`() {
        val existing = ShoppingItem(
            id = "flour",
            name = "Мука",
            qty = 500.0,
            unit = Unit.GRAM,
            sources = emptyList(),
        )
        val recipe = pasta.copy(
            ingredients = listOf(
                Ingredient(
                    id = "flour-1",
                    name = "Мука",
                    qty = 1.0,
                    unit = Unit.KILOGRAM,
                ),
            ),
        )

        val result = ShoppingListMerger.addRecipe(listOf(existing), recipe, recipe.servings)
        val flour = result.items.first { it.id == "flour" }

        assertEquals(1500.0, flour.qty ?: 0.0, 0.001)
        assertEquals(Unit.GRAM, flour.unit)
        assertEquals(0, result.addedCount)
    }

    @Test
    fun `servings scale ingredient quantities`() {
        val result = ShoppingListMerger.addRecipe(emptyList(), pasta, pasta.servings * 2)
        val spaghetti = result.items.first { it.normalizedName == "спагетти" }

        assertEquals(400.0, spaghetti.qty ?: 0.0, 0.001)
    }
}
