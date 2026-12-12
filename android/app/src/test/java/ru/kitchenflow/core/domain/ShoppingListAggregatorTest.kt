package ru.kitchenflow.core.domain

import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kitchenflow.core.data.demo.DemoBaseBasket
import ru.kitchenflow.core.data.demo.DemoRecipes
import ru.kitchenflow.core.data.demo.DemoShoppingList
import ru.kitchenflow.core.data.demo.DemoShoppingListRepository

class ShoppingListAggregatorTest {
    private val pasta = DemoRecipes.all.first { it.id == "demo-pasta" }

    @Test
    fun `range upper bound includes plain quantities`() {
        val range = BaseItem(
            id = "base-cheese-range",
            name = "Сыр",
            qty = 2.0,
            qtyMax = 3.0,
            unit = Unit.GRAM,
            category = Category.DAIRY,
        )
        val plain = BaseItem(
            id = "base-cheese-plain",
            name = "Сыр",
            qty = 5.0,
            unit = Unit.GRAM,
            category = Category.DAIRY,
        )

        val preview = ShoppingListAggregator.preview(
            entries = emptyList(),
            recipes = emptyMap(),
            baseItems = listOf(range, plain),
            existing = emptyList(),
        )

        val cheese = preview.items.first { it.normalizedName == "сыр" }
        assertEquals(7.0, cheese.qty ?: 0.0, 0.001)
        assertEquals(8.0, cheese.qtyMax ?: 0.0, 0.001)
    }

    @Test
    fun `plain quantities do not turn into a range`() {
        val first = BaseItem(
            id = "base-milk-1",
            name = "Молоко",
            qty = 1.0,
            unit = Unit.LITER,
            category = Category.DAIRY,
        )
        val second = BaseItem(
            id = "base-milk-2",
            name = "Молоко",
            qty = 2.0,
            unit = Unit.LITER,
            category = Category.DAIRY,
        )

        val preview = ShoppingListAggregator.preview(
            entries = emptyList(),
            recipes = emptyMap(),
            baseItems = listOf(first, second),
            existing = emptyList(),
        )

        val milk = preview.items.first { it.normalizedName == "молоко" }
        assertEquals(3.0, milk.qty ?: 0.0, 0.001)
        assertEquals(null, milk.qtyMax)
    }

    @Test
    fun `manual items stay and stale recipe items are marked for removal`() {
        val manual = ShoppingItem(
            id = "manual-avocado",
            name = "Авокадо",
            qty = 2.0,
            unit = Unit.PIECE,
            category = Category.PRODUCE,
            sources = listOf(ItemSource(SourceType.MANUAL, "manual", "Вручную", 7)),
        )
        val stale = ShoppingItem(
            id = "stale-spaghetti",
            name = "Спагетти",
            qty = 400.0,
            unit = Unit.GRAM,
            category = Category.PANTRY,
            sources = listOf(ItemSource(SourceType.RECIPE, "old", "Старый рецепт", 1)),
        )

        val preview = ShoppingListAggregator.preview(
            entries = emptyList(),
            recipes = emptyMap(),
            baseItems = emptyList(),
            existing = listOf(manual, stale),
        )

        assertTrue(preview.items.any { it.name == "Авокадо" })
        assertEquals(0, preview.toAdd.size)
        assertEquals(0, preview.toUpdate.size)
        assertTrue(preview.toRemove.any { it.id == "stale-spaghetti" })
    }

    @Test
    fun `recipe and base contributions merge into one item`() {
        val preview = ShoppingListAggregator.preview(
            entries = listOf(entry(pasta)),
            recipes = mapOf(pasta.id to pasta),
            baseItems = DemoBaseBasket.items,
            existing = emptyList(),
        )

        val eggs = preview.items.first { it.normalizedName == "яйца" }

        assertEquals(13.0, eggs.qty ?: 0.0, 0.001)
        assertTrue(eggs.sources.any { it.type == SourceType.RECIPE && it.id == pasta.id })
        assertTrue(eggs.sources.any { it.type == SourceType.BASE })
        assertEquals(1, preview.recipeCount)
        assertEquals(7, preview.baseCount)
    }

