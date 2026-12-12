package ru.kitchenflow.core.data.firestore

import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Test
import ru.kitchenflow.core.data.demo.DemoPlan
import ru.kitchenflow.core.domain.DishGroup
import ru.kitchenflow.core.domain.MealSlot

class PlanDtoTest {
    @Test
    fun `entry roundtrip keeps recipe snapshot and servings`() {
        val source = DemoPlan.plan.entries.first { it.slot == MealSlot.LUNCH }
        val mapped = source.toDto().toDomain()

        assertEquals(source.id, mapped.id)
        assertEquals(source.date, mapped.date)
        assertEquals(source.slot, mapped.slot)
        assertEquals(source.recipeId, mapped.recipeId)
        assertEquals(source.recipeTitle, mapped.recipeTitle)
        assertEquals(source.dishGroup, mapped.dishGroup)
        assertEquals(source.servings, mapped.servings)
        assertEquals(source.minutes, mapped.minutes)
        assertEquals(source.ingredientCount, mapped.ingredientCount)
    }

    @Test
    fun `entry map writes the fields the rules expect`() {
        val entry = DemoPlan.plan.entries.first().toDto()
        val map = entry.toMap()

        assertEquals(entry.date, map["date"])
        assertEquals(entry.slot, map["slot"])
        assertEquals(entry.recipeId, map["recipeId"])
        assertEquals(entry.recipeTitle, map["recipeTitle"])
        assertEquals(entry.dishGroup, map["dishGroup"])
        assertEquals(entry.servings, map["servings"])
        assertEquals(entry.minutes, map["minutes"])
        assertEquals(entry.ingredientCount, map["ingredientCount"])
    }

    @Test
    fun `plan metadata maps to domain`() {
        val now = Timestamp.now()
        val dto = PlanDocumentDto(
            id = "plan_user",
            ownerUid = "user",
            memberUids = listOf("user"),
            roles = mapOf("user" to "owner"),
            title = "Неделя",
            startDate = "2026-12-07",
            endDate = "2026-12-13",
            createdAt = now,
            updatedAt = now,
        )

        val domain = dto.toDomain(DemoPlan.plan.entries)

        assertEquals("plan_user", domain.id)
        assertEquals("Неделя", domain.title)
        assertEquals("2026-12-07", domain.startDate)
        assertEquals("2026-12-13", domain.endDate)
        assertEquals(DemoPlan.plan.entries.size, domain.mealCount)
    }

    @Test
    fun `entries from firestore are sorted by date and meal order`() {
        val entries = listOf(
            PlanEntryDto(id = "c", date = "2026-12-08", slot = MealSlot.DINNER.name),
            PlanEntryDto(id = "b", date = "2026-12-08", slot = MealSlot.BREAKFAST.name),
            PlanEntryDto(id = "a", date = "2026-12-07", slot = MealSlot.LUNCH.name),
            PlanEntryDto(id = "d", date = "2026-12-08", slot = MealSlot.LUNCH.name),
        )

        val sorted = entries.toSortedDomain()

        assertEquals(listOf("a", "b", "d", "c"), sorted.map { it.id })
    }

    @Test
    fun `unknown slot and dish group fall back to safe values`() {
        val dto = PlanEntryDto(
            id = "x",
            date = "2026-12-07",
            slot = "SNACK",
            dishGroup = "UNKNOWN",
        )

        val mapped = dto.toDomain()

        assertEquals(MealSlot.BREAKFAST, mapped.slot)
        assertEquals(DishGroup.OTHER, mapped.dishGroup)
    }
}
