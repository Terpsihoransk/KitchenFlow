package ru.kitchenflow.core.data.firestore

import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Test
import ru.kitchenflow.core.data.demo.DemoShoppingList

class ShoppingDtoTest {
    @Test
    fun `item roundtrip keeps checks and sources`() {
        val source = DemoShoppingList.list.items.first { it.checked }
        val mapped = source.toDto().toDomain()

        assertEquals(source.id, mapped.id)
        assertEquals(source.name, mapped.name)
        assertEquals(source.qty, mapped.qty)
        assertEquals(source.unit, mapped.unit)
        assertEquals(source.checked, mapped.checked)
        assertEquals(source.checkedBy, mapped.checkedBy)
        assertEquals(source.category, mapped.category)
        assertEquals(source.sources, mapped.sources)
    }

    @Test
    fun `removed flag survives roundtrip`() {
        val item = DemoShoppingList.list.items.first().copy(removedByUser = true)
        val mapped = item.toDto().toDomain()

        assertEquals(true, mapped.removedByUser)
    }

    @Test
    fun `list metadata maps to domain`() {
        val now = Timestamp.now()
        val dto = ShoppingListDto(
            id = "list_test",
            ownerUid = "user",
            memberUids = listOf("user"),
            roles = mapOf("user" to "owner"),
            title = "Покупки",
            periodStart = "2026-12-07",
            periodEnd = "2026-12-13",
            createdAt = now,
            updatedAt = now,
        )

        val domain = dto.toDomain(DemoShoppingList.list.items)

        assertEquals("list_test", domain.id)
        assertEquals("Покупки", domain.title)
        assertEquals("2026-12-07", domain.periodStart)
        assertEquals("2026-12-13", domain.periodEnd)
        assertEquals(DemoShoppingList.list.items.size, domain.totalCount)
    }
}
