package ru.kitchenflow.core.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

enum class MealSlot(val title: String, val order: Int) {
    BREAKFAST("Завтрак", 0),
    LUNCH("Обед", 1),
    DINNER("Ужин", 2),
}

data class PlanEntry(
    val id: String,
    val date: String,
    val slot: MealSlot,
    val recipeId: String,
    val recipeTitle: String,
    val dishGroup: DishGroup,
    val servings: Int,
    val minutes: Int? = null,
    val ingredientCount: Int = 0,
)

data class Plan(
    val id: String,
    val title: String,
    val startDate: String,
    val endDate: String,
    val entries: List<PlanEntry>,
) {
    val mealCount: Int get() = entries.size
    val recipeCount: Int get() = entries.map { it.recipeId }.distinct().size

    fun entriesFor(date: String): List<PlanEntry> =
        entries.filter { it.date == date }.sortedBy { it.slot.order }

    fun days(today: LocalDate = LocalDate.now()): List<PlanDay> {
        val start = runCatching { LocalDate.parse(startDate) }.getOrNull() ?: return emptyList()
        val end = runCatching { LocalDate.parse(endDate) }.getOrNull() ?: start
        val last = if (end.isBefore(start)) start else end
        return generateSequence(start) { it.plusDays(1) }
            .takeWhile { !it.isAfter(last) }
            .take(14)
            .map { date ->
                PlanDay(
                    date = date.toString(),
                    label = date.dayOfWeek.label(),
                    dayOfMonth = date.dayOfMonth,
                    isToday = date == today,
                )
            }
            .toList()
    }

    private fun DayOfWeek.label(): String = getDisplayName(TextStyle.SHORT, Locale.forLanguageTag("ru"))
        .replace(".", "")
        .replaceFirstChar { it.uppercase() }
}

data class PlanDay(
    val date: String,
    val label: String,
    val dayOfMonth: Int,
    val isToday: Boolean,
)
