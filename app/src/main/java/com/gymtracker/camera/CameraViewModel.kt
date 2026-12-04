package com.gymtracker.camera

import android.content.Context
import android.view.View
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.LifecycleOwner
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Фаза экрана камеры. */
enum class CameraPhase {
    /** Разрешения нет: превью не открывается. */
    NO_PERMISSION,

    /** Запрос доступа отправлен, ждём ответ. */
    REQUESTED,

    /** Превью задней камеры. */
    PREVIEW,
}

/** Событие экрана камеры. */
enum class CameraEvent {
    /** Экран открылся снова: снимок прошлой съёмки забыт, начинается новая сессия. */
    START_SESSION,
    REQUEST_PERMISSION,
    PERMISSION_GRANTED,
    PERMISSION_DENIED,
}

/** Состояние экрана камеры: только фаза доступа и превью. */
data class CameraUiState(
    val phase: CameraPhase = CameraPhase.NO_PERMISSION,
)

/**
 * Переходы состояний съёмки — чистая функция.
 *
 * - открытие экрана начинает новую сессию: состояние прошлого открытия не показывается;
 * - отказ в разрешении не открывает превью: экран остаётся без превью;
 * - снимок с камеры не показывается на этом экране: после съёмки открывается
 *   экран кадрирования, и человек отбрасывает снимок там;
 * - этот экран живёт только превью: съёмка и её результат из экрана ведут наружу.
 */
fun nextCameraState(state: CameraUiState, event: CameraEvent): CameraUiState =
    when {
        event == CameraEvent.START_SESSION -> CameraUiState()
        state.phase == CameraPhase.NO_PERMISSION -> when (event) {
            CameraEvent.REQUEST_PERMISSION -> state.copy(phase = CameraPhase.REQUESTED)
            CameraEvent.PERMISSION_GRANTED -> state.copy(phase = CameraPhase.PREVIEW)
            else -> state
        }
        state.phase == CameraPhase.REQUESTED -> when (event) {
            CameraEvent.PERMISSION_GRANTED -> state.copy(phase = CameraPhase.PREVIEW)
            CameraEvent.PERMISSION_DENIED -> state.copy(phase = CameraPhase.NO_PERMISSION)
            else -> state
        }
        // Разрешение отозвали, пока человек в превью: экран возвращается к диалогу доступа.
        state.phase == CameraPhase.PREVIEW -> when (event) {
            CameraEvent.PERMISSION_DENIED -> state.copy(phase = CameraPhase.NO_PERMISSION)
            else -> state
        }
        else -> state
    }

/**
 * ViewModel экрана камеры. Состояние разрешения и съёмка живут здесь, экран
 * обращается только к движку съёмки [CaptureEngine].
 */
class CameraViewModel(private val engine: CaptureEngine) : ViewModel() {

    private val state = MutableStateFlow(CameraUiState())

    // Съёмка идёт в отдельном job: при выходе из экрана и при новой сессии он
    // отменяется, иначе снимок прошлой сессии мог бы прийти в новую.
    private var captureJob: Job? = null

    val cameraState: StateFlow<CameraUiState> = state

    /** Превью: вид движка, экран вставляет его в Compose. */
    fun preview(context: Context, owner: LifecycleOwner): View = engine.preview(context, owner)

    /** Отпустить камеру: выход из экрана камеры. Незавершённую съёмку отменяем. */
    fun releaseCamera() {
        captureJob?.cancel()
        captureJob = null
        engine.release()
    }

    /** Открытие экрана: состояние прошлой съёмки забывается, снимок не показывается. */
    fun startSession() {
        captureJob?.cancel()
        captureJob = null
        apply(CameraEvent.START_SESSION)
    }

    fun requestPermission() = apply(CameraEvent.REQUEST_PERMISSION)

    fun onPermissionResult(granted: Boolean) =
        apply(if (granted) CameraEvent.PERMISSION_GRANTED else CameraEvent.PERMISSION_DENIED)

    /** Снять кадр: из превью; снятый файл передаётся наружу, экран остаётся превью. */
    fun capture(onCaptured: (File) -> Unit) {
        if (state.value.phase != CameraPhase.PREVIEW) return
        captureJob = viewModelScope.launch {
            val file = engine.capture()
            if (file != null) onCaptured(file)
        }
    }

    private fun apply(event: CameraEvent) {
        state.value = nextCameraState(state.value, event)
    }

    override fun onCleared() {
        engine.release()
    }
}
