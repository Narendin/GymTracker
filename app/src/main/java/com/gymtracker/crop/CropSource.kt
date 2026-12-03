package com.gymtracker.crop

import android.graphics.BitmapFactory
import java.io.File

/**
 * Поворот, который задаёт EXIF снимка. CameraX пишет снимок вертикально и
 * кладёт ориентацию в EXIF: расшифровка без поворота даёт перевёрнутый кадр,
 * показ и кадрирование идут по повёрнутому снимку.
 */
fun exifDegreesOf(source: File): Int =
    when (android.media.ExifInterface(source.path)
        .getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)) {
        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90
        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180
        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270
        else -> 0
    }

/**
 * Размер снимка после поворота по EXIF: ширина и высота в пикселях. При
 * повороте на 90 и 270 градусов стороны меняются местами.
 */
fun rotatedSizeOf(source: File, degrees: Int): Pair<Int, Int> {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(source.path, bounds)
    val width = bounds.outWidth
    val height = bounds.outHeight
    return if (degrees == 90 || degrees == 270) height to width else width to height
}
