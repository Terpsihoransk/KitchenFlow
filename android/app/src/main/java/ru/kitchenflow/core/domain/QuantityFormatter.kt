package ru.kitchenflow.core.domain

import kotlin.math.abs

object QuantityFormatter {
    fun format(qty: Double?, qtyMax: Double? = null, unit: Unit): String {
        if (unit == Unit.TO_TASTE) return unit.label
        val (value, upper, displayUnit) = displayScale(qty, qtyMax, unit)
        val single = number(value)
        val range = if (upper != null) "$single–${number(upper)}" else single
        return "$range ${displayUnit.label}".trim()
    }

    fun portions(count: Int): String = plural(count, "порция", "порции", "порций")

    fun products(count: Int): String = plural(count, "продукт", "продукта", "продуктов")

    fun meals(count: Int): String = plural(count, "блюдо", "блюда", "блюд")

    fun recipes(count: Int): String = plural(count, "рецепт", "рецепта", "рецептов")

    private fun plural(count: Int, one: String, few: String, many: String): String = when {
        count % 10 == 1 && count % 100 != 11 -> "$count $one"
        count % 10 in 2..4 && count % 100 !in 12..14 -> "$count $few"
        else -> "$count $many"
    }

    private fun number(value: Double?): String {
        if (value == null) return ""
        return if (value % 1.0 == 0.0) {
            value.toInt().toString()
        } else {
            value.toString().replace('.', ',')
        }
    }

    private fun displayScale(
        qty: Double?,
        qtyMax: Double?,
        unit: Unit,
    ): Triple<Double?, Double?, Unit> {
        val target = when (unit) {
            Unit.GRAM -> Unit.KILOGRAM
            Unit.MILLILITER -> Unit.LITER
            else -> unit
        }
        if (target == unit) return Triple(qty, qtyMax, unit)
        val largest = maxOf(abs(qty ?: 0.0), abs(qtyMax ?: 0.0))
        if (largest < 1000.0) return Triple(qty, qtyMax, unit)
        return Triple(qty?.div(1000.0), qtyMax?.div(1000.0), target)
    }
}
