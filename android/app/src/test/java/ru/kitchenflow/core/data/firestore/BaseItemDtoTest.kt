package ru.kitchenflow.core.data.firestore

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.kitchenflow.core.data.demo.DemoBaseBasket

class BaseItemDtoTest {
    @Test
    fun `roundtrip keeps base item fields`() {
        val source = DemoBaseBasket.items.first()
        val mapped = source.toDto().toDomain()

        assertEquals(source.id, mapped.id)
        assertEquals(source.name, mapped.name)
        assertEquals(source.normalizedName, mapped.normalizedName)
        assertEquals(source.qty, mapped.qty)
        assertEquals(source.unit, mapped.unit)
        assertEquals(source.category, mapped.category)
        assertEquals(source.includeByDefault, mapped.includeByDefault)
    }
}
