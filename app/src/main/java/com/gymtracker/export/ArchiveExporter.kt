package com.gymtracker.export

import android.util.Log
import com.gymtracker.data.CatalogDao
import com.gymtracker.data.ChangeDao
import com.gymtracker.data.SessionDao
import com.gymtracker.data.TemplateDao
import com.gymtracker.data.changesDir
import com.gymtracker.data.exercisesDir
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

/**
 * Сборка и запись архива: JSON базы плюс файлы фото из каталога приложения.
 *
 * Фото, которых нет на диске (удалены вне приложения), в архив не
 * попадают: у упражнения путь становится null, запись снимка «Изменений»
 * пропускается — архив содержит то, что реально существует.
 */
class ArchiveExporter(
    private val catalogDao: CatalogDao,
    private val sessionDao: SessionDao,
    private val templateDao: TemplateDao,
    private val changeDao: ChangeDao,
    private val photosDir: File,
    private val themeMode: () -> String? = { null },
) {

    /** Собрать снимок базы: таблицы одним запросом, фото — путями внутри архива. */
    suspend fun buildArchive(exportedAt: Long): ArchiveDto {
        val exercisesRoot = exercisesDir(photosDir)
        val changesRoot = changesDir(photosDir)
        return ArchiveDto(
            exportedAt = exportedAt,
            data = ArchiveDataDto(
                themeMode = themeMode(),
                muscleAreas = catalogDao.allAreasOnce().map { AreaDto(it.id, it.name) },
                muscles = catalogDao.allMusclesOnce().map { MuscleDto(it.id, it.name, it.areaId) },
                exercises = catalogDao.allExercisesOnce().map {
                    ExerciseDto(
                        id = it.id,
                        name = it.name,
                        type = it.type.name,
                        imagePath = archivePhotoPath(it.imagePath, exercisesRoot),
                        isDeleted = it.isDeleted,
                        isHidden = it.isHidden,
                        isBodyweight = it.isBodyweight,
                        machineWeightKg = it.machineWeightKg,
                    )
                },
                exerciseMuscles = catalogDao.allLinksOnce().map {
                    ExerciseMuscleDto(it.exerciseId, it.muscleId, it.role.name)
                },
                sessions = sessionDao.allSessionsOnce().map {
                    SessionDto(it.id, it.startMillis, it.finishedAtMillis, it.comment, it.templateId)
                },
                sessionExercises = sessionDao.allBlocksOnce().map {
                    SessionExerciseDto(
                        id = it.id,
                        sessionId = it.sessionId,
                        exerciseId = it.exerciseId,
                        orderInSession = it.orderInSession,
                        status = it.status.name,
                        comment = it.comment,
                    )
                },
                sets = sessionDao.allSetsOnce().map {
                    SetDto(it.id, it.workoutExerciseId, it.orderInExercise, it.weightKg, it.reps, it.machineWeightKg)
                },
                templates = templateDao.allTemplatesOnce().map { TemplateDto(it.id, it.name) },
                templateExercises = templateDao.allTemplateRowsOnce().map {
                    TemplateExerciseDto(it.id, it.templateId, it.exerciseId, it.orderInTemplate)
                },
                changeGroups = changeDao.allGroupsOnce().map {
                    ChangeGroupDto(it.id, it.name, it.createdAt, it.isPreset)
                },
                changePhotos = changeDao.allChangePhotosOnce().mapNotNull {
                    val path = archivePhotoPath(it.imagePath, changesRoot) ?: return@mapNotNull null
                    ChangePhotoDto(it.id, it.groupId, path, it.takenAt)
                },
            ),
        )
    }

    /**
     * Записать архив в поток: файл `data.json` и каждый файл фото отдельной
     * записью ZIP. [onProgress] вызывается после каждой записи (done — число
     * готовых записей, total — общее число записей); отмена — через отмену
     * корутины вызывающего кода.
     */
    suspend fun writeArchive(
        archive: ArchiveDto,
        out: OutputStream,
        onProgress: suspend (done: Int, total: Int) -> Unit,
    ) {
        val photos = (archive.data.exercises.mapNotNull { it.imagePath } +
            archive.data.changePhotos.map { it.imagePath }).distinct()
        val total = photos.size + 1
        var done = 0
        ZipOutputStream(out).use { zip ->
            coroutineContext.ensureActive()
            zip.putNextEntry(ZipEntry("data.json"))
            zip.write(serializeArchive(archive).toByteArray())
            zip.closeEntry()
            onProgress(++done, total)
            for (path in photos) {
                coroutineContext.ensureActive()
                // В архиве путь начинается с корня photos/, на диске его нет.
                val file = File(photosDir, path.removePrefix("$ARCHIVE_PHOTOS_ROOT/"))
                if (!file.isFile) {
                    Log.w(TAG, "photo missing in archive: $path")
                    continue
                }
                coroutineContext.ensureActive()
                zip.putNextEntry(ZipEntry(path))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
                onProgress(++done, total)
            }
        }
    }

    /** Путь фото внутри архива или null: файла нет на диске. */
    private fun archivePhotoPath(absolutePath: String?, subRoot: File): String? {
        if (absolutePath == null) return null
        val file = File(absolutePath)
        if (!file.isFile) {
            Log.w(TAG, "photo missing on disk: $absolutePath")
            return null
        }
        return "$ARCHIVE_PHOTOS_ROOT/${subRoot.name}/${file.name}"
    }

    companion object {
        private const val TAG = "ArchiveExporter"
    }
}