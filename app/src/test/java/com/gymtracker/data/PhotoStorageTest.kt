package com.gymtracker.data

import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Хранение фото: выбор каталога, перенос файлов и перенос при первом запуске.
 *
 * Перенос — чистая функция: файлы переезжают в новый каталог с сохранением
 * имени, строка без файла не ломает перенос, неудачный перенос помечается
 * повтором. Перенос при запуске ставит флаг выполненного переноса только
 * когда не осталось файлов с повтором.
 */
class PhotoStorageTest {

    @get:Rule
    val tmp = TemporaryFolder()

    // ——— Каталог фото ———

    @Test
    fun `external DCIM available - photos go into the GymTracker subfolder`() {
        val external = tmp.newFolder("DCIM")
        val dir = resolvePhotosDir(external, File(tmp.root, "private"))
        assertEquals(File(external, "GymTracker"), dir)
    }

    @Test
    fun `external volume unavailable - catalog stays private`() {
        val fallback = File(tmp.root, "private")
        val dir = resolvePhotosDir(null, fallback)
        assertEquals(fallback, dir)
    }

    @Test
    fun `exercise and change photos have their own subfolders`() {
        val root = resolvePhotosDir(tmp.newFolder("DCIM"), File(tmp.root, "private"))
        assertEquals(File(root, "Exercises"), exercisesDir(root))
        assertEquals(File(root, "Changes"), changesDir(root))
    }

    // ——— Перенос файлов ———

    @Test
    fun `file moves to the new catalog keeping its name`() = runBlocking {
        val from = tmp.newFolder("from")
        val to = tmp.newFolder("to")
        val source = File(from, "photo_1.jpg").apply { writeText("снимок") }

        val results = movePhotoFiles(listOf(PhotoPathRow(1, source.absolutePath)), from, to)

        assertEquals(1, results.size)
        assertEquals(File(to, "photo_1.jpg").absolutePath, results[0].imagePath)
        assertFalse(results[0].retry)
        assertTrue(File(to, "photo_1.jpg").exists())
        assertFalse(source.exists())
    }

    @Test
    fun `row without a file keeps the old path and does not break the move`() = runBlocking {
        val from = tmp.newFolder("from")
        val to = tmp.newFolder("to")
        val missing = File(from, "gone.jpg")

        val results = movePhotoFiles(listOf(PhotoPathRow(1, missing.absolutePath)), from, to)

        assertEquals(missing.absolutePath, results[0].imagePath)
        assertFalse(results[0].retry)
        assertEquals(emptyList<String>(), to.list()?.toList())
    }

    @Test
    fun `row already in the new catalog keeps its path`() = runBlocking {
        val from = tmp.newFolder("from")
        val to = tmp.newFolder("to")
        val file = File(to, "photo_2.jpg").apply { writeText("снимок") }

        val results = movePhotoFiles(listOf(PhotoPathRow(1, file.absolutePath)), from, to)

        assertEquals(file.absolutePath, results[0].imagePath)
        assertFalse(results[0].retry)
        assertTrue(file.exists())
    }

    @Test
    fun `file after a crash between the move and the database update gets the new path`() = runBlocking {
        val from = tmp.newFolder("from")
        val to = tmp.newFolder("to")
        val target = File(to, "photo_3.jpg").apply { writeText("снимок") }

        val results = movePhotoFiles(listOf(PhotoPathRow(1, File(from, "photo_3.jpg").absolutePath)), from, to)

        assertEquals(target.absolutePath, results[0].imagePath)
        assertFalse(results[0].retry)
    }

    @Test
    fun `failed move keeps the old path and asks for a retry`() = runBlocking {
        val from = tmp.newFolder("from")
        val source = File(from, "photo_4.jpg").apply { writeText("снимок") }
        // Новый каталог — файл: перенести в него нельзя.
        val to = tmp.newFile("not-a-dir")

        val results = movePhotoFiles(listOf(PhotoPathRow(1, source.absolutePath)), from, to)

        assertEquals(source.absolutePath, results[0].imagePath)
        assertTrue(results[0].retry)
        assertTrue(source.exists())
    }

    // ——— Перенос при первом запуске ———

