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

    /** Снимок на экране: превью заменено снимком. */
    SHOT,

    /** Снимок подтверждён: файл передан вызывающему экрану. */
    CONFIRMED,
}

/** Событие экрана камеры. */
enum class CameraEvent {
    /** Экран открылся снова: предыдущая съёмка забыта, начинается новая сессия. */
    START_SESSION,
    REQUEST_PERMISSION,
    PERMISSION_GRANTED,
    PERMISSION_DENIED,
    CAPTURE_SUCCEEDED,
    CAPTURE_FAILED,
    RETAKE,
    CONFIRM,
}

/** Состояние экрана камеры: фаза и путь снятого файла. */
data class CameraUiState(
    val phase: CameraPhase = CameraPhase.NO_PERMISSION,
    val shotPath: String? = null,
)

/**
 * Переходы состояний съёмки — чистая функция.
 *
 * - открытие экрана начинает новую сессию: подтверждённый снимок прошлой
 *   сессии не показывается, экран возвращается к превью;
 * - отказ в разрешении не открывает превью: экран остаётся без превью;
 * - снимок появляется только из превью, неудачная съёмка оставляет превью;
 * - «Переснять» возвращает превью и снимок сбрасывается, он не сохраняется;
 * - «Подтвердить» переводит экран в подтверждённое состояние, из него нет
 *   выхода: повторный тап по галочке состояние не меняет, файл отдаётся один раз.
 */
fun nextCameraState(state: CameraUiState, event: CameraEvent, shotFile: File? = null): CameraUiState =
    when {
        event == CameraEvent.START_SESSION -> CameraUiState()
        state.phase == CameraPhase.CONFIRMED -> state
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
        state.phase == CameraPhase.PREVIEW -> when (event) {
            CameraEvent.CAPTURE_SUCCEEDED ->
                state.copy(phase = CameraPhase.SHOT, shotPath = shotFile?.absolutePath)
            CameraEvent.PERMISSION_DENIED -> state.copy(phase = CameraPhase.NO_PERMISSION)
            else -> state
        }
        else -> when (event) {
            CameraEvent.RETAKE -> state.copy(phase = CameraPhase.PREVIEW, shotPath = null)
            CameraEvent.CONFIRM -> state.copy(phase = CameraPhase.CONFIRMED)
            else -> state
        }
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

    /** Снять кадр: из превью; снимок показывается, неудача оставляет превью. */
    fun capture() {
        if (state.value.phase != CameraPhase.PREVIEW) return
        captureJob = viewModelScope.launch {
            val file = engine.capture()
            apply(
                if (file != null) CameraEvent.CAPTURE_SUCCEEDED else CameraEvent.CAPTURE_FAILED,
                file,
            )
        }
    }

    /** Крестик: превью, предыдущий снимок отбрасывается. */
    fun retake() = apply(CameraEvent.RETAKE)

    /**
     * Галочка: подтвердить снимок и отдать файл вызывающему экрану. Файл
     * отдаётся один раз — повторный тап по галочке даёт null.
     */
    fun confirm(): File? {
        val current = state.value
        if (current.phase != CameraPhase.SHOT || current.shotPath == null) return null
        apply(CameraEvent.CONFIRM)
        return File(current.shotPath)
    }

    private fun apply(event: CameraEvent, shotFile: File? = null) {
        state.value = nextCameraState(state.value, event, shotFile)
    }

    override fun onCleared() {
        engine.release()
    }
}
