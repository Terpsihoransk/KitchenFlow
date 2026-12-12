package ru.kitchenflow.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ActiveListSelectionTest {
    @Test
    fun `stored list wins while it is still available`() {
        val chosen = ListSelection.choose("shared-list", listOf("shared-list", "own-list"))

        assertEquals("shared-list", chosen)
    }

    @Test
    fun `missing stored list falls back to the freshest candidate`() {
        val chosen = ListSelection.choose(null, listOf("shared-list", "own-list"))

        assertEquals("shared-list", chosen)
    }

    @Test
    fun `no candidates means a new list is needed`() {
        val chosen = ListSelection.choose("own-list", emptyList())

        assertNull(chosen)
    }

    @Test
    fun `stored list that is no longer a candidate is ignored`() {
        val chosen = ListSelection.choose("deleted-list", listOf("shared-list", "own-list"))

        assertEquals("shared-list", chosen)
    }

    @Test
    fun `stored list stays active when it is the only candidate`() {
        val chosen = ListSelection.choose("own-list", listOf("own-list"))

        assertEquals("own-list", chosen)
    }
}
