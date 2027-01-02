package ru.kitchenflow.core.data.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncLogicTest {
    @Test
    fun `outbox retry backoff grows and caps`() {
        assertEquals(1_000L, outboxRetryDelayMs(1, null))
        assertEquals(2_000L, outboxRetryDelayMs(2, null))
        assertEquals(4_000L, outboxRetryDelayMs(3, null))
        assertEquals(8_000L, outboxRetryDelayMs(4, null))
        assertEquals(16_000L, outboxRetryDelayMs(5, null))
        assertEquals(30_000L, outboxRetryDelayMs(6, null))
        assertEquals(30_000L, outboxRetryDelayMs(20, null))
    }

    @Test
    fun `retry after header wins and is bounded`() {
        assertEquals(42_000L, outboxRetryDelayMs(1, 42))
        assertEquals(1_000L, outboxRetryDelayMs(1, 0))
        assertEquals(60_000L, outboxRetryDelayMs(1, 3600))
    }
}
