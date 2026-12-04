package com.gymtracker.camera

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Проверка переходов состояния съёмки: отказ в разрешении не открывает превью,
 * выдача разрешения открывает превью, отзыв разрешения в превью возвращает к
 * диалогу доступа, повторное открытие экрана начинает чистую сессию.
 *
 * Снятый файл на экране камеры не показывается: после съёмки открывается экран
 * кадрирования, поэтому состояние съёмки здесь не хранится — экран живёт только
 * состоянием доступа и превью.
 */
class CameraStateTest {

    @Test
    fun `denial does not open preview`() {
        // Отказ пришёл до запроса и сразу после него: превью не открывается.
        assertEquals(CameraPhase.NO_PERMISSION, nextCameraState(CameraUiState(), CameraEvent.PERMISSION_DENIED).phase)
        val requested = nextCameraState(CameraUiState(), CameraEvent.REQUEST_PERMISSION)
        assertEquals(CameraPhase.REQUESTED, requested.phase)
        val denied = nextCameraState(requested, CameraEvent.PERMISSION_DENIED)
        assertEquals(CameraPhase.NO_PERMISSION, denied.phase)
        // Экран снова запрашивает доступ: запрос уходит, превью не открывается.
        assertEquals(CameraPhase.REQUESTED, nextCameraState(denied, CameraEvent.REQUEST_PERMISSION).phase)
    }

    @Test
    fun `grant opens preview`() {
        val requested = nextCameraState(CameraUiState(), CameraEvent.REQUEST_PERMISSION)
        val granted = nextCameraState(requested, CameraEvent.PERMISSION_GRANTED)
        assertEquals(CameraPhase.PREVIEW, granted.phase)
        // Превью остаётся превью: лишних событий состояния съёмки у экрана нет.
        assertEquals(CameraPhase.PREVIEW, nextCameraState(granted, CameraEvent.PERMISSION_GRANTED).phase)
    }

    @Test
    fun `revocation in preview returns to access dialog`() {
        val preview = nextCameraState(CameraUiState(CameraPhase.PREVIEW), CameraEvent.PERMISSION_GRANTED)
        assertEquals(
            CameraPhase.NO_PERMISSION,
            nextCameraState(preview, CameraEvent.PERMISSION_DENIED).phase,
        )
    }

    @Test
    fun `opening the screen starts a clean session`() {
        // Экран открылся второй раз после съёмки: состояние сбрасывается,
        // превью откроется только после проверки разрешения.
        val fresh = nextCameraState(CameraUiState(CameraPhase.PREVIEW), CameraEvent.START_SESSION)
        assertEquals(CameraPhase.NO_PERMISSION, fresh.phase)
        assertEquals(CameraPhase.PREVIEW, nextCameraState(fresh, CameraEvent.PERMISSION_GRANTED).phase)
    }
}
