package com.gymtracker.importer

import androidx.room.withTransaction
import com.gymtracker.data.CatalogDao
import com.gymtracker.data.ChangeDao
import com.gymtracker.data.ChangeGroup
import com.gymtracker.data.ChangePhoto
import com.gymtracker.data.Exercise
import com.gymtracker.data.ExerciseMuscleLink
import com.gymtracker.data.ExerciseType
import com.gymtracker.data.GymDatabase
import com.gymtracker.data.Muscle
import com.gymtracker.data.MuscleArea
import com.gymtracker.data.MuscleRole
import com.gymtracker.data.BlockStatus
import com.gymtracker.data.SessionDao
import com.gymtracker.data.SetEntry
import com.gymtracker.data.TemplateDao
import com.gymtracker.data.WorkoutExercise
import com.gymtracker.data.WorkoutSession
import com.gymtracker.data.WorkoutTemplate
import com.gymtracker.data.WorkoutTemplateExercise
import com.gymtracker.export.ARCHIVE_PHOTOS_ROOT
import com.gymtracker.export.ArchiveDataDto
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

/**
 * Импорт архива: полная замена базы и копирование фото.
 *
 * Данные заменяются целиком: таблицы очищаются и заполняются из архива
 * в одной транзакции Room, id встают как в архиве. Фото записываются в
 * каталог фото приложения: перезаписываемый файл сначала откладывается в
 * копию в том же каталоге, при любом сбое копия возвращается, а созданные
 * файлы удаляются — базы и фото не остаются в промежуточном состоянии.
 */
class ArchiveImporter(
    private val db: GymDatabase,
    private val catalogDao: CatalogDao,
    private val sessionDao: SessionDao,
    private val templateDao: TemplateDao,
    private val changeDao: ChangeDao,
    private val photosDir: File,
    private val applyTheme: (String?) -> Unit,
) {

    /**
     * Применить архив: проверить, скопировать фото, заменить базу.
     * [onProgress] вызывается после записи каждого фото (done — готовых,
     * total — всего); отмена — через отмену корутины вызывающего кода.
     */
    suspend fun applyImport(file: File, onProgress: suspend (done: Int, total: Int) -> Unit) {
        val archive = readCheckedArchive(file)
        val photos = (archive.data.exercises.mapNotNull { it.imagePath } +
            archive.data.changePhotos.map { it.imagePath }).distinct()
        val total = photos.size
        val written = mutableListOf<PhotoWrite>()
        try {
            db.withTransaction {
                ZipFile(file).use { zip ->
                    var done = 0
                    for (path in photos) {
                        coroutineContext.ensureActive()
                        val write = preparePhoto(zip, path)
                        written.add(write)
                        streamPhoto(zip, path, write.target)
                        onProgress(++done, total)
                    }
                }
                // Удаление от детей к родителям: внешние ключи не рвутся.
                sessionDao.deleteAllSets()
                sessionDao.deleteAllBlocks()
                sessionDao.deleteAllSessions()
                templateDao.deleteAllTemplateRows()
                templateDao.deleteAllTemplates()
                changeDao.deleteAllPhotos()
                changeDao.deleteAllGroups()
                catalogDao.deleteAllLinks()
                catalogDao.deleteAllExercises()
                catalogDao.deleteAllMuscles()
                catalogDao.deleteAllAreas()
                insertAll(archive.data)
            }
            applyTheme(archive.data.themeMode)
        } catch (e: Throwable) {
            // Любой сбой — откат: транзакция Room отменяется, записанные
            // фото удаляются, перезаписанные восстанавливаются из копий.
            for (write in written.asReversed()) {
                write.target.delete()
                write.backup?.let { backup -> backup.renameTo(write.target) }
            }
            throw e
        }
    }

    /** Записанное фото и его копия, если файл перезаписывался. */
    private data class PhotoWrite(val target: File, val backup: File?)

    /** Проверить запись в архиве, подготовить цель и копию перезаписи. */
    private fun preparePhoto(zip: ZipFile, path: String): PhotoWrite {
        val entry = zip.getEntry(path) ?: throw IOException(MISSING_PHOTO_MESSAGE)
        val target = File(photosDir, path.removePrefix("$ARCHIVE_PHOTOS_ROOT/"))
        target.parentFile?.mkdirs()
        var backup: File? = null
        if (target.isFile) {
            backup = File(target.parentFile, target.name + BACKUP_SUFFIX)
            backup.delete()
            if (!target.renameTo(backup)) {
                throw IOException("Не удалось подготовить файл фото: $path")
            }
        }
        return PhotoWrite(target, backup)
    }

    /** Скопировать запись архива в файл фото. */
    private fun streamPhoto(zip: ZipFile, path: String, target: File) {
        val entry = zip.getEntry(path) ?: throw IOException(MISSING_PHOTO_MESSAGE)
        zip.getInputStream(entry).use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
    }

    /** Вставить все сущности архива с id из архива; пути фото — на диске. */
    private suspend fun insertAll(data: ArchiveDataDto) {
        data.muscleAreas.forEach { catalogDao.insertArea(MuscleArea(it.id, it.name)) }
        data.muscles.forEach { catalogDao.insertMuscle(Muscle(it.id, it.name, it.areaId)) }
        data.exercises.forEach {
            catalogDao.insertExercise(
                Exercise(
                    id = it.id,
                    name = it.name,
                    type = ExerciseType.valueOf(it.type),
                    imagePath = it.imagePath?.let { p -> diskPhotoPath(p) },
                    isDeleted = it.isDeleted,
                    isHidden = it.isHidden,
                    isBodyweight = it.isBodyweight,
                    machineWeightKg = it.machineWeightKg,
                )
            )
        }
        data.exerciseMuscles.forEach {
            catalogDao.insertLink(
                ExerciseMuscleLink(it.exerciseId, it.muscleId, MuscleRole.valueOf(it.role))
            )
        }
        data.sessions.forEach {
            sessionDao.insertSession(
                WorkoutSession(it.id, it.startMillis, it.finishedAtMillis, it.comment, it.templateId)
            )
        }
        data.sessionExercises.forEach {
            sessionDao.insertBlock(
                WorkoutExercise(
                    it.id, it.sessionId, it.exerciseId, it.orderInSession,
                    BlockStatus.valueOf(it.status), it.comment,
                )
            )
        }
        data.sets.forEach {
            sessionDao.insertSet(
                SetEntry(it.id, it.workoutExerciseId, it.orderInExercise, it.weightKg, it.reps, it.machineWeightKg)
            )
        }
        data.templates.forEach { templateDao.insertTemplate(WorkoutTemplate(it.id, it.name)) }
        data.templateExercises.forEach {
            templateDao.insertRow(
                WorkoutTemplateExercise(it.id, it.templateId, it.exerciseId, it.orderInTemplate)
            )
        }
        data.changeGroups.forEach {
            changeDao.insertGroup(ChangeGroup(it.id, it.name, it.createdAt, it.isPreset))
        }
        data.changePhotos.forEach {
            changeDao.insertPhoto(
                ChangePhoto(it.id, it.groupId, diskPhotoPath(it.imagePath), it.takenAt)
            )
        }
    }

    /** Путь фото внутри архива в путь файла на диске приложения. */
    private fun diskPhotoPath(archivePath: String): String =
        File(photosDir, archivePath.removePrefix("$ARCHIVE_PHOTOS_ROOT/")).absolutePath

    companion object {
        /** Суффикс копии перезаписываемого файла фото; в том же каталоге. */
        private const val BACKUP_SUFFIX = ".import-bak"
    }
}