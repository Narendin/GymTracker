package com.gymtracker.crop

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymtracker.data.GymRepository
import com.gymtracker.util.CropFrame
import com.gymtracker.util.PHOTO_ASPECT_H
import com.gymtracker.util.PHOTO_ASPECT_W
import com.gymtracker.util.cropRectFromFrame
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Состояние кадрирования: снимок ждёт рамки, рамка правится, вырез сохраняется. */
enum class CropPhase { LOADING, EDIT, SAVING, SAVED, FAILED }

/** Угол, за который тянут рамку; противоположный угол остаётся на месте. */
enum class CropCorner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

/**
 * Рамка хранится долями показа (0..1 по обеим сторонам): доли не зависят от
 * размера окна, поэтому поворот экрана и смена показа рамку не ломают.
 */
data class CropUiState(
    val sourcePath: String? = null,
    val rotatedWidth: Int = 0,
    val rotatedHeight: Int = 0,
    val frame: CropFrame = CropFrame(0f, 0f, 1f, 1f),
    val phase: CropPhase = CropPhase.LOADING,
    val savedPath: String? = null,
    /** Причина сбоя по-русски: снимок не расшифровывается или не найден. */
    val failure: String? = null,
)

/** Меньшая сторона рамки в долях показа: совсем маленький вырез не делается. */
const val MIN_FRAME_FRACTION = 0.12f

/** Доля показа, которую рамка по умолчанию занимает по меньшей стороне допуска. */
const val DEFAULT_FRAME_FRACTION = 0.75f

val CropFrame.frameWidth: Float get() = right - left
val CropFrame.frameHeight: Float get() = bottom - top

/**
 * Отношение ширины рамки к высоте в долях показа, дающее пропорцию 4:3 в
 * пикселях: доли стороны пересчитываются через пропорцию сторон показа
 * (ширина рамки = отношение * высота рамки).
 */
fun frameRatioFrac(boxAspect: Float): Float =
    PHOTO_ASPECT_W.toFloat() / (PHOTO_ASPECT_H.toFloat() * boxAspect)

/**
 * Рамка по умолчанию: 4:3 по центру снимка, по меньшей стороне допуска —
 * 75 % показа, чтобы вокруг снимка оставались видимые края и рамку можно было
 * увеличить и двигать.
 */
fun defaultFrame(boxAspect: Float): CropFrame {
    if (boxAspect <= 0f) {
        return CropFrame(0f, 0f, 0f, 0f)
    }
    val ratio = frameRatioFrac(boxAspect)
    val height = minOf(1f, 1f / ratio) * DEFAULT_FRAME_FRACTION
    val width = ratio * height
    val left = (1f - width) / 2f
    val top = (1f - height) / 2f
    return CropFrame(left, top, left + width, top + height)
}

/** Перемещение рамки; она не выходит за пределы показа. */
fun moveFrame(frame: CropFrame, dx: Float, dy: Float): CropFrame {
    val width = frame.frameWidth
    val height = frame.frameHeight
    val left = (frame.left + dx).coerceIn(0f, 1f - width)
    val top = (frame.top + dy).coerceIn(0f, 1f - height)
    return CropFrame(left, top, left + width, top + height)
}

/**
 * Рамка растягивается за угол: тянутый угол идёт за пальцем, противоположный
 * угол закреплён, сторона ограничивается краями показа в направлении тяги,
 * пропорция 4:3 сохраняется по меньшей стороне допуска.
 */
