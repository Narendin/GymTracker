package com.gymtracker.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import java.io.File

/**
 * Шов записи выреза: автотест подставляет writer, который не записывает файл,
 * чтобы проверить состояние «вырез не записан» без сбоя диска.
 */
interface PhotoWriter {
    /** Записать [bitmap] в [target] как WebP; `false` — сжатие или запись не удались. */
    fun write(target: File, bitmap: Bitmap): Boolean
}

/** Запись WebP качество 90 в файл каталога фото. */
class FilePhotoWriter : PhotoWriter {
    override fun write(target: File, bitmap: Bitmap): Boolean =
        try {
            target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.WEBP, 90, it) }
        } catch (e: java.io.IOException) {
            false
        }
}

/**
 * Шов чтения выбранного из галереи файла: автотест подставляет читатель, который
 * не читает поток, чтобы проверить сообщение о сбое копирования.
 */
interface GalleryReader {
    /** Прочитать выбранный снимок целиком; бросает исключение, если поток не читается. */
    fun read(resolver: ContentResolver, uri: Uri): ByteArray
}

/** Чтение выбранного URI через ContentResolver. */
class ResolverGalleryReader : GalleryReader {
    override fun read(resolver: ContentResolver, uri: Uri): ByteArray =
        resolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Не открыт поток для $uri" }
            input.readBytes()
        }
}
