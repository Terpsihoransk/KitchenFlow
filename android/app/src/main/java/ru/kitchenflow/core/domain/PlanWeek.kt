package ru.kitchenflow.core.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Календарная неделя плана: первым днём считается понедельник. */
object PlanWeek {
    const val DAY_COUNT = 7

    fun startOf(date: LocalDate): LocalDate = date.with(DayOfWeek.MONDAY)

    fun startOf(date: String): LocalDate? =
        runCatching { startOf(LocalDate.parse(date)) }.getOrNull()

    fun endOf(weekStart: LocalDate): LocalDate = weekStart.plusDays(DAY_COUNT - 1L)

    fun shift(weekStart: LocalDate, weeks: Long): LocalDate = weekStart.plusWeeks(weeks)

    fun days(weekStart: LocalDate, today: LocalDate = LocalDate.now()): List<PlanDay> =
        (0 until DAY_COUNT).map { offset ->
            val date = weekStart.plusDays(offset.toLong())
            PlanDay(
                date = date.toString(),
                label = date.dayOfWeek.shortLabel(),
                dayOfMonth = date.dayOfMonth,
                isToday = date == today,
            )
        }

    /** Записи выбранной недели. Даты в ISO-формате `yyyy-MM-dd` упорядочены лексикографически. */
    fun entries(entries: List<PlanEntry>, weekStart: LocalDate): List<PlanEntry> {
        val first = weekStart.toString()
        val last = endOf(weekStart).toString()
        return entries
            .filter { it.date in first..last }
            .sortedWith(compareBy({ it.date }, { it.slot.order }))
    }

    fun dayEntries(entries: List<PlanEntry>, date: String): List<PlanEntry> =
        entries.filter { it.date == date }.sortedBy { it.slot.order }
}

internal fun DayOfWeek.shortLabel(): String = getDisplayName(TextStyle.SHORT, Locale.forLanguageTag("ru"))
    .replace(".", "")
    .replaceFirstChar { it.uppercase() }
