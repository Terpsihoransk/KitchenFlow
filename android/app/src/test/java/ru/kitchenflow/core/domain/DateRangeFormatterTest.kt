package ru.kitchenflow.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class DateRangeFormatterTest {
    @Test
    fun `same month is compressed`() {
        assertEquals("7–13 декабря", DateRangeFormatter.period("2026-12-07", "2026-12-13"))
    }

    @Test
    fun `different months keep both months`() {
        assertEquals(
            "28 декабря — 3 января",
            DateRangeFormatter.period("2026-12-28", "2027-01-03"),
        )
    }
}
