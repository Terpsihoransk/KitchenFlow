package ru.kitchenflow.core.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.kitchenflow.core.data.demo.DemoPlan

class PlanTest {
    private val plan = DemoPlan.create(LocalDate.of(2026, 12, 9))

    @Test
    fun `week days cover monday to sunday and mark today`() {
        val days = plan.days(LocalDate.of(2026, 12, 9))

        assertEquals(7, days.size)
        assertEquals("2026-12-07", days.first().date)
        assertEquals("Пн", days.first().label)
        assertEquals(7, days.first().dayOfMonth)
        assertTrue(days.first { it.date == "2026-12-09" }.isToday)
        assertEquals("2026-12-13", days.last().date)
    }

    @Test
    fun `entries for a day follow meal order`() {
        val entries = plan.entriesFor("2026-12-07")

        assertEquals(
            listOf(MealSlot.BREAKFAST, MealSlot.LUNCH, MealSlot.DINNER),
            entries.map { it.slot },
        )
    }

    @Test
    fun `summary counts meals and distinct recipes`() {
        assertEquals(21, plan.mealCount)
        assertEquals(4, plan.recipeCount)
    }
}
