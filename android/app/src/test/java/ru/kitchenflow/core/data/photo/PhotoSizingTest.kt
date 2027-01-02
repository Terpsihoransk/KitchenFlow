package ru.kitchenflow.core.data.photo

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoSizingTest {
    @Test
    fun `landscape photos are scaled to max side 1080`() {
        assertEquals(1080 to 720, PhotoSizing.targetSize(4000, 2667))
        assertEquals(1080 to 607, PhotoSizing.targetSize(4000, 2250))
    }

    @Test
    fun `portrait photos are scaled by longest side`() {
        assertEquals(810 to 1080, PhotoSizing.targetSize(3000, 4000))
    }

    @Test
    fun `small photos keep their size`() {
        assertEquals(800 to 600, PhotoSizing.targetSize(800, 600))
        assertEquals(0 to 0, PhotoSizing.targetSize(0, 100))
    }
}
