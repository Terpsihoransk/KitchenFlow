package ru.kitchenflow.core.domain

object QuantityFormatter {
    fun format(qty: Double?, qtyMax: Double? = null, unit: Unit): String {
        if (unit == Unit.TO_TASTE) return unit.label
        val single = number(qty)
        val range = if (qtyMax != null) "$single–${number(qtyMax)}" else single
        return "$range ${unit.label}".trim()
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
}
