package com.gymtracker.camera

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Проверка переходов состояния съёмки: повторное открытие экрана начинает чистую
 * сессию, отказ в разрешении не открывает превью, снимок появляется только из
 * превью, пересъёмка сбрасывает снимок, подтверждение переводит экран в конечное
 * состояние и из него нет выхода — файл отдаётся один раз.
 */
class CameraStateTest {

    private val shot = File("shot.jpg")

    @Test
    fun `denial does not open preview`() {
        // Отказ пришёл до запроса и сразу после него: превью не открывается.
        assertEquals(CameraPhase.NO_PERMISSION, nextCameraState(CameraUiState(), CameraEvent.PERMISSION_DENIED).phase)
        val requested = nextCameraState(CameraUiState(), CameraEvent.REQUEST_PERMISSION)
        assertEquals(CameraPhase.REQUESTED, requested.phase)
        val denied = nextCameraState(requested, CameraEvent.PERMISSION_DENIED)
        assertEquals(CameraPhase.NO_PERMISSION, denied.phase)
        assertNull(denied.shotPath)
        // Съёмка без разрешения невозможна.
        assertEquals(CameraPhase.NO_PERMISSION, nextCameraState(denied, CameraEvent.CAPTURE_SUCCEEDED, shot).phase)
    }

    @Test
    fun `grant opens preview`() {
        val requested = nextCameraState(CameraUiState(), CameraEvent.REQUEST_PERMISSION)
        val granted = nextCameraState(requested, CameraEvent.PERMISSION_GRANTED)
        assertEquals(CameraPhase.PREVIEW, granted.phase)
        // Разрешение отозвали, пока человек в превью: экран возвращается к диалогу доступа.
        assertEquals(
            CameraPhase.NO_PERMISSION,
            nextCameraState(granted, CameraEvent.PERMISSION_DENIED).phase,
        )
    }

    @Test
    fun `capture shows the shot and failure keeps preview`() {
        val captured = nextCameraState(CameraUiState(CameraPhase.PREVIEW), CameraEvent.CAPTURE_SUCCEEDED, shot)
        assertEquals(CameraPhase.SHOT, captured.phase)
        assertEquals(shot.absolutePath, captured.shotPath)
        val failed = nextCameraState(CameraUiState(CameraPhase.PREVIEW), CameraEvent.CAPTURE_FAILED)
        assertEquals(CameraPhase.PREVIEW, failed.phase)
        assertNull(failed.shotPath)
    }

    @Test
    fun `retake clears the shot`() {
        val captured = nextCameraState(CameraUiState(CameraPhase.PREVIEW), CameraEvent.CAPTURE_SUCCEEDED, shot)
        val retaken = nextCameraState(captured, CameraEvent.RETAKE)
        // Превью, снимок отброшен: он не передаётся вызывающему экрану.
        assertEquals(CameraPhase.PREVIEW, retaken.phase)
        assertNull(retaken.shotPath)
    }

    @Test
    fun `confirm is terminal`() {
        val captured = nextCameraState(CameraUiState(CameraPhase.PREVIEW), CameraEvent.CAPTURE_SUCCEEDED, shot)
        val confirmed = nextCameraState(captured, CameraEvent.CONFIRM)
        assertEquals(CameraPhase.CONFIRMED, confirmed.phase)
        // Подтверждённый снимок не переснимается и не подтверждается повторно:
        // второй тап по галочке состояние не меняет, файл передаётся один раз.
        assertEquals(confirmed, nextCameraState(confirmed, CameraEvent.CONFIRM))
        assertEquals(confirmed, nextCameraState(confirmed, CameraEvent.RETAKE))
        assertEquals(confirmed, nextCameraState(confirmed, CameraEvent.CAPTURE_SUCCEEDED, shot))
    }

    @Test
    fun `opening the screen starts a clean session`() {
        val captured = nextCameraState(CameraUiState(CameraPhase.PREVIEW), CameraEvent.CAPTURE_SUCCEEDED, shot)
        val confirmed = nextCameraState(captured, CameraEvent.CONFIRM)
        // Экран открылся второй раз: подтверждённый снимок прошлой сессии забыт,
        // состояние сбрасывается, превью откроется после проверки разрешения.
        val fresh = nextCameraState(confirmed, CameraEvent.START_SESSION)
        assertEquals(CameraPhase.NO_PERMISSION, fresh.phase)
        assertNull(fresh.shotPath)
        assertEquals(CameraPhase.PREVIEW, nextCameraState(fresh, CameraEvent.PERMISSION_GRANTED).phase)
        // Новая сессия снимает: снимок появляется из превью.
        val again = nextCameraState(CameraUiState(CameraPhase.PREVIEW), CameraEvent.CAPTURE_SUCCEEDED, shot)
        assertEquals(CameraPhase.SHOT, again.phase)
    }
}