fun resizeFrame(
    frame: CropFrame,
    corner: CropCorner,
    pointerX: Float,
    pointerY: Float,
    boxAspect: Float,
): CropFrame {
    if (boxAspect <= 0f) {
        return frame
    }
    val ratio = frameRatioFrac(boxAspect)
    val px = pointerX.coerceIn(0f, 1f)
    val py = pointerY.coerceIn(0f, 1f)
    val fixedX = if (corner == CropCorner.TOP_LEFT || corner == CropCorner.BOTTOM_LEFT) frame.right else frame.left
    val fixedY = if (corner == CropCorner.TOP_LEFT || corner == CropCorner.TOP_RIGHT) frame.bottom else frame.top
    // Место для рамки в направлении тяги: от закреплённого угла до края показа
    // по стороне, куда тянут указатель.
    val maxW = if (px < fixedX) fixedX else 1f - fixedX
    val maxH = if (py < fixedY) fixedY else 1f - fixedY
    var height = minOf(
        abs(px - fixedX).coerceAtLeast(MIN_FRAME_FRACTION) / ratio,
        abs(py - fixedY).coerceAtLeast(MIN_FRAME_FRACTION),
        maxH,
        1f / ratio,
    )
    var width = ratio * height
    if (width > maxW) {
        width = maxW
        height = width / ratio
    }
    val left = if (px < fixedX) fixedX - width else fixedX
    val top = if (py < fixedY) fixedY - height else fixedY
    return CropFrame(left, top, left + width, top + height)
}

/**
 * Щипок: рамка масштабируется вокруг центра, пропорция 4:3 сохраняется,
 * размеры и положение ограничиваются показом.
 */
fun zoomFrame(frame: CropFrame, factor: Float, boxAspect: Float): CropFrame {
    if (boxAspect <= 0f || factor <= 0f) {
        return frame
    }
    val ratio = frameRatioFrac(boxAspect)
    // Ширина рамки не больше показа и не больше ratio (иначе высота выйдет за 1):
    // на вертикальном снимке ratio больше 1, верхняя граница ширины — 1.
    val maxW = minOf(1f, ratio)
    val width = (frame.frameWidth * factor).coerceIn(ratio * MIN_FRAME_FRACTION, maxW)
    val height = width / ratio
    val centerX = (frame.left + frame.right) / 2f
    val centerY = (frame.top + frame.bottom) / 2f
    val left = (centerX - width / 2f).coerceIn(0f, 1f - width)
    val top = (centerY - height / 2f).coerceIn(0f, 1f - height)
    return CropFrame(left, top, left + width, top + height)
}

/**
 * Экран кадрирования (C3e): рамка 4:3 поверх снимка, перемещение, растягивание
 * за угол и щипок; галочка вырезает прямоугольник и сохраняет его в каталог
 * фото приложения, крестик отбрасывает снимок.
 *
 * Рамка задаётся долями показа, показ всегда в пропорции снимка, поэтому доли
 * рамки равны долям снимка; вырез считается по пикселям повёрнутого по EXIF
 * снимка, целевой размер файла ограничивается при сохранении.
 */
class CropViewModel(private val repo: GymRepository) : ViewModel() {

    private val state = MutableStateFlow(CropUiState())
    val cropState: StateFlow<CropUiState> = state

    private var degrees = 0
    private var boxWidthPx = 0
    private var boxHeightPx = 0

    // Корутина расшифровки снимка: отменяется при выходе, чтобы её состояние
    // не попало в следующий заход на кадрирование с уже удалённым файлом.
    private var openJob: Job? = null

    /** Открытие снимка: размер после поворота по EXIF и рамка по умолчанию. */
    fun open(sourcePath: String) {
        openJob = viewModelScope.launch(Dispatchers.IO) {
            val source = File(sourcePath)
            if (!source.exists()) {
                state.value = CropUiState(sourcePath = sourcePath, phase = CropPhase.FAILED, failure = "Снимок не найден")
                return@launch
            }
            degrees = try {
                exifDegreesOf(source)
            } catch (e: java.io.IOException) {
                // Файл без разметки EXIF: кадрирование показывает отказ, снимок остаётся до выхода.
                0
            }
            val (width, height) = rotatedSizeOf(source, degrees)
            // Расшифровка блокирующая: отмена до неё не доходит, проверка после неё
            // не даёт завершившейся корутине записать состояние уже снятого экрана.
            coroutineContext.ensureActive()
            if (width <= 0 || height <= 0) {
                state.value = CropUiState(sourcePath = sourcePath, phase = CropPhase.FAILED, failure = "Снимок не расшифровывается")
                return@launch
            }
            state.value = CropUiState(
                sourcePath = sourcePath,
                rotatedWidth = width,
                rotatedHeight = height,
                frame = defaultFrame(width.toFloat() / height.toFloat()),
                phase = CropPhase.EDIT,
            )
        }
    }

