package ru.kitchenflow.core.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateRangeFormatter {
    private val locale = Locale.forLanguageTag("ru")
    private val dayMonth = DateTimeFormatter.ofPattern("d MMMM", locale)

    fun period(startDate: String, endDate: String): String {
        val start = runCatching { LocalDate.parse(startDate) }.getOrNull() ?: return ""
        val end = runCatching { LocalDate.parse(endDate) }.getOrNull() ?: return ""
        return if (start.year == end.year && start.month == end.month) {
            "${start.dayOfMonth}–${end.format(dayMonth)}"
        } else {
            "${start.format(dayMonth)} — ${end.format(dayMonth)}"
        }
    }

    fun dayMonth(date: String): String {
        val parsed = runCatching { LocalDate.parse(date) }.getOrNull() ?: return date
        return parsed.format(dayMonth)
    }
}
