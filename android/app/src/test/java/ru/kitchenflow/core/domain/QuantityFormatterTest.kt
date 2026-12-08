package ru.kitchenflow.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class QuantityFormatterTest {
    @Test
    fun `formats whole grams`() {
        assertEquals("200 г", QuantityFormatter.format(200.0, unit = Unit.GRAM))
    }

    @Test
    fun `formats fractional pieces with comma`() {
        assertEquals("0,5 шт", QuantityFormatter.format(0.5, unit = Unit.PIECE))
    }

    @Test
    fun `formats range`() {
        assertEquals("2–3 шт", QuantityFormatter.format(2.0, 3.0, Unit.PIECE))
    }

    @Test
    fun `formats to taste`() {
        assertEquals("по вкусу", QuantityFormatter.format(null, unit = Unit.TO_TASTE))
    }
}
