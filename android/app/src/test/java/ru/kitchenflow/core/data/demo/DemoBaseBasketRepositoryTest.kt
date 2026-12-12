package ru.kitchenflow.core.data.demo

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kitchenflow.core.domain.ProductNameNormalizer
import ru.kitchenflow.core.domain.Unit

class DemoBaseBasketRepositoryTest {
    @Test
    fun `editing a product keeps its category and inclusion`() = runBlocking {
        val repository = DemoBaseBasketRepository()
        val before = repository.items.first()
        val original = before.first { !it.includeByDefault }

        val edited = original.copy(
            name = "Багет пшеничный",
            normalizedName = ProductNameNormalizer.normalize("Багет пшеничный"),
            qty = 2.0,
            unit = Unit.PIECE,
        )
        assertTrue(repository.save(edited).isSuccess)

        val items = repository.items.first()
        val updated = items.first { it.id == original.id }

        assertEquals("Багет пшеничный", updated.name)
        assertEquals("багет пшеничный", updated.normalizedName)
        assertEquals(2.0, updated.qty!!, 0.0)
        assertEquals(Unit.PIECE, updated.unit)
        assertEquals(original.category, updated.category)
        assertEquals(original.includeByDefault, updated.includeByDefault)
        assertEquals(original.note, updated.note)
        assertEquals(before.size, items.size)
    }
}
