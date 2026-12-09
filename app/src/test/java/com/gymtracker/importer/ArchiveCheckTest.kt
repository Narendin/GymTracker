package com.gymtracker.importer

import com.gymtracker.export.ARCHIVE_SCHEMA_VERSION
import com.gymtracker.export.ArchiveDataDto
import com.gymtracker.export.ArchiveDto
import com.gymtracker.export.ExerciseDto
import com.gymtracker.export.serializeArchive
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Проверка архива перед импортом: корректный архив читается, версия
 * новее текущей отклоняется, повреждённые архивы и отсутствующие фото
 * отклоняются с сообщением для диалога. Данные приложения проверка не
 * меняет — функция работает только с файлом.
 */
class ArchiveCheckTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun buildZip(name: String, entries: Map<String, String>): File {
        val file = folder.newFile(name)
        ZipOutputStream(file.outputStream()).use { zip ->
            for ((entryName, content) in entries) {
                zip.putNextEntry(ZipEntry(entryName))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        return file
    }

    private fun archiveJson(
        schemaVersion: Int = ARCHIVE_SCHEMA_VERSION,
        exercises: List<ExerciseDto> = emptyList(),
        changePhotoPaths: List<String> = emptyList(),
    ): String = serializeArchive(
        ArchiveDto(
            schemaVersion = schemaVersion,
            exportedAt = 1_700_000_000_000,
            data = ArchiveDataDto(
                exercises = exercises,
                changePhotos = changePhotoPaths.map {
                    com.gymtracker.export.ChangePhotoDto(1, 1, it, 42)
                },
            ),
        )
    )

    @Test
    fun validArchiveIsRead() {
        val file = buildZip(
            "valid.zip",
            mapOf(
                "data.json" to archiveJson(),
                "photos/Exercises/shot_1.jpg" to "photo",
            ),
        )
        val archive = readCheckedArchive(file)
        assertEquals(ARCHIVE_SCHEMA_VERSION, archive.schemaVersion)
    }

    @Test
    fun olderSchemaVersionIsAccepted() {
        // Политика проекта: версия ≤ текущей принимается, старые архивы
        // читаются с дефолтами.
        val file = buildZip("old.zip", mapOf("data.json" to archiveJson(schemaVersion = 0)))
        val archive = readCheckedArchive(file)
        assertEquals(0, archive.schemaVersion)
    }

    @Test
    fun newerSchemaVersionIsRejected() {
        val file = buildZip(
            "new.zip",
            mapOf("data.json" to archiveJson(schemaVersion = ARCHIVE_SCHEMA_VERSION + 1)),
        )
        try {
            readCheckedArchive(file)
            fail("Архив более новой версии должен отклоняться")
        } catch (e: ArchiveInvalidException) {
            assertEquals(TOO_NEW_MESSAGE, e.message)
        }
    }

    @Test
    fun missingDataJsonIsRejected() {
        val file = buildZip("no-json.zip", mapOf("photos/Exercises/shot_1.jpg" to "photo"))
        try {
            readCheckedArchive(file)
            fail("Архив без data.json должен отклоняться")
        } catch (e: ArchiveInvalidException) {
            assertEquals(BROKEN_MESSAGE, e.message)
        }
    }

    @Test
    fun garbageContentIsRejected() {
        val file = buildZip("garbage.zip", mapOf("data.json" to "не json"))
        try {
            readCheckedArchive(file)
            fail("Повреждённый data.json должен отклоняться")
        } catch (e: ArchiveInvalidException) {
            assertEquals(BROKEN_MESSAGE, e.message)
        }
    }

    @Test
    fun notAZipIsRejected() {
        val file = folder.newFile("plain.txt")
        file.writeText("обычный текст")
        try {
            readCheckedArchive(file)
            fail("Файл не-ZIP должен отклоняться")
        } catch (e: ArchiveInvalidException) {
            assertEquals(BROKEN_MESSAGE, e.message)
        }
    }

    @Test
    fun missingPhotoFileIsRejected() {
        // Упражнение ссылается на фото, которого в архиве нет.
        val file = buildZip(
            "missing-photo.zip",
            mapOf(
                "data.json" to archiveJson(
                    exercises = listOf(
                        ExerciseDto(
                            id = 1, name = "Жим", type = "CUSTOM",
                            imagePath = "photos/Exercises/shot_1.jpg",
                            isDeleted = false, isHidden = false, isBodyweight = false,
                            machineWeightKg = 0.0,
                        )
                    )
                )
            ),
        )
        try {
            readCheckedArchive(file)
            fail("Отсутствующий файл фото должен отклоняться")
        } catch (e: ArchiveInvalidException) {
            assertEquals(MISSING_PHOTO_MESSAGE, e.message)
        }
    }

    @Test
    fun unsafePhotoPathIsRejected() {
        // Путь фото выходит за корень архива — такой архив не принимается.
        val file = buildZip(
            "unsafe.zip",
            mapOf(
                "data.json" to archiveJson(
                    exercises = listOf(
                        ExerciseDto(
                            id = 1, name = "Жим", type = "CUSTOM",
                            imagePath = "../secret.jpg",
                            isDeleted = false, isHidden = false, isBodyweight = false,
                            machineWeightKg = 0.0,
                        )
                    )
                ),
                "../secret.jpg" to "x",
            ),
        )
        try {
            readCheckedArchive(file)
            fail("Небезопасный путь фото должен отклоняться")
        } catch (e: ArchiveInvalidException) {
            assertEquals(BROKEN_MESSAGE, e.message)
        }
    }

    @Test
    fun unknownEnumValueIsRejected() {
        val withExercise = archiveJson(
            exercises = listOf(
                ExerciseDto(
                    id = 1, name = "Жим", type = "CUSTOM",
                    isDeleted = false, isHidden = false, isBodyweight = false,
                    machineWeightKg = 0.0,
                )
            )
        )
        val raw = withExercise.replace("\"CUSTOM\"", "\"ROBOT\"")
        assertTrue("Тест должен подменять тип упражнения", raw != withExercise)
        val file = buildZip("enum.zip", mapOf("data.json" to raw))
        try {
            readCheckedArchive(file)
            fail("Неизвестное значение типа должен отклоняться")
        } catch (e: ArchiveInvalidException) {
            assertEquals(BROKEN_MESSAGE, e.message)
        }
    }

    @Test
    fun rowLabelMatchesState() {
        assertEquals("", importRowLabel(ImportState.Idle))
        assertEquals("", importRowLabel(ImportState.ReadyToConfirm))
        assertEquals("импорт…", importRowLabel(ImportState.Working(1, 2)))
        assertEquals("данные восстановлены", importRowLabel(ImportState.Done))
        assertTrue(importRowLabel(ImportState.Failed("причина")).isNotEmpty())
    }
}