    @Test
    fun `done flag - nothing is moved`() = runBlocking {
        val from = tmp.newFolder("from")
        val to = tmp.newFolder("to")
        File(from, "photo_5.jpg").writeText("снимок")
        var rowsLoaded = false
        var done = false

        PhotoMigrator(
            oldDir = from,
            newDir = to,
            isDone = { true },
            markDone = { done = true },
            exerciseRows = { rowsLoaded = true; emptyList() },
            changeRows = { emptyList() },
            updateExercisePath = { _, _ -> },
            updateChangePath = { _, _ -> },
        ).migrateIfNeeded()

        assertFalse(rowsLoaded)
        assertEquals(1, from.list()?.size)
        assertEquals(emptyList<String>(), to.list()?.toList())
        assertFalse(done)
    }

    @Test
    fun `paths are updated and the flag is set`() = runBlocking {
        val from = tmp.newFolder("from")
        val to = tmp.newFolder("to")
        val exerciseFile = File(from, "photo_6.jpg").apply { writeText("снимок") }
        val changeFile = File(from, "photo_7.jpg").apply { writeText("снимок") }
        val exerciseUpdates = mutableMapOf<Long, String>()
        val changeUpdates = mutableMapOf<Long, String>()
        var done = false

        PhotoMigrator(
            oldDir = from,
            newDir = to,
            isDone = { done },
            markDone = { done = true },
            exerciseRows = { listOf(PhotoPathRow(10, exerciseFile.absolutePath)) },
            changeRows = { listOf(PhotoPathRow(20, changeFile.absolutePath)) },
            updateExercisePath = { id, path -> exerciseUpdates[id] = path },
            updateChangePath = { id, path -> changeUpdates[id] = path },
        ).migrateIfNeeded()

        assertEquals(File(to, "Exercises/photo_6.jpg").absolutePath, exerciseUpdates[10L])
        assertEquals(File(to, "Changes/photo_7.jpg").absolutePath, changeUpdates[20L])
        assertTrue(File(to, "Exercises/photo_6.jpg").exists())
        assertTrue(File(to, "Changes/photo_7.jpg").exists())
        assertFalse(exerciseFile.exists())
        assertFalse(changeFile.exists())
        assertTrue(done)
    }

    @Test
    fun `failed move - flag is not set, next launch retries`() = runBlocking {
        val from = tmp.newFolder("from")
        val source = File(from, "photo_8.jpg").apply { writeText("снимок") }
        val brokenTo = tmp.newFile("not-a-dir")
        val realTo = tmp.newFolder("to")
        val updates = mutableMapOf<Long, String>()
        var done = false

        val migrator = { to: File ->
            PhotoMigrator(
                oldDir = from,
                newDir = to,
                isDone = { done },
                markDone = { done = true },
                exerciseRows = { listOf(PhotoPathRow(30, source.absolutePath)) },
                changeRows = { emptyList() },
                updateExercisePath = { id, path -> updates[id] = path },
                updateChangePath = { _, _ -> },
            )
        }

        // Первый запуск: перенести не удалось — флага нет.
        migrator(brokenTo).migrateIfNeeded()
        assertFalse(done)
        assertTrue(source.exists())
        assertNull(updates[30L])

        // Второй запуск: каталог доступен — файл перенесён, флаг поставлен.
        migrator(realTo).migrateIfNeeded()
        assertTrue(done)
        assertEquals(File(realTo, "Exercises/photo_8.jpg").absolutePath, updates[30L])
        assertTrue(File(realTo, "Exercises/photo_8.jpg").exists())
        assertFalse(source.exists())
    }

    @Test
    fun `private catalog - the flag is set, nothing is moved`() = runBlocking {
        val dir = tmp.newFolder("photos")
        File(dir, "photo_9.jpg").writeText("снимок")
        var done = false

        PhotoMigrator(
            oldDir = dir,
            newDir = dir,
            isDone = { done },
            markDone = { done = true },
            exerciseRows = { error("строки не загружаются") },
            changeRows = { error("строки не загружаются") },
            updateExercisePath = { _, _ -> },
            updateChangePath = { _, _ -> },
        ).migrateIfNeeded()

        assertTrue(done)
        assertEquals(1, dir.list()?.size)
    }
}