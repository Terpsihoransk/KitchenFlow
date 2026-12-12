package ru.kitchenflow.core.data.demo

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.Unit

class DemoShoppingListRepositoryTest {
    @Test
    fun `toggling an item marks it bought by the current user`() = runBlocking {
        val repository = DemoShoppingListRepository()
        val before = repository.list.first()!!
        val target = before.items.first { !it.checked }

        assertTrue(repository.toggle(target.id).isSuccess)
        val after = repository.list.first()!!

        val updated = after.items.first { it.id == target.id }
        assertTrue(updated.checked)
        assertEquals("Вы", updated.checkedBy)
    }

    @Test
    fun `editing an item keeps its checked state and sources`() = runBlocking {
        val repository = DemoShoppingListRepository()
        val target = repository.list.first()!!.items.first { it.checked }
        val sources = target.sources

        assertTrue(repository.updateItem(target.id, "Молоко отборное", 2.0, Unit.LITER).isSuccess)
        val updated = repository.list.first()!!.items.first { it.id == target.id }

        assertEquals("Молоко отборное", updated.name)
        assertEquals("молоко отборное", updated.normalizedName)
        assertEquals(2.0, updated.qty!!, 0.0)
        assertEquals(Unit.LITER, updated.unit)
        assertTrue(updated.checked)
        assertEquals(target.checkedBy, updated.checkedBy)
        assertEquals(sources, updated.sources)
        assertEquals(target.category, updated.category)
    }

    @Test
    fun `editing an item without a name fails`() = runBlocking {
        val repository = DemoShoppingListRepository()
        val target = repository.list.first()!!.items.first()

        val result = repository.updateItem(target.id, "   ", 1.0, Unit.PIECE)

        assertTrue(result.isFailure)
        assertEquals("Укажите название", result.exceptionOrNull()?.message)
        assertEquals(target, repository.list.first()!!.items.first { it.id == target.id })
    }

    @Test
    fun `refresh keeps the current list`() = runBlocking {
        val repository = DemoShoppingListRepository()
        val before = repository.list.first()

        assertTrue(repository.refresh().isSuccess)
        val after = repository.list.first()

        assertEquals(before, after)
    }

    @Test
    fun `adding a recipe creates items with a recipe source`() = runBlocking {
        val repository = DemoShoppingListRepository()
        val recipe = DemoRecipes.all.first { it.id == "demo-pasta" }

        val result = repository.addRecipe(recipe, recipe.servings)
        assertTrue(result.isSuccess)
        val list = repository.list.first()!!

        assertTrue(list.items.any { item -> item.sources.any { it.id == recipe.id } })
        assertTrue(
            list.items.first { it.normalizedName == "спагетти" }
                .sources.any { it.id == recipe.id },
        )
    }

    @Test
    fun `observing lists returns the personal list`() = runBlocking {
        val repository = DemoShoppingListRepository()

        val lists = repository.observeLists().first()

        assertEquals(1, lists.size)
        val summary = lists.single()
        assertEquals(DemoShoppingList.list.id, summary.id)
        assertEquals("Покупки", summary.title)
        assertTrue(summary.isOwner)
        assertTrue(summary.isPersonal)
        assertEquals(1, summary.memberCount)
    }

    @Test
    fun `creating a list adds it and switches to it`() = runBlocking {
        val repository = DemoShoppingListRepository()

        assertTrue(repository.createList("Дача").isSuccess)
        val lists = repository.observeLists().first()

        assertEquals(2, lists.size)
        val created = lists.first { it.title == "Дача" }
        assertTrue(created.isOwner)
        assertEquals(created.id, repository.list.first()!!.id)
    }

    @Test
    fun `deleting a list removes it and switches to another`() = runBlocking {
        val repository = DemoShoppingListRepository()
        repository.createList("Дача")
        val created = repository.observeLists().first().first { it.title == "Дача" }

        assertTrue(repository.deleteList(created.id).isSuccess)
        val lists = repository.observeLists().first()

        assertEquals(listOf(DemoShoppingList.list.id), lists.map { it.id })
        assertEquals(DemoShoppingList.list.id, repository.list.first()!!.id)
    }

    @Test
    fun `adding to a specific list keeps the active list and fills the target`() = runBlocking {
        val repository = DemoShoppingListRepository()
        repository.createList("Дача")
        val personal = repository.observeLists().first().first { it.title == "Покупки" }

        assertTrue(
            repository.addItem("Уголь", 2.0, Unit.KILOGRAM, Category.OTHER, personal.id)
                .isSuccess,
        )

        assertEquals("Дача", repository.list.first()!!.title)
        assertFalse(repository.list.first()!!.items.any { it.name == "Уголь" })

        assertTrue(repository.activateList(personal.id).isSuccess)
        assertTrue(repository.list.first()!!.items.any { it.name == "Уголь" })
    }

    @Test
    fun `adding to an unknown list fails`() = runBlocking {
        val repository = DemoShoppingListRepository()

        val result = repository.addItem("Уголь", 1.0, Unit.PIECE, Category.OTHER, "missing")

        assertTrue(result.isFailure)
        assertFalse(repository.list.first()!!.items.any { it.name == "Уголь" })
    }
}
