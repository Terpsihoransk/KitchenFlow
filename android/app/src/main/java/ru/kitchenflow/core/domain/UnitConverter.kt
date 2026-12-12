package ru.kitchenflow.core.domain

/**
 * Приводит количества совместимых единиц к канонической: масса — граммы,
 * объём — миллилитры. Штуки, ложки и «по вкусу» остаются как есть:
 * плотность продукта неизвестна, а ложка не равна горсти.
 */
object UnitConverter {
    fun canonical(unit: Unit): Unit = when (unit.group) {
        UnitGroup.MASS -> Unit.GRAM
        UnitGroup.VOLUME -> Unit.MILLILITER
        else -> unit
    }

    fun toCanonical(qty: Double?, unit: Unit): Double? =
        qty?.let { it * multiplier(unit) }

    fun fromCanonical(qty: Double?, unit: Unit): Double? =
        qty?.let { it / multiplier(unit) }

    private fun multiplier(unit: Unit): Double = when (unit) {
        Unit.KILOGRAM, Unit.LITER -> 1000.0
        else -> 1.0
    }
}
