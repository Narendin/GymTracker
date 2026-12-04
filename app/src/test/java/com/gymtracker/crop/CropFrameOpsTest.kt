package com.gymtracker.crop

import com.gymtracker.util.CropFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Юнит-тесты чистых функций рамки кадрирования: рамка по умолчанию,
 * перемещение, растягивание за угол и щипок. Проверка идёт в долях показа,
 * пропорция 4:3 в долях задаётся отношением сторон показа (ratio).
 */
class CropFrameOpsTest {

    private fun closeEnough(a: Float, b: Float) = kotlin.math.abs(a - b) < 0.001f

    /** Рамка 4:3 в долях: ширина/высота = ratio показа, стороны внутри показа. */
    private fun assertProportion(frame: CropFrame, boxAspect: Float) {
        val ratio = 4f / (3f * boxAspect)
        assertTrue("ширина в долях вне показа", frame.left >= 0f && frame.right <= 1f)
        assertTrue("высота в долях вне показа", frame.top >= 0f && frame.bottom <= 1f)
        assertTrue(
            "пропорция 4:3 нарушена: ${(frame.frameWidth / frame.frameHeight) - ratio}",
            kotlin.math.abs(frame.frameWidth / frame.frameHeight - ratio) < 0.001f,
        )
    }

    @Test
    fun defaultFrameForLandscapeIs75ofHeightAnd8of9ofThat() {
        // Снимок 3:2 (показ 1.5): 4:3 упор по высоте, по ней берётся 75 % показа.
        val frame = defaultFrame(1.5f)
        assertEquals(0.75f, frame.frameHeight, 0.001f)
        assertEquals(0.75f * 8f / 9f, frame.frameWidth, 0.001f)
        assertEquals(1f / 6f, frame.left, 0.001f)
        assertEquals(1f - 1f / 6f, frame.right, 0.001f)
        assertProportion(frame, 1.5f)
    }

    @Test
    fun defaultFrameForPortraitIs75ofWidth() {
        // Снимок 9:16 (показ 0.5625): 4:3 упор по ширине, по ней 75 % показа.
        val frame = defaultFrame(9f / 16f)
        assertEquals(0.75f, frame.frameWidth, 0.001f)
        assertEquals(0.75f * 3f * 9f / 16f / 4f, frame.frameHeight, 0.001f)
        assertEquals(0.125f, frame.left, 0.001f)
        assertProportion(frame, 9f / 16f)
    }

    @Test
    fun moveShiftsFrameAndClampsToDisplay() {
        val frame = defaultFrame(1.5f)
        val moved = moveFrame(frame, 0.05f, -0.1f)
        assertEquals(frame.frameWidth, moved.frameWidth, 0.001f)
        assertEquals(frame.frameHeight, moved.frameHeight, 0.001f)
        assertEquals(frame.left + 0.05f, moved.left, 0.001f)
        // Рамка по умолчанию не заполняет показ по высоте: движение вверх свободно.
        assertEquals(frame.top - 0.1f, moved.top, 0.001f)
        // Толчок за левый край: рамка остаётся у края, размер тот же.
        val clamped = moveFrame(frame, -1f, 0f)
        assertEquals(0f, clamped.left, 0.001f)
        assertEquals(frame.frameWidth, clamped.frameWidth, 0.001f)
        assertProportion(clamped, 1.5f)
    }

    @Test
    fun resizeTopLeftPinsBottomRight() {
        val frame = defaultFrame(1.5f)
        val shrunk = resizeFrame(frame, CropCorner.TOP_LEFT, 0.3f, 0.5f, 1.5f)
        // Правый нижний угол стоит: правый край и нижний край не изменились.
        assertEquals(frame.right, shrunk.right, 0.001f)
        assertEquals(frame.bottom, shrunk.bottom, 0.001f)
        assertTrue("рамка не уменьшилась", shrunk.frameWidth < frame.frameWidth)
        assertProportion(shrunk, 1.5f)
    }

