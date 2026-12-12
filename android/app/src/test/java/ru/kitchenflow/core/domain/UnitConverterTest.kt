package ru.kitchenflow.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class UnitConverterTest {
    @Test
    fun `mass and volume collapse to grams and milliliters`() {
        assertEquals(Unit.GRAM, UnitConverter.canonical(Unit.GRAM))
        assertEquals(Unit.GRAM, UnitConverter.canonical(Unit.KILOGRAM))
        assertEquals(Unit.MILLILITER, UnitConverter.canonical(Unit.MILLILITER))
        assertEquals(Unit.MILLILITER, UnitConverter.canonical(Unit.LITER))
    }

    @Test
    fun `count and spoon units stay as they are`() {
        assertEquals(Unit.PIECE, UnitConverter.canonical(Unit.PIECE))
        assertEquals(Unit.PACK, UnitConverter.canonical(Unit.PACK))
        assertEquals(Unit.CUP, UnitConverter.canonical(Unit.CUP))
        assertEquals(Unit.TABLESPOON, UnitConverter.canonical(Unit.TABLESPOON))
        assertEquals(Unit.TO_TASTE, UnitConverter.canonical(Unit.TO_TASTE))
    }

    @Test
    fun `large units scale to the canonical base`() {
        assertEquals(1500.0, UnitConverter.toCanonical(1.5, Unit.KILOGRAM) ?: 0.0, 0.001)
        assertEquals(1250.0, UnitConverter.toCanonical(1.25, Unit.LITER) ?: 0.0, 0.001)
        assertEquals(3.0, UnitConverter.toCanonical(3.0, Unit.PIECE) ?: 0.0, 0.001)
        assertEquals(null, UnitConverter.toCanonical(null, Unit.KILOGRAM))
    }

    @Test
    fun `canonical quantities scale back to the requested unit`() {
        assertEquals(1.5, UnitConverter.fromCanonical(1500.0, Unit.KILOGRAM) ?: 0.0, 0.001)
        assertEquals(1250.0, UnitConverter.fromCanonical(1250.0, Unit.MILLILITER) ?: 0.0, 0.001)
        assertEquals(2.0, UnitConverter.fromCanonical(2.0, Unit.PIECE) ?: 0.0, 0.001)
    }
}
