package ru.kitchenflow.core.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanWeekTest {
    @Test
    fun `monday starts its own week`() {
        assertEquals(LocalDate.of(2026, 12, 7), PlanWeek.startOf(LocalDate.of(2026, 12, 7)))
    }

    @Test
    fun `wednesday starts on monday`() {
        assertEquals(LocalDate.of(2026, 12, 7), PlanWeek.startOf(LocalDate.of(2026, 12, 9)))
    }

    @Test
    fun `sunday belongs to week started on monday`() {
        assertEquals(LocalDate.of(2026, 12, 7), PlanWeek.startOf(LocalDate.of(2026, 12, 13)))
    }

    @Test
    fun `start of week crosses month and year boundaries`() {
        assertEquals(LocalDate.of(2025, 12, 29), PlanWeek.startOf(LocalDate.of(2026, 1, 1)))
    }

    @Test
    fun `previous week crosses year boundary`() {
        val start = PlanWeek.startOf(LocalDate.of(2026, 1, 1))

        assertEquals(LocalDate.of(2025, 12, 22), PlanWeek.shift(start, -1))
    }

    @Test
    fun `next week crosses year boundary`() {
        val start = PlanWeek.startOf(LocalDate.of(2026, 12, 31))

        assertEquals(LocalDate.of(2027, 1, 4), PlanWeek.shift(start, 1))
    }

    @Test
    fun `week days run monday to sunday and mark today only in its week`() {
        val days = PlanWeek.days(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 9))

        assertEquals(7, days.size)
        assertEquals(
            listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"),
            days.map { it.label },
        )
        assertEquals("2026-12-07", days.first().date)
        assertEquals("2026-12-13", days.last().date)
        assertEquals(listOf("2026-12-09"), days.filter { it.isToday }.map { it.date })

        val otherWeek = PlanWeek.days(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 9))

        assertTrue(otherWeek.none { it.isToday })
    }

    @Test
    fun `entries of other weeks are filtered out`() {
        val entries = listOf(
            entry("2026-12-06"),
            entry("2026-12-07"),
            entry("2026-12-13"),
            entry("2026-12-14"),
        )

        val week = PlanWeek.entries(entries, LocalDate.of(2026, 12, 7))

        assertEquals(listOf("2026-12-07", "2026-12-13"), week.map { it.date })
    }

    @Test
    fun `invalid date has no week`() {
        assertNull(PlanWeek.startOf("не дата"))
    }

    private fun entry(date: String) = PlanEntry(
        id = "entry-$date",
        date = date,
        slot = MealSlot.BREAKFAST,
        recipeId = "demo-oatmeal",
        recipeTitle = "Овсянка",
        dishGroup = DishGroup.OTHER,
        servings = 2,
    )
}