    @Test
    fun `existing checkpoint survives quantity update`() {
        val existing = ShoppingItem(
            id = "spaghetti",
            name = "Спагетти",
            qty = 100.0,
            unit = Unit.GRAM,
            checked = true,
            checkedBy = "Вы",
            category = Category.PANTRY,
            sources = listOf(recipeSource()),
        )

        val preview = ShoppingListAggregator.preview(
            entries = listOf(entry(pasta)),
            recipes = mapOf(pasta.id to pasta),
            baseItems = emptyList(),
            existing = listOf(existing),
        )

        val update = preview.toUpdate.first { it.existingId == "spaghetti" }
        assertEquals(200.0, update.qty ?: 0.0, 0.001)
        assertTrue(update.checked)
        assertEquals("Вы", update.checkedBy)
    }

    @Test
    fun `turning checkpoints off clears them`() {
        val existing = ShoppingItem(
            id = "spaghetti",
            name = "Спагетти",
            qty = 100.0,
            unit = Unit.GRAM,
            checked = true,
            checkedBy = "Вы",
            category = Category.PANTRY,
            sources = listOf(recipeSource()),
        )

        val preview = ShoppingListAggregator.preview(
            entries = listOf(entry(pasta)),
            recipes = mapOf(pasta.id to pasta),
            baseItems = emptyList(),
            existing = listOf(existing),
            keepChecked = false,
        )

        val update = preview.toUpdate.first { it.existingId == "spaghetti" }
        assertFalse(update.checked)
        assertEquals(null, update.checkedBy)
    }

    @Test
    fun `base basket can be excluded from the draft`() {
        val milk = ShoppingItem(
            id = "milk",
            name = "Молоко",
            qty = 1.0,
            unit = Unit.LITER,
            category = Category.DAIRY,
            sources = listOf(ItemSource(SourceType.BASE, "base", "База", 6)),
        )

        val withBase = ShoppingListAggregator.preview(
            entries = emptyList(),
            recipes = emptyMap(),
            baseItems = DemoBaseBasket.items,
            existing = listOf(milk),
            includeBase = true,
        )
        val withoutBase = ShoppingListAggregator.preview(
            entries = emptyList(),
            recipes = emptyMap(),
            baseItems = DemoBaseBasket.items,
            existing = listOf(milk),
            includeBase = false,
        )

        assertTrue(withBase.items.any { it.name == "Молоко" })
        assertTrue(withBase.toRemove.isEmpty())
        assertTrue(withoutBase.toRemove.any { it.id == "milk" })
    }

    @Test
    fun `demo repository applies additions and updates`() = runBlocking {
        val repository = DemoShoppingListRepository()
        val current = repository.list.first()!!
        val target = current.items.first()
        val updated = AggregatedItem(
            name = target.name,
            normalizedName = target.normalizedName,
            qty = 5.0,
            qtyMax = null,
            unit = target.unit,
            category = target.category,
            sources = target.sources,
            existingId = target.id,
            checked = target.checked,
            checkedBy = target.checkedBy,
            note = target.note,
            changed = true,
        )
        val added = AggregatedItem(
            name = "Тестовый продукт",
            normalizedName = "тестовый продукт",
            qty = 1.0,
            qtyMax = null,
            unit = Unit.PIECE,
            category = Category.OTHER,
            sources = listOf(ItemSource(SourceType.MANUAL, "manual", "Вручную", 7)),
        )
        val preview = ShoppingListPreview(
            items = listOf(updated, added),
            toAdd = listOf(added),
            toUpdate = listOf(updated),
            toRemove = emptyList(),
            recipeCount = 0,
            baseCount = 0,
            existingCount = current.items.size,
        )

        assertTrue(repository.applyPreview(preview).isSuccess)
        val after = repository.list.first()!!

        assertEquals(5.0, after.items.first { it.id == target.id }.qty ?: 0.0, 0.001)
        assertTrue(after.items.any { it.name == "Тестовый продукт" })
    }

    private fun entry(recipe: Recipe, servings: Int = recipe.servings) = PlanEntry(
        id = "entry-${recipe.id}",
        date = "2026-12-07",
        slot = MealSlot.DINNER,
        recipeId = recipe.id,
        recipeTitle = recipe.title,
        dishGroup = recipe.dishGroup,
        servings = servings,
        minutes = recipe.totalMinutes,
        ingredientCount = recipe.ingredients.size,
    )

    private fun recipeSource() = ItemSource(
        type = SourceType.RECIPE,
        id = pasta.id,
        title = pasta.title,
        colorIndex = abs(pasta.id.hashCode()) % 6,
    )
}
