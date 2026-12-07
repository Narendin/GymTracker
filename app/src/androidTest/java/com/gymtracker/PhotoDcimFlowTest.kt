package com.gymtracker

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performGesture
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gymtracker.data.GymDatabase
import com.gymtracker.data.changesDir
import com.gymtracker.data.exercisesDir
import com.gymtracker.data.resolvePhotosDir
import com.gymtracker.ui.changes.TAG_ADD_PHOTO
import com.gymtracker.ui.changes.TAG_BACK
import com.gymtracker.ui.changes.TAG_DELETE
import com.gymtracker.ui.changes.TAG_DELETE_CONFIRM
import com.gymtracker.ui.changes.TAG_GALLERY
import com.gymtracker.ui.changes.TAG_GROUP_ROW
import com.gymtracker.ui.changes.TAG_PHOTO
import com.gymtracker.ui.exercise.TAG_ADD_PRIMARY
import com.gymtracker.ui.exercise.TAG_CARD_PHOTO
import com.gymtracker.ui.exercise.TAG_EDIT
import com.gymtracker.ui.exercise.TAG_FORM_NAME
import com.gymtracker.ui.exercise.TAG_FORM_PHOTO
import com.gymtracker.ui.exercise.TAG_PICKER_ROW
import com.gymtracker.ui.exercise.TAG_SAVE
import com.gymtracker.ui.exercise.TAG_SHEET_DELETE_PHOTO
import com.gymtracker.ui.exercise.TAG_SHEET_GALLERY
import com.gymtracker.ui.muscles.TAG_ADD_EXERCISE
import com.gymtracker.ui.muscles.TAG_MUSCLE_ROW
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.FixMethodOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Автотесты хранения фото: файлы фото пользователя живут в папке
 * приложения внутри DCIM, удаление фото убирает и файл.
 *
 * Путь строки читается из базы (второе соединение Room того же файла), файлы
 * проверяются в каталоге, который выбирает приложение: папка GymTracker во
 * внешнем DCIM (на эмуляторе внешний том доступен) с запасным приватным путём.
 *
 * Сценарии: фото упражнения и фото изменений сохраняются в папке DCIM;
 * «Удалить фото» упражнения обнуляет путь и убирает файл; удаление фото
 * изменений убирает строку и файл, число фото в списке групп обновляется;
 * строка фото с отсутствующим файлом исчезает при открытии группы.
 *
 * Методы одного файла завязаны на свои результаты (порядок по именам):
 * a2 добавляет фото группы, a3 его удаляет; a4–a5 работают со своими сущностями.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class PhotoDcimFlowTest : FlowTestBase() {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db by lazy { GymDatabase.get(context) }

    /** Каталог фото приложения: тот же, что выбирает приложение. */
    private fun photosDir(): File = resolvePhotosDir(
        context.getExternalFilesDir(android.os.Environment.DIRECTORY_DCIM),
        File(context.filesDir, "photos"),
    )

    /** a1. Фото упражнения сохраняется в папке приложения внутри DCIM. */
    @Test
    fun a1_exercisePhotoStoredInAppDcimFolder() {
        tapTab("Мышцы")
        openArea("Спина")
        tapTag(TAG_ADD_EXERCISE)
        addFormPhoto("gym_dcim_a1.png")
        // Основная мышца обязательна: без неё сохранение отклоняется.
        tapTag(TAG_ADD_PRIMARY)
        displayed("Основная мышца")
        tapTagIndex(TAG_PICKER_ROW, 0)
        typeInto(TAG_FORM_NAME, "Жим DCIM")
        tapTag(TAG_SAVE)
        displayed("Мышцы")

        val exercise = runBlocking {
            db.catalogDao().activeExercises().first().first { it.name == "Жим DCIM" }
        }
        val path = exercise.imagePath
        assertTrue("путь фото записан", path != null)
        assertEquals(
            "фото лежит в каталоге приложения",
            exercisesDir(photosDir()).absolutePath,
            File(path!!).parentFile?.absolutePath,
        )
        assertTrue("файл фото существует", File(path).exists())
    }

    /** a2. Фото изменений сохраняется в папке приложения внутри DCIM; сетка и число фото обновлены. */
    @Test
    fun a2_changePhotoStoredInAppDcimFolder() {
        tapTab("Изменения")
        tapTagIndex(TAG_GROUP_ROW, 0)
        addGroupPhoto("gym_dcim_a2.png")

        val photo = runBlocking {
            db.changeDao().photosForGroupOnce(frontViewGroupId()).first()
        }
        assertEquals(
            "фото лежит в каталоге приложения",
            changesDir(photosDir()).absolutePath,
            File(photo.imagePath).parentFile?.absolutePath,
        )
        assertTrue("файл фото существует", File(photo.imagePath).exists())

        // Число фото в списке групп обновлено.
        tapTag(TAG_BACK)
        displayed("Изменения")
        countText("1 фото", 1)
    }

    /** a3. «Удалить» в сетке: строка исчезает, файл убирается, число фото обновлено. */
    @Test
    fun a3_deleteChangePhotoRemovesRowAndFile() {
        tapTab("Изменения")
        tapTagIndex(TAG_GROUP_ROW, 0)
        countTag(TAG_PHOTO, 1)
        val path = runBlocking {
            db.changeDao().photosForGroupOnce(frontViewGroupId()).first().imagePath
        }

        // Долгий тап выделяет фото, «Удалить» — подтверждение.
        longPressTag(TAG_PHOTO)
        tapTag(TAG_DELETE)
        tapTag(TAG_DELETE_CONFIRM)

        countTag(TAG_PHOTO, 0)
        assertTrue(
            "строка фото удалена",
            runBlocking { db.changeDao().photosForGroupOnce(frontViewGroupId()) }.isEmpty(),
        )
        assertFalse("файл фото удалён", File(path).exists())

        tapTag(TAG_BACK)
        countText("0 фото", 4)
    }

    /** a4. Строка фото с отсутствующим файлом исчезает при открытии группы. */
    @Test
    fun a4_groupOpenRemovesRowsWithoutFile() {
        tapTab("Изменения")
        tapTagIndex(TAG_GROUP_ROW, 1)
        addGroupPhoto("gym_dcim_a4.png")
        val path = runBlocking {
            db.changeDao().photosForGroupOnce(rearViewGroupId()).first().imagePath
        }
        deletePickedPhoto()
        // Файл удалён вне приложения: строка живёт только до открытия группы.
        assertTrue(File(path).delete())

        tapTag(TAG_BACK)
        tapTagIndex(TAG_GROUP_ROW, 1)

        countTag(TAG_PHOTO, 0)
        assertTrue(
            "строка фото с отсутствующим файлом удалена",
            runBlocking { db.changeDao().photosForGroupOnce(rearViewGroupId()) }.isEmpty(),
        )
        tapTag(TAG_BACK)
        countText("0 фото", 4)
    }

    /** a5. «Удалить фото» упражнения: путь пустой, файл убран, карточка показывает заглушку. */
    @Test
    fun a5_formDeletePhotoRemovesFileAndPath() {
        tapTab("Мышцы")
        openArea("Спина")
        tapTag(TAG_ADD_EXERCISE)
        addFormPhoto("gym_dcim_a5.png")
        // Мышца нужна, чтобы новая запись появилась в списке области и карточку можно было открыть.
        tapTag(TAG_ADD_PRIMARY)
        displayed("Основная мышца")
        tapTagIndex(TAG_PICKER_ROW, 0)
        typeInto(TAG_FORM_NAME, "Разведение DCIM")
        tapTag(TAG_SAVE)
        displayed("Мышцы")

        // Карточка созданного упражнения со снимком.
        openArea("Руки")
        var idx = -1
        compose.waitUntil(30_000) {
            idx = textsOf(TAG_MUSCLE_ROW).indexOf("Разведение DCIM")
            idx >= 0
        }
        assertTrue("созданное упражнение в списке области", idx >= 0)
        tapTagIndex(TAG_MUSCLE_ROW, idx)
        photoPresent()

        val path = runBlocking {
            db.catalogDao().activeExercises().first().first { it.name == "Разведение DCIM" }.imagePath
        }
        assertTrue("путь фото записан", path != null)
        assertTrue("файл фото существует", File(path!!).exists())

        // Карандаш → форма → лист фото → «Удалить фото» → сохранение.
        tapTag(TAG_EDIT)
        tapTag(TAG_FORM_PHOTO)
        countTag(TAG_SHEET_DELETE_PHOTO, 1)
        tapTag(TAG_SHEET_DELETE_PHOTO)
        device.pressBack()
        tapTag(TAG_SAVE)
        photoAbsent()

        val updated = runBlocking {
            db.catalogDao().activeExercises().first().first { it.name == "Разведение DCIM" }
        }
        assertTrue("путь фото пустой", updated.imagePath == null)
        assertFalse("файл фото удалён", File(path).exists())
    }

    // ——— helpers ———

    /** Фото упражнения через галерею: выбор снимка, кадрирование, галочка — вырез в форму. */
    private fun addFormPhoto(fileName: String) {
        tapTag(TAG_FORM_PHOTO)
        displayed("Выбрать из галереи")
        tapTag(TAG_SHEET_GALLERY)
        pickFromGallery(fileName)
        compose.waitUntil(10_000) { compose.onNodeWithTag(com.gymtracker.ui.crop.TAG_CROP_FRAME).isDisplayed() }
        tapTag(com.gymtracker.ui.crop.TAG_CROP_CONFIRM)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(com.gymtracker.ui.crop.TAG_CROP_FRAME).fetchSemanticsNodes().isEmpty()
        }
        photoPresent()
        deletePickedPhoto()
    }

    /** Фото группы через галерею: лист источника, выбор снимка, копирование в каталог фото. */
    private fun addGroupPhoto(fileName: String) {
        countTag(TAG_PHOTO, 0)
        tapTag(TAG_ADD_PHOTO)
        displayed("Выбрать из галереи")
        tapTag(TAG_GALLERY)
        pickFromGallery(fileName)
        countTag(TAG_PHOTO, 1)
        deletePickedPhoto()
    }

    /** Id группы «Вид спереди» — первая предустановленная. */
    private fun frontViewGroupId(): Long = runBlocking {
        db.changeDao().groups().first().first { it.group.name == "Вид спереди" }.group.id
    }

    /** Id группы «Вид сзади» — вторая предустановленная. */
    private fun rearViewGroupId(): Long = runBlocking {
        db.changeDao().groups().first().first { it.group.name == "Вид сзади" }.group.id
    }

    /** Долгий тап по элементу с тегом: вход в режим выделения (E2a). */
    private fun longPressTag(tag: String) {
        compose.waitUntil(30_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        // longClick держит касание дольше таймаута долгого нажатия — onLongClick.
        compose.onNodeWithTag(tag).performGesture { longClick() }
    }

    /** Тексты узлов с тегом в порядке дерева (видимые элементы). */
    private fun textsOf(tag: String): List<String> =
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().map {
            it.config[SemanticsProperties.Text].joinToString()
        }
}