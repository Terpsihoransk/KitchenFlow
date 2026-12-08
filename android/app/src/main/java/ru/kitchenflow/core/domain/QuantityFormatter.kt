package ru.kitchenflow.core.domain

object QuantityFormatter {
    fun format(qty: Double?, qtyMax: Double? = null, unit: Unit): String {
        if (unit == Unit.TO_TASTE) return unit.label
        val single = number(qty)
        val range = if (qtyMax != null) "$single–${number(qtyMax)}" else single
        return "$range ${unit.label}".trim()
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
