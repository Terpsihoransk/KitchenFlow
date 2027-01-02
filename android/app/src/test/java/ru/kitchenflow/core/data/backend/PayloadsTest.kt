package ru.kitchenflow.core.data.backend

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.DishGroup
import ru.kitchenflow.core.domain.Recipe
import ru.kitchenflow.core.domain.ShoppingItem
import ru.kitchenflow.core.domain.Unit

class PayloadsTest {
    @Test
    fun `recipe patch sends only changed fields`() {
        val before = recipe(title = "Борщ")
        assertNull(recipePatchBody(before, before.copy()))

        val patch = recipePatchBody(before, before.copy(title = "Щи", cookMinutes = 30))
        assertEquals("Щи", patch?.get("title")?.jsonPrimitive?.content)
        assertEquals("30", patch?.get("cook_minutes")?.jsonPrimitive?.content)
        assertEquals(setOf("title", "cook_minutes"), patch?.keys)
    }

    @Test
    fun `list item put body sends nulls for empty quantity and checked by`() {
        val item = ShoppingItem(
            id = "item-1",
            name = "Хлеб",
            normalizedName = "хлеб",
            qty = null,
            qtyMax = null,
            unit = Unit.PIECE,
            category = Category.BAKERY,
            sources = listOf(
                ru.kitchenflow.core.domain.ItemSource(
                    type = ru.kitchenflow.core.domain.SourceType.MANUAL,
                    id = "manual",
                    title = "Вручную",
                    colorIndex = 7,
                ),
            ),
        )
        val body = listItemPutBody(item)
        assertEquals(JsonNull, body["qty"])
        assertEquals(JsonNull, body["checked_by"])
        assertEquals("PIECE", body["unit"]?.jsonPrimitive?.content)
        assertTrue(body["sources"].toString().contains("MANUAL"))
    }

    private fun recipe(title: String, cookMinutes: Int? = null) = Recipe(
        id = "r1",
        ownerUid = "u1",
        memberUids = listOf("u1"),
        title = title,
        description = "",
        servings = 2,
        prepMinutes = null,
        cookMinutes = cookMinutes,
        dishGroup = DishGroup.SOUP,
        ingredients = emptyList(),
        steps = emptyList(),
        notes = emptyList(),
        tags = emptyList(),
    )
}