    /** Размер окна показа снимка пикселями: нужен для перевода доли рамки в пиксели выреза. */
    fun boxSize(widthPx: Int, heightPx: Int) {
        boxWidthPx = widthPx
        boxHeightPx = heightPx
    }

    fun move(dx: Float, dy: Float) {
        val current = state.value
        if (current.phase != CropPhase.EDIT) {
            return
        }
        state.value = current.copy(frame = moveFrame(current.frame, dx, dy))
    }

    fun resize(corner: CropCorner, pointerX: Float, pointerY: Float) {
        val current = state.value
        if (current.phase != CropPhase.EDIT) {
            return
        }
        state.value = current.copy(frame = resizeFrame(current.frame, corner, pointerX, pointerY, aspectOf(current)))
    }

    fun zoom(factor: Float) {
        val current = state.value
        if (current.phase != CropPhase.EDIT) {
            return
        }
        state.value = current.copy(frame = zoomFrame(current.frame, factor, aspectOf(current)))
    }

    /** Галочка: вырез считается, сохраняется в каталог фото, снимок удаляется. */
    fun confirm() {
        val current = state.value
        if (current.phase != CropPhase.EDIT || current.sourcePath == null || boxWidthPx <= 0) {
            return
        }
        state.value = current.copy(phase = CropPhase.SAVING)
        viewModelScope.launch(Dispatchers.IO) {
            val framePx = CropFrame(
                current.frame.left * boxWidthPx,
                current.frame.top * boxHeightPx,
                current.frame.right * boxWidthPx,
                current.frame.bottom * boxHeightPx,
            )
            val rect = cropRectFromFrame(framePx, boxWidthPx.toFloat(), current.rotatedWidth, current.rotatedHeight)
            if (rect.width <= 0) {
                // Рамка меньше целой единицы 4:3: выреза нет, причина показывается на экране.
                state.value = state.value.copy(phase = CropPhase.FAILED, failure = "Вырез слишком мал")
                return@launch
            }
            val source = File(current.sourcePath)
            val outcome = repo.cropPhoto(source, rect, current.rotatedWidth, current.rotatedHeight, degrees)
            when (outcome) {
                is CropOutcome.Saved -> {
                    source.delete()
                    state.value = state.value.copy(phase = CropPhase.SAVED, savedPath = outcome.path)
                }
                CropOutcome.DecodeFailed ->
                    state.value = state.value.copy(phase = CropPhase.FAILED, failure = "Снимок не расшифровывается")
                CropOutcome.TooSmall ->
                    state.value = state.value.copy(phase = CropPhase.FAILED, failure = "Вырез слишком мал")
                CropOutcome.WriteFailed ->
                    state.value = state.value.copy(phase = CropPhase.FAILED, failure = "Вырез не записан")
            }
        }
    }

    /** Сохранённый путь передан вызывающему экрану: состояние кадрирования сбрасывается. */
    fun consumeSaved() {
        state.value = CropUiState()
    }

    /** Вырез уже сохранён и ещё не передан экрану: путь забирается и состояние
     * сбрасывается — выход с экрана во время сохранения передаёт вырез в форму. */
    fun takeSaved(): String? {
        val path = state.value.savedPath
        if (path != null) {
            state.value = CropUiState()
        }
        return path
    }

    /** Выход с экрана кадрирования: временный снимок отбрасывается по пути из стека,
     * состояние сбрасывается — следующий заход начинается с чистого состояния. */
    fun cancelSource(sourcePath: String) {
        openJob?.cancel()
        openJob = null
        File(sourcePath).delete()
        degrees = 0
        boxWidthPx = 0
        boxHeightPx = 0
        state.value = CropUiState()
    }

    /** Сохранение идёт: выход с экрана блокируется, иначе снимок удаляется посреди расшифровки. */
    fun isSaving(): Boolean = state.value.phase == CropPhase.SAVING

    private fun aspectOf(current: CropUiState): Float =
        if (current.rotatedHeight > 0) current.rotatedWidth.toFloat() / current.rotatedHeight.toFloat() else 0f
}
