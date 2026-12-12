package ru.kitchenflow.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class QuantityFormatterTest {
    @Test
    fun `formats whole grams`() {
        assertEquals("200 г", QuantityFormatter.format(200.0, unit = Unit.GRAM))
    }

    @Test
    fun `formats large masses as kilograms`() {
        assertEquals("1,5 кг", QuantityFormatter.format(1500.0, unit = Unit.GRAM))
        assertEquals("1 кг", QuantityFormatter.format(1000.0, unit = Unit.GRAM))
        assertEquals("2,5–3,5 кг", QuantityFormatter.format(2500.0, 3500.0, Unit.GRAM))
    }

    @Test
    fun `formats large volumes as liters`() {
        assertEquals("1,25 л", QuantityFormatter.format(1250.0, unit = Unit.MILLILITER))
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

    @Test
    fun `formats portions with russian plurals`() {
        assertEquals("1 порция", QuantityFormatter.portions(1))
        assertEquals("2 порции", QuantityFormatter.portions(2))
        assertEquals("5 порций", QuantityFormatter.portions(5))
        assertEquals("11 порций", QuantityFormatter.portions(11))
        assertEquals("21 порция", QuantityFormatter.portions(21))
    }

    @Test
    fun `formats products with russian plurals`() {
        assertEquals("1 продукт", QuantityFormatter.products(1))
        assertEquals("2 продукта", QuantityFormatter.products(2))
        assertEquals("5 продуктов", QuantityFormatter.products(5))
        assertEquals("11 продуктов", QuantityFormatter.products(11))
        assertEquals("21 продукт", QuantityFormatter.products(21))
    }

    @Test
    fun `formats meals and recipes with russian plurals`() {
        assertEquals("1 блюдо", QuantityFormatter.meals(1))
        assertEquals("2 блюда", QuantityFormatter.meals(2))
        assertEquals("21 блюдо", QuantityFormatter.meals(21))
        assertEquals("1 рецепт", QuantityFormatter.recipes(1))
        assertEquals("4 рецепта", QuantityFormatter.recipes(4))
        assertEquals("5 рецептов", QuantityFormatter.recipes(5))
    }
}
