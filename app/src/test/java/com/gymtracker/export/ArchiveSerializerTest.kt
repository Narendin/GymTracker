package com.gymtracker.export

import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Сериализация архива: пустая база, база с фото, номер версии схемы и
 * чтение архива старой версии (поля по умолчанию).
 */
class ArchiveSerializerTest {

    @Test
    fun emptyArchiveRoundtrip() {
        val archive = ArchiveDto(exportedAt = 1_700_000_000_000, data = ArchiveDataDto())
        val raw = serializeArchive(archive)
        // Номер версии схемы обязателен в файле архива.
        assertTrue(raw.contains("\"schemaVersion\":$ARCHIVE_SCHEMA_VERSION"))
        assertEquals(archive, parseArchive(raw))
    }

    @Test
    fun archiveWithPhotosRoundtrip() {
        val archive = ArchiveDto(
            exportedAt = 42,
            data = ArchiveDataDto(
                muscleAreas = listOf(AreaDto(1, "Грудь")),
                muscles = listOf(MuscleDto(1, "Грудь major", 1)),
                exercises = listOf(
                    ExerciseDto(
                        id = 1,
                        name = "Жим",
                        type = "CATALOG",
                        imagePath = "photos/Exercises/shot_1.jpg",
                        isDeleted = false,
                        isHidden = false,
                        isBodyweight = false,
                        machineWeightKg = 20.0,
                    ),
                    ExerciseDto(
                        id = 2,
                        name = "Без фото",
                        type = "CUSTOM",
                        imagePath = null,
                        isDeleted = true,
                        isHidden = true,
                        isBodyweight = true,
                        machineWeightKg = 0.0,
                    ),
                ),
                exerciseMuscles = listOf(ExerciseMuscleDto(1, 1, "PRIMARY")),
                sessions = listOf(SessionDto(1, 10, 20, "комментарий", null)),
                sessionExercises = listOf(SessionExerciseDto(1, 1, 1, 0, "ACTIVE", "ощущения")),
                sets = listOf(SetDto(1, 1, 0, 10.0, 5, 45.0)),
                templates = listOf(TemplateDto(1, "Понедельник")),
                templateExercises = listOf(TemplateExerciseDto(1, 1, 1, 0)),
                changeGroups = listOf(ChangeGroupDto(1, "Вид спереди", 5, true)),
                changePhotos = listOf(ChangePhotoDto(1, 1, "photos/Changes/shot_2.jpg", 7)),
            ),
        )
        val raw = serializeArchive(archive)
        assertTrue(raw.contains("photos/Exercises/shot_1.jpg"))
        assertTrue(raw.contains("photos/Changes/shot_2.jpg"))
        assertEquals(archive, parseArchive(raw))
    }

    @Test
    fun oldArchiveWithoutNewFieldsReadsWithDefaults() {
        // Архив версии 1 без полей более поздних версий: списки пусты,
        // поля получают значения по умолчанию, чтение не падает.
        val raw = """{"schemaVersion":$ARCHIVE_SCHEMA_VERSION,"exportedAt":5,"data":{}}"""
        val archive = parseArchive(raw)
        assertEquals(ARCHIVE_SCHEMA_VERSION, archive.schemaVersion)
        assertEquals(emptyList<AreaDto>(), archive.data.muscleAreas)
        assertEquals(emptyList<ChangePhotoDto>(), archive.data.changePhotos)
        assertEquals(null, archive.data.themeMode)
    }

    @Test
    fun unknownKeysAreIgnored() {
        // Лишний ключ в архиве не ломает чтение: формат растёт только вперёд.
        val raw = """{"schemaVersion":$ARCHIVE_SCHEMA_VERSION,"exportedAt":5,"futureKey":true,"data":{}}"""
        val archive = parseArchive(raw)
        assertEquals(5, archive.exportedAt)
    }

    @Test
    fun fileNameUsesGivenZone() {
        val millis = Instant.parse("2026-12-09T12:00:00+03:00").toEpochMilli()
        assertEquals(
            "narendin-gymtracker-archive-2026-12-09.zip",
            archiveFileName(millis, ZoneOffset.ofHours(3)),
        )
    }
}