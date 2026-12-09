package com.gymtracker.importer

import com.gymtracker.data.BlockStatus
import com.gymtracker.data.ExerciseType
import com.gymtracker.data.MuscleRole
import com.gymtracker.export.ARCHIVE_PHOTOS_ROOT
import com.gymtracker.export.ARCHIVE_SCHEMA_VERSION
import com.gymtracker.export.ArchiveDto
import com.gymtracker.export.parseArchive
import java.io.File
import java.util.zip.ZipFile

/** Причина отказа импорта: сообщение показывается в диалоге ошибки. */
class ArchiveInvalidException(message: String) : Exception(message)

/** Архив повреждён или не является архивом приложения. */
internal const val BROKEN_MESSAGE = "Архив повреждён или не является архивом GymTracker."

/** В архиве нет файла фото, на который ссылаются данные. */
internal const val MISSING_PHOTO_MESSAGE = "Архив повреждён: в нём нет файла фото."

/** Архив создан версией приложения новее текущей. */
internal const val TOO_NEW_MESSAGE = "Архив создан более новой версией приложения."

/**
 * Проверка архива и его чтение до изменения данных: ZIP открывается,
 * `data.json` читается, версия формата не новее текущей (старые версии
 * читаются с дефолтами), значения перечислений распознаны, пути фото
 * безопасны и все файлы фото присутствуют в архиве. Чистая функция по
 * файлу — тестируется юнит-тестами. При отказе бросает
 * [ArchiveInvalidException] с сообщением для диалога; данные приложения
 * до проверки не меняются.
 */
fun readCheckedArchive(file: File): ArchiveDto {
    if (!file.isFile) throw ArchiveInvalidException(BROKEN_MESSAGE)
    val zip = try {
        ZipFile(file)
    } catch (e: Exception) {
        throw ArchiveInvalidException(BROKEN_MESSAGE)
    }
    zip.use { z ->
        val entry = z.getEntry("data.json") ?: throw ArchiveInvalidException(BROKEN_MESSAGE)
        val archive = try {
            parseArchive(z.getInputStream(entry).reader().readText())
        } catch (e: Exception) {
            throw ArchiveInvalidException(BROKEN_MESSAGE)
        }
        if (archive.schemaVersion > ARCHIVE_SCHEMA_VERSION) {
            throw ArchiveInvalidException(TOO_NEW_MESSAGE)
        }
        val data = archive.data
        val validTypes = ExerciseType.values().map { it.name }.toSet()
        val validRoles = MuscleRole.values().map { it.name }.toSet()
        val validStatuses = BlockStatus.values().map { it.name }.toSet()
        if (data.exercises.any { it.type !in validTypes } ||
            data.exerciseMuscles.any { it.role !in validRoles } ||
            data.sessionExercises.any { it.status !in validStatuses }
        ) {
            throw ArchiveInvalidException(BROKEN_MESSAGE)
        }
        val names = z.entries().asSequence().map { it.name }.toSet()
        val photos = data.exercises.mapNotNull { it.imagePath } + data.changePhotos.map { it.imagePath }
        for (path in photos) {
            if (!path.startsWith("$ARCHIVE_PHOTOS_ROOT/") || path.contains("..")) {
                throw ArchiveInvalidException(BROKEN_MESSAGE)
            }
            if (!names.contains(path)) throw ArchiveInvalidException(MISSING_PHOTO_MESSAGE)
        }
        return archive
    }
}