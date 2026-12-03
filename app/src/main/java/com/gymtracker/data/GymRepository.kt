package com.gymtracker.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import com.gymtracker.crop.CropOutcome
import com.gymtracker.util.CropRect
import com.gymtracker.util.PHOTO_ASPECT_H
import com.gymtracker.util.PHOTO_ASPECT_W
import com.gymtracker.util.PHOTO_MAX_LONG_SIDE
import java.io.File

class GymRepository(
    private val sessionDao: SessionDao,
    private val catalogDao: CatalogDao,
    private val changeDao: ChangeDao,
    private val photosDir: File,
    private val galleryCacheDir: File,
) {
    /** Результат выбора упражнения в экране A4: id выбранного упражнения. */
    val pickerResult = MutableStateFlow<Long?>(null)

    fun clearPickerResult() {
        pickerResult.value = null
    }

    // ——— Экран A1: счётчики ———
    fun lastSession(): Flow<WorkoutSession?> = sessionDao.lastSession()
    fun countSince(sinceMillis: Long): Flow<Int> = sessionDao.countSince(sinceMillis)
    fun countAll(): Flow<Int> = sessionDao.countAll()

    // ——— Сессия ———
    fun activeSession(): Flow<WorkoutSession?> = sessionDao.activeSession()
    fun blocksForSession(sessionId: Long): Flow<List<BlockWithExercise>> =
        sessionDao.blocksForSession(sessionId)

    suspend fun startSession(): Long =
        sessionDao.insertSession(WorkoutSession(startMillis = System.currentTimeMillis()))

    suspend fun addExerciseToSession(sessionId: Long, exerciseId: Long): Long {
        val order = (sessionDao.maxBlockOrder(sessionId) ?: 0) + 1
        return sessionDao.insertBlock(
            WorkoutExercise(
                sessionId = sessionId,
                exerciseId = exerciseId,
                orderInSession = order,
                status = BlockStatus.ACTIVE,
            )
        )
    }

    suspend fun lastWeightForExercise(exerciseId: Long): Double? =
        sessionDao.lastWeightForExercise(exerciseId)

    suspend fun lastRepsForExercise(exerciseId: Long): Int? =
        sessionDao.lastRepsForExercise(exerciseId)

    suspend fun addSet(blockId: Long, reps: Int, weightKg: Double) {
        val order = (sessionDao.maxSetOrder(blockId) ?: 0) + 1
        sessionDao.insertSet(
            SetEntry(
                workoutExerciseId = blockId,
                orderInExercise = order,
                weightKg = weightKg,
                reps = reps,
            )
        )
    }

    /** Правка подхода в текущей сессии. */
    suspend fun editSet(setId: Long, weightKg: Double, reps: Int) =
        sessionDao.updateSet(setId, weightKg, reps)

    /** Удаление подхода из текущей сессии. */
    suspend fun removeSet(setId: Long) = sessionDao.deleteSet(setId)

    suspend fun finishBlock(blockId: Long) =
        sessionDao.setBlockStatus(blockId, BlockStatus.DONE)

    suspend fun resumeBlock(blockId: Long) =
        sessionDao.setBlockStatus(blockId, BlockStatus.ACTIVE)

    suspend fun deleteBlock(blockId: Long) = sessionDao.deleteBlock(blockId)

    suspend fun completeSession(sessionId: Long) =
        sessionDao.finishSession(sessionId, System.currentTimeMillis())

    /** Комментарий тренировки; null — комментария нет. */
    suspend fun setSessionComment(sessionId: Long, comment: String?) =
        sessionDao.setSessionComment(sessionId, comment)

    /** Комментарий упражнения блока; null — комментария нет. */
    suspend fun setExerciseComment(blockId: Long, comment: String?) =
        sessionDao.setExerciseComment(blockId, comment)

    suspend fun deleteSession(sessionId: Long) = sessionDao.deleteSessionById(sessionId)

    suspend fun activeSessionOnce(): WorkoutSession? = sessionDao.activeSessionOnce()

    // ——— Журнал ———
    fun finishedSessions(): Flow<List<SessionRow>> = sessionDao.finishedSessions()
    fun sessionById(sessionId: Long): Flow<SessionRow> = sessionDao.sessionById(sessionId)
    /** Основные мышцы каждой завершённой тренировки — подписи строк журнала. */
    fun sessionPrimaryMuscles(): Flow<List<SessionPrimaryMuscle>> = sessionDao.sessionPrimaryMuscles()

    // ——— Каталог ———
    fun areas(): Flow<List<MuscleArea>> = catalogDao.areas()
    fun musclesForArea(areaId: Long): Flow<List<Muscle>> = catalogDao.musclesForArea(areaId)
    fun activeExercises(): Flow<List<Exercise>> = catalogDao.activeExercises()
    fun exercisesByArea(areaId: Long, query: String): Flow<List<Exercise>> =
        catalogDao.exercisesByArea(areaId, query)
    /** A4: фильтр «Все» — упражнения всех областей. */
    fun exercisesAll(query: String): Flow<List<Exercise>> = catalogDao.exercisesAll(query)
    fun muscleLabels(): Flow<List<MuscleLabel>> = catalogDao.muscleLabels()
    /** C1: строки связей мышца→упражнение области; фильтр и уборка дублей — на стороне ViewModel. */
    fun areaExerciseRows(areaId: Long): Flow<List<AreaExerciseRow>> =
        catalogDao.areaExerciseRows(areaId)

    /** Иконка глаза: скрыть упражнение или вернуть его в общий список. */
    suspend fun setExerciseHidden(id: Long, hidden: Boolean) =
        catalogDao.setExerciseHidden(id, hidden)
    fun exerciseById(id: Long): Flow<Exercise?> = catalogDao.exerciseById(id)
    suspend fun exerciseByIdOnce(id: Long): Exercise? = catalogDao.exerciseByIdOnce(id)

    suspend fun createExercise(
        name: String,
        primaryMuscleIds: List<Long>,
        secondaryMuscleIds: List<Long>,
        imagePath: String?,
        isBodyweight: Boolean = false,
    ): Long {
        val id = catalogDao.insertExercise(
            Exercise(name = name, type = ExerciseType.CUSTOM, imagePath = imagePath, isBodyweight = isBodyweight)
        )
        primaryMuscleIds.forEach {
            catalogDao.insertLink(ExerciseMuscleLink(id, it, MuscleRole.PRIMARY))
        }
        secondaryMuscleIds.forEach {
            catalogDao.insertLink(ExerciseMuscleLink(id, it, MuscleRole.SECONDARY))
        }
        return id
    }

    /** C3c: форма редактирования — те же поля, что при создании. */
    suspend fun updateExercise(
        id: Long,
        name: String,
        primaryMuscleIds: List<Long>,
        secondaryMuscleIds: List<Long>,
        imagePath: String?,
        isBodyweight: Boolean,
    ) {
        val current = catalogDao.exerciseByIdOnce(id) ?: return
        catalogDao.updateExercise(current.copy(name = name, imagePath = imagePath, isBodyweight = isBodyweight))
        catalogDao.deleteLinks(id)
        primaryMuscleIds.forEach {
            catalogDao.insertLink(ExerciseMuscleLink(id, it, MuscleRole.PRIMARY))
        }
        secondaryMuscleIds.forEach {
            catalogDao.insertLink(ExerciseMuscleLink(id, it, MuscleRole.SECONDARY))
        }
    }

    suspend fun setExercisePhoto(id: Long, imagePath: String?) {
        val current = catalogDao.exerciseByIdOnce(id) ?: return
        catalogDao.updateExercise(current.copy(imagePath = imagePath))
    }

    suspend fun softDeleteExercise(id: Long) = catalogDao.softDeleteExercise(id)

    fun allMuscles(): Flow<List<Muscle>> = catalogDao.allMuscles()
    fun musclesForExercise(exerciseId: Long): Flow<List<MuscleWithRole>> =
        catalogDao.musclesForExercise(exerciseId)
    fun linksForExercise(exerciseId: Long): Flow<List<ExerciseMuscleLink>> =
        catalogDao.linksForExercise(exerciseId)

    // ——— График и история упражнения (карточка C3) ———
    fun maxWeightPoints(exerciseId: Long): Flow<List<WeightPoint>> =
        sessionDao.maxWeightPoints(exerciseId)

    fun exerciseSessions(exerciseId: Long): Flow<List<ExerciseSessionRow>> =
        sessionDao.exerciseSessions(exerciseId)

    fun exerciseHistorySets(exerciseId: Long): Flow<List<ExerciseHistorySet>> =
        sessionDao.exerciseHistorySets(exerciseId)

    /** Последние 3 завершённые тренировки с этим упражнением — лист «i» активного блока. */
    fun lastExerciseSessions(exerciseId: Long): Flow<List<ExerciseHistorySessionRow>> =
        sessionDao.lastExerciseSessions(exerciseId)

    // ——— Изменения ———
    fun changeGroups(): Flow<List<ChangeGroupRow>> = changeDao.groups()
    fun photosForGroup(groupId: Long): Flow<List<ChangePhoto>> = changeDao.photosForGroup(groupId)

    suspend fun createChangeGroup(name: String): Long =
        changeDao.insertGroup(
            ChangeGroup(name = name, createdAt = System.currentTimeMillis(), isPreset = false)
        )

    /** Путь уже лежит в каталоге приложения (файл создал [importPhoto]): копия не нужна. */
    suspend fun addChangePhoto(groupId: Long, photoPath: String): Long {
        return changeDao.insertPhoto(
            ChangePhoto(groupId = groupId, imagePath = photoPath, takenAt = System.currentTimeMillis())
        )
    }

    suspend fun deleteChangePhoto(id: Long) = changeDao.deletePhoto(id)

    /**
     * Копирование снимка из галереи в каталог приложения (раздел «Изменения»):
     * побайтовая копия, формат и размер оригинала. Возвращает путь файла.
     */
    suspend fun importPhoto(resolver: android.content.ContentResolver, uri: android.net.Uri): String {
        photosDir.mkdirs()
        val target = File(photosDir, "photo_${System.currentTimeMillis()}.jpg")
        resolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Не открыт поток для $uri" }
            target.outputStream().use { output -> input.copyTo(output) }
        }
        return target.absolutePath
    }

    /**
     * Снимок из галереи во временный каталог: он идёт на экран кадрирования,
     * файл удаляется после выреза или отмены. Возвращает путь файла.
     */
    suspend fun cacheGalleryPhoto(resolver: android.content.ContentResolver, uri: android.net.Uri): String {
        galleryCacheDir.mkdirs()
        val target = File(galleryCacheDir, "gallery_${System.currentTimeMillis()}.dat")
        try {
            resolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "Не открыт поток для $uri" }
                target.outputStream().use { output -> input.copyTo(output) }
            }
        } catch (e: java.io.IOException) {
            // Обрыв потока: обрубок файла кадрированию не отдаём.
            target.delete()
            throw IllegalStateException("Снимок $uri не скопирован", e)
        }
        return target.absolutePath
    }

    /**
     * Вырез из файла кадрирования (снимок камеры или выбранный из галереи): снимок
     * расшифровывается с уменьшением в степени двойка (длинная сторона
     * расшифрованного меньше двух пределов выреза), поворачивается на [degrees]
     * градусов и вырезается прямоугольником [rect] — координаты в пикселях
     * повёрнутого снимка целого размера. Целая единица 4:3 выреза ограничена
     * пределом длинной стороны и размерами расшифрованного снимка. Вырез
     * сохраняется в каталог фото приложения; результат — путь файла или причина
     * отказа.
     */
    suspend fun cropPhoto(
        source: File,
        rect: CropRect,
        rotatedWidth: Int,
        rotatedHeight: Int,
        degrees: Int,
    ): CropOutcome {
        var sample = 1
        while (maxOf(rotatedWidth, rotatedHeight) / (sample * 2) >= PHOTO_MAX_LONG_SIDE) {
            sample *= 2
        }
        val full = BitmapFactory.decodeFile(source.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return CropOutcome.DecodeFailed
        val rotated = rotateBitmap(full, degrees)
        if (rotated !== full) {
            full.recycle()
        }
        // Координаты выреза пересчитываются в размер расшифрованного снимка.
        // Целая единица 4:3 берётся по меньшей из трёх сторон допуска: вырез в
        // полном разрешении, расшифрованный снимок и предел длинной стороны.
        val scale = rotated.width.toFloat() / rotatedWidth
        val unit = minOf(
            (rect.width / scale).toInt() / PHOTO_ASPECT_W,
            (rect.height / scale).toInt() / PHOTO_ASPECT_H,
            rotated.width / PHOTO_ASPECT_W,
            rotated.height / PHOTO_ASPECT_H,
            PHOTO_MAX_LONG_SIDE / PHOTO_ASPECT_W,
        )
        if (unit < 1) {
            // Вырез целиком меньше целой единицы 4:3 расшифрованного снимка.
            return CropOutcome.TooSmall
        }
        val width = unit * PHOTO_ASPECT_W
        val height = unit * PHOTO_ASPECT_H
        val x = (rect.x / scale).toInt().coerceIn(0, rotated.width - width)
        val y = (rect.y / scale).toInt().coerceIn(0, rotated.height - height)
        val crop = Bitmap.createBitmap(rotated, x, y, width, height)
        photosDir.mkdirs()
        val target = File(photosDir, "photo_${System.currentTimeMillis()}.webp")
        val saved = try {
            target.outputStream().use { crop.compress(Bitmap.CompressFormat.WEBP, 90, it) }
        } catch (e: java.io.IOException) {
            false
        }
        if (rotated !== crop) {
            rotated.recycle()
        }
        crop.recycle()
        if (!saved) {
            // Недобитый файл не остаётся: он переживал бы обновления без ссылки в базе.
            target.delete()
            return CropOutcome.WriteFailed
        }
        return CropOutcome.Saved(target.absolutePath)
    }

    private fun rotateBitmap(src: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) {
            return src
        }
        val matrix = android.graphics.Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }
}
