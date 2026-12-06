package ru.kitchenflow.core.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ProductNameNormalizerTest {
    @Test
    fun `lowercases and converts yo`() {
        assertEquals("морковь", ProductNameNormalizer.normalize("МОРКОВЬ"))
        assertEquals("свекла", ProductNameNormalizer.normalize("Свёкла"))
    }

    @Test
    fun `removes punctuation and collapses spaces`() {
        assertEquals(
            "помидоры черри",
            ProductNameNormalizer.normalize("  Помидоры,   черри!  "),
        )
    }

    @Test
    fun `keeps product words intact`() {
        assertEquals(
            "сыр пармезан",
            ProductNameNormalizer.normalize("Сыр «Пармезан»"),
        )
    }
}
