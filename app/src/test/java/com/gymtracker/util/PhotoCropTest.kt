package com.gymtracker.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoCropTest {

    @Test
    fun `frame in the middle of a landscape shot`() {
        // Снимок 1600 × 900 показывается в блоке шириной 400: масштаб 4.
        val rect = cropRectFromFrame(CropFrame(100f, 100f, 300f, 250f), 400f, 1600, 900)
        assertEquals(CropRect(400, 400, 664, 498), rect)
    }

    @Test
    fun `frame at the left edge`() {
        val rect = cropRectFromFrame(CropFrame(0f, 0f, 200f, 150f), 400f, 1600, 900)
        assertEquals(CropRect(0, 0, 800, 600), rect)
    }

    @Test
    fun `frame past the right and bottom edges keeps proportion`() {
        // Рамка за правый и нижний край: границы ограничиваются снимком,
        // пропорция 4:3 берётся по меньшей стороне ограниченной рамки.
        val rect = cropRectFromFrame(CropFrame(100f, 100f, 420f, 250f), 400f, 1600, 900)
        assertEquals(CropRect(400, 400, 664, 498), rect)
        assertTrue(rect.x + rect.width <= 1600)
        assertTrue(rect.y + rect.height <= 900)
    }

    @Test
    fun `frame on a portrait shot near the bottom`() {
        // Снимок 1080 × 1920 показывается по ширине 400: масштаб 2.7.
        val rect = cropRectFromFrame(CropFrame(60f, 600f, 260f, 810f), 400f, 1080, 1920)
        assertEquals(CropRect(162, 1620, 400, 300), rect)
        assertEquals(1920, rect.y + rect.height)
    }

    @Test
    fun `crop is capped by the long side`() {
        // Снимок 3200 × 1800, рамка на весь показ: вырез не больше 1280 по длинной стороне.
        val rect = cropRectFromFrame(CropFrame(0f, 0f, 800f, 600f), 800f, 3200, 1800)
        assertEquals(CropRect(0, 0, 1280, 960), rect)
    }

    @Test
    fun `small shot is not enlarged`() {
        val rect = cropRectFromFrame(CropFrame(0f, 0f, 300f, 225f), 300f, 600, 450)
        assertEquals(CropRect(0, 0, 600, 450), rect)
    }

    @Test
    fun `frame fully outside the shot gives an empty crop`() {
        val rect = cropRectFromFrame(CropFrame(410f, 10f, 510f, 85f), 400f, 1600, 900)
        assertEquals(CropRect(0, 0, 0, 0), rect)
    }

    @Test
    fun `degenerate frame gives an empty crop`() {
        assertEquals(CropRect(0, 0, 0, 0), cropRectFromFrame(CropFrame(100f, 100f, 100f, 150f), 400f, 1600, 900))
        assertEquals(CropRect(0, 0, 0, 0), cropRectFromFrame(CropFrame(100f, 100f, 200f, 100f), 400f, 1600, 900))
    }

    @Test
    fun `zero display size gives an empty crop`() {
        assertEquals(CropRect(0, 0, 0, 0), cropRectFromFrame(CropFrame(0f, 0f, 10f, 10f), 0f, 1600, 900))
    }

    @Test
    fun `every crop keeps the proportion and the cap`() {
        val cases = listOf(
            Triple(CropFrame(100f, 100f, 300f, 250f), 400f, Pair(1600, 900)),
            Triple(CropFrame(0f, 0f, 200f, 150f), 400f, Pair(1600, 900)),
            Triple(CropFrame(60f, 600f, 260f, 810f), 400f, Pair(1080, 1920)),
            Triple(CropFrame(0f, 0f, 600f, 450f), 600f, Pair(2400, 3200)),
            Triple(CropFrame(300f, 100f, 500f, 250f), 600f, Pair(2400, 3200)),
        )
        for ((frame, display, source) in cases) {
            val rect = cropRectFromFrame(frame, display, source.first, source.second)
            if (rect.width == 0) continue
            assertEquals("ширина кратна 4", 0, rect.width % PHOTO_ASPECT_W)
            assertEquals("высота кратна 3", 0, rect.height % PHOTO_ASPECT_H)
            assertEquals("пропорция 4:3", rect.width * PHOTO_ASPECT_H, rect.height * PHOTO_ASPECT_W)
            assertTrue("длинная сторона в пределе", rect.width <= PHOTO_MAX_LONG_SIDE)
            assertTrue("вырез внутри снимка по ширине", rect.x + rect.width <= source.first)
            assertTrue("вырез внутри снимка по высоте", rect.y + rect.height <= source.second)
        }
    }
}
