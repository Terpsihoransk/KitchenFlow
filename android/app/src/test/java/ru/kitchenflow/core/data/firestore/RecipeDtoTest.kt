package ru.kitchenflow.core.data.firestore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kitchenflow.core.data.demo.DemoRecipes

class RecipeDtoTest {
    @Test
    fun `roundtrip keeps recipe fields`() {
        val source = DemoRecipes.all.first()
        val mapped = source.toDto().toDomain()

        assertEquals(source.id, mapped.id)
        assertEquals(source.title, mapped.title)
        assertEquals(source.dishGroup, mapped.dishGroup)
        assertEquals(source.ingredients.size, mapped.ingredients.size)
        assertEquals(source.steps.size, mapped.steps.size)
        assertEquals(source.notes.size, mapped.notes.size)
        assertTrue(mapped.isShared)
        assertEquals("200 г", mapped.ingredients.first().let {
            ru.kitchenflow.core.domain.QuantityFormatter.format(it.qty, it.qtyMax, it.unit)
        })
    }

    @Test
    fun `roles are written to the recipe map`() {
        val source = DemoRecipes.all.first()
        val roles = mapOf(source.ownerUid to "owner")
        val map = source.toDto().copy(roles = roles).toMap()

        assertEquals(roles, map["roles"])
    }
}
