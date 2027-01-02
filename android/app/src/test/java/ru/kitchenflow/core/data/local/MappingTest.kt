package ru.kitchenflow.core.data.local

import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kitchenflow.core.domain.Category
import ru.kitchenflow.core.domain.DishGroup
import ru.kitchenflow.core.domain.MealSlot
import ru.kitchenflow.core.domain.Unit
import ru.kitchenflow.core.domain.SourceType
import ru.kitchenflow.core.domain.NoteType
import ru.kitchenflow.core.network.BaseBasketDto
import ru.kitchenflow.core.network.ListDto
import ru.kitchenflow.core.network.ListItemDto
import ru.kitchenflow.core.network.MembershipDto
import ru.kitchenflow.core.network.RecipeDto

class MappingTest {
    @Test
    fun `recipe payload round trips ingredients steps and notes`() {
        val recipe = ru.kitchenflow.core.domain.Recipe(
            id = "r1",
            ownerUid = "u1",
            memberUids = listOf("u1"),
            title = "Борщ",
            description = "Наваристый",
            servings = 4,
            prepMinutes = 15,
            cookMinutes = 60,
            dishGroup = DishGroup.SOUP,
            ingredients = listOf(
                ru.kitchenflow.core.domain.Ingredient(
                    id = "i1",
                    name = "Свёкла",
                    qty = 2.0,
                    unit = Unit.PIECE,
                    note = "тёртая",
                ),
            ),
            steps = listOf(ru.kitchenflow.core.domain.RecipeStep("s1", 1, "Сварить")),
            notes = listOf(
                ru.kitchenflow.core.domain.RecipeNote("n1", NoteType.TEXT, "Совет", text = "Вкусно"),
            ),
            tags = listOf("Обед"),
        )
        val json = recipe.toPayloadJson()
        val restored = recipe.copy(
            ingredients = parseRecipePayload(json).toDomainIngredients(),
            steps = parseRecipePayload(json).toDomainSteps(),
            notes = parseRecipePayload(json).toDomainNotes(),
        )
        assertEquals(recipe.ingredients, restored.ingredients)
        assertEquals(recipe.steps, restored.steps)
        assertEquals(recipe.notes, restored.notes)

        val entity = recipe.toEntity(pending = true)
        val domain = entity.toDomain(emptyList())
        assertEquals("Борщ", domain.title)
        assertEquals(DishGroup.SOUP, domain.dishGroup)
        assertEquals(1, domain.ingredients.size)
        assertTrue(entity.pending)
    }

    @Test
    fun `awaiting recipe is mapped read only`() {
        val dto = RecipeDto(
            id = "ABCDEF00-0000-0000-0000-000000000001",
            ownerId = "u1",
            title = "Старый рецепт",
            role = "editor",
            migrationStatus = "awaiting",
        )
        val entity = dto.toEntity()
        assertEquals("abcdef00-0000-0000-0000-000000000001", entity.id)
        val domain = entity.toDomain(emptyList())
        assertTrue(domain.migrationAwaiting)
        assertFalse(domain.canEdit)
        assertEquals(ru.kitchenflow.core.domain.ShareRole.EDITOR, domain.role)
    }

    @Test
    fun `list item checked by is resolved to member name`() {
        val dto = ListItemDto(
            id = "item1",
            listId = "list1",
            name = "Хлеб",
            normalizedName = "хлеб",
            qty = 1.0,
            unit = "PIECE",
            checked = true,
            checkedBy = "u2",
            category = "BAKERY",
            sources = listOf(
                JsonObject(mapOf("type" to kotlinx.serialization.json.JsonPrimitive("MANUAL"))),
            ),
        )
        val entity = dto.toEntity()
        val memberships = listOf(
            MembershipDto(
                entityType = "list",
                entityId = "list1",
                userId = "u2",
                displayName = "Максим",
                role = "editor",
            ).toEntity(),
        )
        val item = entity.toDomainItem("u1", memberships)
        assertEquals("Максим", item.checkedBy)
        assertEquals(Unit.PIECE, item.unit)
        assertEquals(Category.BAKERY, item.category)
        assertEquals(SourceType.MANUAL, item.sources.single().type)

        val self = entity.copy(checkedBy = "u1").toDomainItem("u1", memberships)
        assertEquals("Вы", self.checkedBy)
    }

    @Test
    fun `list and base dto map metadata`() {
        val list = ListDto(
            id = "L1",
            ownerId = "u1",
            title = "Покупки",
            periodStart = "2027-01-04",
            periodEnd = "2027-01-10",
            role = "editor",
            migrationStatus = "awaiting",
        ).toEntity()
        assertEquals("l1", list.id)
        assertEquals("editor", list.role)
        assertEquals("awaiting", list.migrationStatus)

        val base = BaseBasketDto(id = "B1", ownerId = "u1", title = "База", role = "owner").toEntity()
        assertEquals("b1", base.id)
        assertEquals("owner", base.apiRole().name.lowercase())
    }
}