    @Test
    fun resizeBottomRightPinsTopLeft() {
        val frame = defaultFrame(1.5f)
        val shrunk = resizeFrame(frame, CropCorner.BOTTOM_RIGHT, 0.6f, 0.7f, 1.5f)
        assertEquals(frame.left, shrunk.left, 0.001f)
        assertEquals(frame.top, shrunk.top, 0.001f)
        assertTrue("рамка не уменьшилась", shrunk.frameHeight < frame.frameHeight)
        assertProportion(shrunk, 1.5f)
    }

    @Test
    fun resizeTowardPinnedEdgeKeepsFrameInsideDisplay() {
        // Тяга правого верхнего угла влево за левый край рамки: рамка остаётся
        // внутри показа, правый край прижат к закреплённому левому углу.
        val frame = defaultFrame(1.5f)
        val pulled = resizeFrame(frame, CropCorner.TOP_RIGHT, 0.02f, 0.5f, 1.5f)
        assertTrue("рамка вышла за левый край", pulled.left >= 0f)
        assertEquals(frame.left, pulled.right, 0.001f)
        assertProportion(pulled, 1.5f)
        // Тяга левого нижнего угла вниз за нижний край рамки.
        val pulledDown = resizeFrame(frame, CropCorner.BOTTOM_LEFT, 0.5f, 0.98f, 1.5f)
        assertTrue("рамка вышла за показ", pulledDown.bottom <= 1f && pulledDown.top >= 0f)
        assertProportion(pulledDown, 1.5f)
    }

    @Test
    fun zoomLandscapeScalesAroundCenter() {
        val frame = defaultFrame(1.5f)
        val zoomed = zoomFrame(frame, 0.5f, 1.5f)
        assertEquals(frame.frameWidth / 2f, zoomed.frameWidth, 0.001f)
        assertEquals(frame.frameHeight / 2f, zoomed.frameHeight, 0.001f)
        assertEquals((frame.left + frame.right) / 2f, (zoomed.left + zoomed.right) / 2f, 0.001f)
        assertProportion(zoomed, 1.5f)
    }

    @Test
    fun zoomPortraitStaysInsideDisplay() {
        val frame = defaultFrame(9f / 16f)
        // Щипок вверх до предела: рамка остаётся внутри показа и остаётся 4:3.
        val zoomed = zoomFrame(frame, 3f, 9f / 16f)
        assertTrue("рамка вышла за показ", zoomed.left >= 0f && zoomed.right <= 1f)
        assertTrue("рамка вышла за показ по высоте", zoomed.top >= 0f && zoomed.bottom <= 1f)
        assertProportion(zoomed, 9f / 16f)
        // Щипок вниз до предела: меньшая сторона не меньше минимума.
        val small = zoomFrame(frame, 0.01f, 9f / 16f)
        assertTrue("рамка меньше минимума", small.frameHeight >= MIN_FRAME_FRACTION - 0.001f)
        assertProportion(small, 9f / 16f)
    }

    @Test
    fun frameInvariantAfterEveryGesture() {
        val corners = listOf(
            CropCorner.TOP_LEFT, CropCorner.TOP_RIGHT, CropCorner.BOTTOM_LEFT, CropCorner.BOTTOM_RIGHT,
        )
        val pointers = listOf(
            Triple(0.4f, 0.6f, 0f), Triple(0.02f, 0.5f, 1f), Triple(0.9f, 0.98f, 2f),
        )
        for (aspect in listOf(1.5f, 0.5625f, 1.3333f)) {
            val base = defaultFrame(aspect)
            for (corner in corners) {
                for (pointer in pointers) {
                    val resized = resizeFrame(base, corner, pointer.first, pointer.second, aspect)
                    assertProportion(resized, aspect)
                    val moved = moveFrame(resized, 0.4f, -0.4f)
                    assertProportion(moved, aspect)
                    val zoomed = zoomFrame(moved, 2f, aspect)
                    assertProportion(zoomed, aspect)
                }
            }
        }
    }
}
