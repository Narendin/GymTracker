package com.gymtracker.data

import java.io.File

/** Строка пути фото в базе: id записи и текущий путь файла. */
data class PhotoPathRow(val id: Long, val imagePath: String)

/**
 * Результат обработки строки фото: новый путь (старый путь, если файл не
 * переносился) и признак повтора — файл перенести не удалось, перенос
 * повторяют при следующем запуске.
 */
data class PhotoMoveResult(val row: PhotoPathRow, val imagePath: String, val retry: Boolean)

/**
 * Каталог фото приложения: папка приложения внутри внешнего DCIM — файлы
 * видны пользователю в файловом менеджере и отнесены к камерным снимкам.
 * Если внешний том недоступен (`getExternalFilesDir` вернул null), каталог
 * остаётся приватным. Разрешение на хранилище не нужно: это папка приложения
 * в его собственной внешней папке.
 */
fun resolvePhotosDir(externalDcim: File?, fallback: File): File =
    if (externalDcim != null) File(externalDcim, "GymTracker") else fallback

/** Подпапка фото упражнений: снимки карточки и формы упражнения. */
fun exercisesDir(photosDir: File): File = File(photosDir, "Exercises")

/** Подпапка фото изменений: снимки групп раздела «Изменения». */
fun changesDir(photosDir: File): File = File(photosDir, "Changes")

/**
 * Перенос файлов фото из старого каталога в новый; при переносе сохраняется
 * имя исходного файла. Чистая функция: файлы переезжают, строка базы остаётся
 * со старым путём, пока перенос не удался.
 *
 * - Файл на месте — перенесён, результат даёт новый путь.
 * - Файла нет — переносить нечего, строка сохраняет старый путь (фото
 *   удалено вне приложения или уже перенесено при падении между переносом
 *   и записью в базу).
 * - Файл уже в новом каталоге — ничего не делается, путь сохраняется.
 * - Файл перенести не удалось — старый путь и повтор переноса.
 */
fun movePhotoFiles(rows: List<PhotoPathRow>, from: File, to: File): List<PhotoMoveResult> =
    rows.map { row ->
        val source = File(row.imagePath)
        val target = File(to, source.name)
        when {
            source.parentFile == to -> PhotoMoveResult(row, row.imagePath, retry = false)
            !source.exists() && target.exists() ->
                // Падение между переносом и записью в базу: файл уже на месте.
                PhotoMoveResult(row, target.absolutePath, retry = false)
            !source.exists() ->
                // Файла нет: строка сохраняет старый путь, перенос не повторяют.
                PhotoMoveResult(row, row.imagePath, retry = false)
            else -> {
                // Остаток неудачной попытки убирается перед переносом.
                if (target.exists()) target.delete()
                if (moveFile(source, target)) {
                    PhotoMoveResult(row, target.absolutePath, retry = false)
                } else {
                    PhotoMoveResult(row, row.imagePath, retry = true)
                }
            }
        }
    }

/** Перенос файла: переименование, а при неудаче (разные файловые системы) — копия и удаление оригинала. */
private fun moveFile(source: File, target: File): Boolean {
    if (source.renameTo(target)) return true
    return runCatching {
        target.parentFile?.mkdirs()
        source.copyTo(target, overwrite = false)
        source.delete()
    }.isSuccess
}

/**
 * Перенос старых фото в каталог DCIM при первом запуске после обновления:
 * файлы переезжают, пути в `exercise.imagePath` и `change_photo.imagePath`
 * обновляются; фото упражнений переезжают в подпапку [exercisesDir], фото
 * изменений — в подпапку [changesDir]. Флаг выполненного переноса живёт в
 * настройках; если был файл, перенести который не удалось, флаг не ставится —
 * перенос повторяется при следующем запуске, пока не перенесён. Схема базы не
 * меняется: пути — значения.
 */
class PhotoMigrator(
    private val oldDir: File,
    private val newDir: File,
    private val isDone: () -> Boolean,
    private val markDone: () -> Unit,
    private val exerciseRows: suspend () -> List<PhotoPathRow>,
    private val changeRows: suspend () -> List<PhotoPathRow>,
    private val updateExercisePath: suspend (Long, String) -> Unit,
    private val updateChangePath: suspend (Long, String) -> Unit,
) {
    suspend fun migrateIfNeeded() {
        if (isDone()) return
        if (oldDir.absolutePath == newDir.absolutePath) {
            // Внешний том недоступен: каталог фото приватный, переносить нечего.
            markDone()
            return
        }
        var retryNeeded = false
        for (result in movePhotoFiles(exerciseRows(), oldDir, exercisesDir(newDir))) {
            if (result.imagePath != result.row.imagePath) {
                updateExercisePath(result.row.id, result.imagePath)
            }
            retryNeeded = retryNeeded || result.retry
        }
        for (result in movePhotoFiles(changeRows(), oldDir, changesDir(newDir))) {
            if (result.imagePath != result.row.imagePath) {
                updateChangePath(result.row.id, result.imagePath)
            }
            retryNeeded = retryNeeded || result.retry
        }
        if (!retryNeeded) markDone()
    }
}