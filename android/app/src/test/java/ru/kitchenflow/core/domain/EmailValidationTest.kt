package ru.kitchenflow.core.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailValidationTest {
    @Test
    fun `accepts regular emails`() {
        assertTrue("arsenjeva.ea@gmail.com".looksLikeEmail())
        assertTrue("guest+tag@example.co.uk".looksLikeEmail())
        assertTrue("  Guest@Example.RU  ".looksLikeEmail())
    }

    @Test
    fun `rejects broken emails`() {
        assertFalse("".looksLikeEmail())
        assertFalse("guest".looksLikeEmail())
        assertFalse("guest@".looksLikeEmail())
        assertFalse("@example.com".looksLikeEmail())
        assertFalse("guest@example".looksLikeEmail())
        assertFalse("gu est@example.com".looksLikeEmail())
    }
}
