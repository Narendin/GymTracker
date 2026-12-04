package com.gymtracker.util

/**
 * Рамка кадрирования в координатах показа изображения (единицы показа),
 * левый верхний угол — начало отсчёта.
 */
data class CropFrame(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** Вырез в пикселях исходного изображения: x, y, ширина и высота. */
data class CropRect(val x: Int, val y: Int, val width: Int, val height: Int)

/** Пропорция показываемого фото: ширина больше высоты. */
const val PHOTO_ASPECT_W = 4
const val PHOTO_ASPECT_H = 3

/** Ограничение выреза по длинной стороне: показ идёт в миниатюре и фиксированном блоке. */
const val PHOTO_MAX_LONG_SIDE = 1280

/**
 * Перевод рамки кадрирования в прямоугольник выреза пикселями исходного
 * изображения. Изображение показывается целиком, показ масштабируется по
 * ширине, поэтому масштаб показа = ширина исходного / ширина показа.
 *
 * Рамка 4:3, её границы не выходят за изображение: координаты рамки
 * ограничиваются краями снимка, и после ограничения пропорция сохраняется —
 * пропорция 4:3 получается целыми «единицами» (ширина = 4u, высота = 3u),
 * где u берётся по меньшей из сторон ограниченной рамки. Размер выреза
 * ограничивается длинной стороной [maxLongSide], целые координаты.
 *
 * Пустая рамка (вырожденная, вне изображения) даёт пустой вырез.
 */
fun cropRectFromFrame(
    frame: CropFrame,
    displayWidth: Float,
    sourceWidth: Int,
    sourceHeight: Int,
    maxLongSide: Int = PHOTO_MAX_LONG_SIDE,
): CropRect {
    if (displayWidth <= 0f || sourceWidth <= 0 || sourceHeight <= 0) {
        return CropRect(0, 0, 0, 0)
    }
    val scale = sourceWidth / displayWidth
    val left = (frame.left * scale).coerceAtLeast(0f)
    val top = (frame.top * scale).coerceAtLeast(0f)
    val right = (frame.right * scale).coerceAtMost(sourceWidth.toFloat())
    val bottom = (frame.bottom * scale).coerceAtMost(sourceHeight.toFloat())
    if (right <= left || bottom <= top) {
        return CropRect(0, 0, 0, 0)
    }

    val boxWidth = right - left
    val boxHeight = bottom - top
    // Целая пропорция 4:3 внутри ограниченной рамки: единица берётся по
    // стороне, которая меньше допуска.
    val unit = minOf(boxWidth.toInt() / PHOTO_ASPECT_W, boxHeight.toInt() / PHOTO_ASPECT_H)
    if (unit <= 0) {
        return CropRect(0, 0, 0, 0)
    }
    val cappedUnit = minOf(unit, maxLongSide / PHOTO_ASPECT_W)
    val width = cappedUnit * PHOTO_ASPECT_W
    val height = cappedUnit * PHOTO_ASPECT_H

    // Вырез остаётся внутри снимка: начало сдвигается к краю, если рамка
    // упиралась в правый или нижний край.
    val x = left.toInt().coerceAtMost(sourceWidth - width).coerceAtLeast(0)
    val y = top.toInt().coerceAtMost(sourceHeight - height).coerceAtLeast(0)
    return CropRect(x, y, width, height)
}
