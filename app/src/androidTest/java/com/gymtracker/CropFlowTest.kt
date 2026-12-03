package com.gymtracker

import androidx.compose.ui.test.filter
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.gymtracker.camera.FixedFileEngine
import com.gymtracker.di.AppContainer
import com.gymtracker.ui.GymApp
import com.gymtracker.ui.camera.TAG_CAMERA_BACK
import com.gymtracker.ui.camera.TAG_CAMERA_CONFIRM
import com.gymtracker.ui.camera.TAG_CAMERA_SHUTTER
import com.gymtracker.ui.components.TAG_EXERCISE_THUMB
import com.gymtracker.ui.crop.TAG_CROP_BACK
import com.gymtracker.ui.crop.TAG_CROP_CONFIRM
import com.gymtracker.ui.crop.TAG_CROP_FRAME
import com.gymtracker.ui.exercise.TAG_ADD_PRIMARY
import com.gymtracker.ui.exercise.TAG_PICKER_ROW
import com.gymtracker.ui.crop.TAG_CROP_HANDLE_TOP_LEFT
import com.gymtracker.ui.crop.TAG_CROP_IMAGE
import com.gymtracker.ui.crop.TAG_CROP_RETAKE
import com.gymtracker.ui.exercise.TAG_CARD_BACK
import com.gymtracker.ui.exercise.TAG_CARD_PHOTO
import com.gymtracker.ui.exercise.TAG_FORM_NAME
import com.gymtracker.ui.exercise.TAG_FORM_PHOTO
import com.gymtracker.ui.exercise.TAG_SAVE
import com.gymtracker.ui.exercise.TAG_SHEET_GALLERY
import com.gymtracker.ui.exercise.TAG_SHEET_CAMERA
import com.gymtracker.ui.muscles.TAG_ADD_EXERCISE
import com.gymtracker.ui.muscles.TAG_MUSCLE_ROW
import com.gymtracker.settings.ThemeMode
import com.gymtracker.ui.theme.GymTrackerTheme
import com.gymtracker.util.PHOTO_MAX_LONG_SIDE
import java.io.File
import kotlin.math.abs
import org.junit.FixMethodOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Автотесты кадрирования C3e: снимок камеры → экран кадрирования → вырез в форму.
 *
 * Камера эмулятора в тесте не снимает: движок съёмки подменяется фиксированным
 * файлом 90×60 (пропорция 3:2), и экран кадрирования получает его по тому же
 * пути, что даёт настоящая съёмка. Снимок готовится перед каждым тестом:
 * подтверждение и отмена удаляют файл из каталога съёмки.
 *
 * Рамка задаётся долями показа, её границы читаются по testTag рамки и показа
 * снимка; проверки пропорции идут в dp и допускают 2 dp округления. Вырез
 * читается по сохранённому файлу в каталоге фото приложения.
 *
 * Сценарии: галочка сохраняет вырез пропорции 4:3 в форму и закрывает экран,
 * крестик возвращает съёмку и отбрасывает снимок, «← Форма» выходит без выреза,
 * перетаскивание двигает рамку внутри снимка, растягивание за угол уменьшает
 * рамку к закреплённому углу, форма/карточка/миниатюра показывают одну
 * пропорцию 4:3.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class CropFlowTest : FlowTestBase(createComposeRule()) {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val density = context.resources.displayMetrics.density

    /** Подготовленный снимок движка: файл готовится перед каждым тестом, кадрирование его удаляет. */
    private val shotFile = File(context.cacheDir, "camera").let { dir ->
        dir.mkdirs()
        File(dir, "test_shot.png").apply {
            outputStream().use { out ->
                Bitmap.createBitmap(90, 60, Bitmap.Config.ARGB_8888)
                    .compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }
    }

    /** Запустить приложение с фиксированным движком съёмки и подготовить снимок. */
    private fun startApp() {
        shotFile.outputStream().use { out ->
            Bitmap.createBitmap(90, 60, Bitmap.Config.ARGB_8888)
                .compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val container = AppContainer(context, cameraEngine = FixedFileEngine(shotFile))
        compose.setContent {
            GymTrackerTheme(ThemeMode.SYSTEM) {
                GymApp(container)
            }
        }
    }

    /** Форма нового упражнения (C2): область мышц и кнопка добавления. */
    private fun openForm() {
        tapTab("Мышцы")
        openArea("Спина")
        tapTag(TAG_ADD_EXERCISE)
        displayed("Новое упражнение")
        photoAbsent()
    }

    /** Форма → лист источника фото (C3a) → экран съёмки (C3d) → снимок. */
    private fun shoot() {
        tapTag(TAG_FORM_PHOTO)
        displayed("Снять фото камерой")
        tapTag(TAG_SHEET_CAMERA)
        displayed("Съёмка упражнения")
        compose.waitUntil(10_000) { compose.onNodeWithTag(TAG_CAMERA_SHUTTER).isDisplayed() }
        tapTag(TAG_CAMERA_SHUTTER)
        compose.waitUntil(10_000) {
            compose.onNodeWithContentDescription("Снятый снимок").isDisplayed()
        }
        tapTag(TAG_CAMERA_CONFIRM)
    }

    /** Экран кадрирования открыт: рамка видна. */
    private fun cropShown() {
        displayed("Кадрирование")
        compose.waitUntil(10_000) { compose.onNodeWithTag(TAG_CROP_FRAME).isDisplayed() }
    }

    /** Границы узла в dp как числа: сравнения пропорций идут в Float. */
    private class RectF(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width get() = right - left
        val height get() = bottom - top
    }

    /** Границы узла с тегом в dp; неразбитое дерево нужно внутри кликабельной строки. */
    private fun bounds(tag: String, merged: Boolean = false): RectF {
        val b = compose.onNodeWithTag(tag, useUnmergedTree = merged).getBoundsInRoot()
        return RectF(b.left.value, b.top.value, b.right.value, b.bottom.value)
    }

    /** Пропорция 4:3 по границам: ширина больше высоты, допуск 2 dp на округление. */
    private fun isFourThree(width: Float, height: Float): Boolean =
        abs(width * 3f - height * 4f) <= 2f

    /** Перетаскивание от центра узла: жест снимается по границам узла с тегом. */
    private fun dragCenter(tag: String, dxPx: Int, dyPx: Int) {
        val b = bounds(tag)
        val x = ((b.left + b.right) / 2f * density).toInt()
        val y = ((b.top + b.bottom) / 2f * density).toInt()
        device.swipe(x, y, x + dxPx, y + dyPx, 5)
    }

    /** Вырез, сохранённый в каталог фото приложения: размеры последнего файла. */
    private fun savedPhotoSize(): Pair<Int, Int> {
        val dir = File(context.filesDir, "photos")
        val file = dir.listFiles()?.maxByOrNull { it.lastModified() }
        if (file == null) fail("Вырез не сохранён в каталог фото приложения")
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file!!.absolutePath, opts)
        return opts.outWidth to opts.outHeight
    }

    /** Имена файлов каталога фото приложения. */
    private fun photoNames(): Set<String> =
        File(context.filesDir, "photos").listFiles()?.map { it.name }?.toSet() ?: emptySet()

    /** Размеры файла, добавленного в каталог фото после кадрирования (файлы прошлых
     * тестов имеют те же 80×60, поэтому берётся только новый файл). */
    private fun addedPhotoSize(before: Set<String>): Pair<Int, Int> {
        val added = photoNames() - before
        if (added.size != 1) fail("Кадрирование добавило в каталог фото не один файл: $added")
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(File(File(context.filesDir, "photos"), added.first()).absolutePath, opts)
        return opts.outWidth to opts.outHeight
    }

    /** a1. Галочка: рамка по умолчанию — 4:3 по центру, вырез сохраняется в форму, экран закрывается. */
    @Test
    fun a1_cropConfirmSavesCutIntoForm() {
        startApp()
        openForm()
        shoot()
        cropShown()

        // Рамка по умолчанию для снимка 3:2: по высоте заполняет показ,
        // по ширине 4:3 (8/9 показа) и центрирована.
        val image = bounds(TAG_CROP_IMAGE)
        val frame = bounds(TAG_CROP_FRAME)
        assertIsClose(frame.height, image.height, "высота рамки заполняет показ")
        assertIsClose(frame.width, image.width * 8f / 9f, "ширина рамки в пропорции 4:3")
        assertIsClose((frame.left + frame.right) / 2f, (image.left + image.right) / 2f, "рамка центрирована")

        tapTag(TAG_CROP_CONFIRM)

        // Экран кадрирования закрыт, путь выреза лёг в форму: сохранение идёт на
        // фоновом потоке, файл проверяется после признака закрытого экрана.
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(TAG_CROP_FRAME).fetchSemanticsNodes().isEmpty()
        }
        photoPresent()
        displayed("Новое упражнение")

        // Вырез сохранён в каталог фото: пропорция 4:3, длинная сторона в пределе.
        val (width, height) = savedPhotoSize()
        assertEquals(80, width)
        assertEquals(60, height)
        check(width * 3 == height * 4, "вырез в пропорции 4:3")
        check(maxOf(width, height) <= PHOTO_MAX_LONG_SIDE, "длинная сторона выреза в пределе 1280 px")

        // Снимок из каталога съёмки удалён после выреза.
        check(!shotFile.exists(), "снимок удалён из каталога съёмки")
    }

    /** b2. Крестик на кадрировании: снимок отбрасывается, съёмка начинается заново, фото формы не появляется. */
    @Test
    fun b2_cropRetakeDiscardsShotAndRestartsCapture() {
        startApp()
        openForm()
        shoot()
        cropShown()

        tapTag(TAG_CROP_RETAKE)

        // Съёмка открылась новым превью, кадрирование закрыто.
        compose.waitUntil(10_000) { compose.onNodeWithTag(TAG_CAMERA_SHUTTER).isDisplayed() }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(TAG_CROP_FRAME).fetchSemanticsNodes().isEmpty()
        }
        check(!shotFile.exists(), "снимок удалён из каталога съёмки")

        // Выход из съёмки: форма без фото.
        tapTag(TAG_CAMERA_BACK)
        displayed("Новое упражнение")
        photoAbsent()
    }

    /** c3. «← Форма» на кадрировании: выход без выреза, снимок отбрасывается, форма остаётся без фото. */
    @Test
    fun c3_backFromCropKeepsFormWithoutPhoto() {
        // Число вырез до кадрирования: в этом тесте вырез не создаётся, поэтому
        // после выхода число файлов каталога фото то же.
        val photosBefore = File(context.filesDir, "photos").listFiles()?.size ?: 0
        startApp()
        openForm()
        shoot()
        cropShown()

        tapTag(TAG_CROP_BACK)

        displayed("Новое упражнение")
        photoAbsent()
        check(!shotFile.exists(), "снимок удалён из каталога съёмки")
        assertEquals(photosBefore, File(context.filesDir, "photos").listFiles()?.size ?: 0)
    }

    /** d4. Перетаскивание тела рамки: рамка двигается внутрь снимка, размер и пропорция не меняются. */
    @Test
    fun d4_frameDragMovesInsideImage() {
        startApp()
        openForm()
        shoot()
        cropShown()

        val before = bounds(TAG_CROP_FRAME)
        val image = bounds(TAG_CROP_IMAGE)
        // Толкать рамку вправо на 40 px: рамка уже у центра, место есть.
        dragCenter(TAG_CROP_FRAME, 40, 0)
        val after = bounds(TAG_CROP_FRAME)

        assertIsClose(after.width, before.width, "ширина рамки не изменилась")
        assertIsClose(after.height, before.height, "высота рамки не изменилась")
        check(after.left > before.left + 20f / density, "рамка сдвинута вправо")
        assertIsClose(after.right - before.right, after.left - before.left, "рамка сдвинулась целиком")
        check(after.left >= image.left - 2f && after.right <= image.right + 2f, "рамка осталась внутри показа")
    }

    /** e5. Растягивание за угол: рамка уменьшается к закреплённому противоположному углу, 4:3 сохраняется. */
    @Test
    fun e5_cornerDragShrinksFrameToFixedCorner() {
        startApp()
        openForm()
        shoot()
        cropShown()

        val image = bounds(TAG_CROP_IMAGE)
        val before = bounds(TAG_CROP_FRAME)

        // Тянем левый верхний угол вправо и вниз: правый нижний угол стоит.
        dragCenter(TAG_CROP_HANDLE_TOP_LEFT, 120, 120)
        val after = bounds(TAG_CROP_FRAME)

        check(after.width < before.width - 20f / density, "рамка сужена по ширине")
        check(after.height < before.height - 20f / density, "рамка сужена по высоте")
        check(isFourThree(after.width, after.height), "рамка осталась в пропорции 4:3")
        assertIsClose(after.right, before.right, "правый край рамки остался")
        assertIsClose(after.bottom, before.bottom, "нижний край рамки остался")
        assertIsClose(after.bottom, image.bottom, "закреплённый угол у края показа")
    }

    /** f6. Фото в форме и карточке — одна пропорция 4:3. */
    @Test
    fun f6_formAndCardPhotoBlocksAreFourThree() {
        startApp()
        openForm()
        shoot()
        cropShown()
        tapTag(TAG_CROP_CONFIRM)

        // Ждать закрытия кадрирования: сохранение идёт на фоновом потоке.
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(TAG_CROP_FRAME).fetchSemanticsNodes().isEmpty()
        }
        // Блок фото в форме: 4:3, ширина больше высоты.
        val form = bounds(TAG_FORM_PHOTO)
        check(form.width > form.height, "блок фото формы шире высоты")
        check(isFourThree(form.width, form.height), "блок фото формы в пропорции 4:3")

        // Сохранить упражнение и открыть карточку «Кадрирование»: та же пропорция.
        // Упражнение создаём с выбранной основной мышцей: без неё строки в
        // области «Мышцы» нет. «Бицепс» — первый в списке выбора, область «Руки».
        tapTag(TAG_ADD_PRIMARY)
        displayed("Основная мышца")
        tapTagIndex(TAG_PICKER_ROW, 0)
        typeInto(TAG_FORM_NAME, "Кадрирование")
        tapTag(TAG_SAVE)
        displayed("Мышцы")
        openArea("Руки")
        val idx = textsOf(TAG_MUSCLE_ROW).indexOf("Кадрирование")
        if (idx < 0) fail("Созданное упражнение не в списке области «Руки»")
        tapTagIndex(TAG_MUSCLE_ROW, idx)
        displayed("История упражнения")
        photoPresent()
        val card = bounds(TAG_CARD_PHOTO)
        check(card.width > card.height, "блок фото карточки шире высоты")
        check(isFourThree(card.width, card.height), "блок фото карточки в пропорции 4:3")
        tapTag(TAG_CARD_BACK)
        displayed("Мышцы")
    }

    /** g7. Миниатюры в списке мышц: одна пропорция 4:3 у всех строк области. */
    @Test
    fun g7_listMiniaturIsFourThree() {
        startApp()
        tapTab("Мышцы")
        openArea("Спина")
        // Все миниатюры открытой области (посев и «Кадрирование» из f6): 4:3.
        val thumbs = compose.onAllNodesWithTag(TAG_EXERCISE_THUMB, useUnmergedTree = true)
        val count = thumbs.fetchSemanticsNodes().size
        check(count > 0, "миниатюры в списке найдены")
        for (i in 0 until count) {
            val node = thumbs.get(i)
            val b = node.getBoundsInRoot()
            val width = b.right.value - b.left.value
            val height = b.bottom.value - b.top.value
            check(width > height, "миниатюра шире высоты")
            check(isFourThree(width, height), "миниатюра в пропорции 4:3")
        }
    }

    /** h8. Выбор из галереи: снимок кадрируется тем же экраном, галочка сохраняет вырез в форму. */
    @Test
    fun h8_galleryPickedPhotoIsCroppedIntoForm() {
        startApp()
        openForm()
        val before = photoNames()

        tapTag(TAG_FORM_PHOTO)
        displayed("Выбрать из галереи")
        tapTag(TAG_SHEET_GALLERY)
        pickFromGallery("gym_crop_gallery.png")

        cropShown()
        tapTag(TAG_CROP_CONFIRM)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(TAG_CROP_FRAME).fetchSemanticsNodes().isEmpty()
        }
        photoPresent()
        displayed("Новое упражнение")
        deletePickedPhoto()

        // Вырез снимка галереи 90×60 — тот же 4:3 и тот же предел: новый файл 80×60.
        val (width, height) = addedPhotoSize(before)
        assertEquals(80, width)
        assertEquals(60, height)
        check(width * 3 == height * 4, "вырез в пропорции 4:3")

        // Временный снимок галереи удалён после выреза.
        val cache = File(context.cacheDir, "gallery").listFiles()
        check(cache == null || cache.isEmpty(), "временный каталог галереи пуст")
    }

    /** i9. Крестик на кадрировании снимка галереи: возврат в форму без фото, временный файл удалён. */
    @Test
    fun i9_galleryCropRetakeReturnsFormAndDeletesTemp() {
        startApp()
        openForm()

        tapTag(TAG_FORM_PHOTO)
        tapTag(TAG_SHEET_GALLERY)
        pickFromGallery("gym_crop_gallery_retake.png")
        cropShown()

        tapTag(TAG_CROP_RETAKE)

        // Камера не открывается: форма остаётся, фото нет.
        displayed("Новое упражнение")
        photoAbsent()
        val cache = File(context.cacheDir, "gallery").listFiles()
        check(cache == null || cache.isEmpty(), "временный каталог галереи пуст")
    }

    /** j10. «← Форма» на кадрировании снимка галереи: выход без выреза, временный файл удалён. */
    @Test
    fun j10_galleryCropBackKeepsFormAndDeletesTemp() {
        startApp()
        openForm()

        tapTag(TAG_FORM_PHOTO)
        tapTag(TAG_SHEET_GALLERY)
        pickFromGallery("gym_crop_gallery_back.png")
        cropShown()

        tapTag(TAG_CROP_BACK)

        displayed("Новое упражнение")
        photoAbsent()
        val cache = File(context.cacheDir, "gallery").listFiles()
        check(cache == null || cache.isEmpty(), "временный каталог галереи пуст")
    }

    /** k11. Системный «назад» на кадрировании снимка галереи: тот же выход без выреза. */
    @Test
    fun k11_galleryCropPhoneBackKeepsFormAndDeletesTemp() {
        startApp()
        openForm()

        tapTag(TAG_FORM_PHOTO)
        tapTag(TAG_SHEET_GALLERY)
        pickFromGallery("gym_crop_gallery_phoneback.png")
        cropShown()

        device.pressBack()

        displayed("Новое упражнение")
        photoAbsent()
        val cache = File(context.cacheDir, "gallery").listFiles()
        check(cache == null || cache.isEmpty(), "временный каталог галереи пуст")
    }

    /** l12. Выход во время сохранения блокируется: вырез доходит до формы, файл в каталоге один. */
    @Test
    fun l12_exitDuringSavingIsBlockedAndCutReachesForm() {
        startApp()
        openForm()
        val before = photoNames()
        shoot()
        cropShown()

        tapTag(TAG_CROP_CONFIRM)
        device.pressBack()

        // Сохранение не прерывается: экран остаётся, после сохранения вырез идёт в форму.
        photoPresent()
        displayed("Новое упражнение")

        val added = photoNames() - before
        check(added.size == 1, "кадрирование добавило ровно один файл в каталог фото")
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(File(File(context.filesDir, "photos"), added.first()).absolutePath, opts)
        assertEquals(80, opts.outWidth)
        assertEquals(60, opts.outHeight)

        val cache = File(context.cacheDir, "gallery").listFiles()
        check(cache == null || cache.isEmpty(), "временный каталог галереи пуст")
    }

    /** m13. Файл галереи без разметки снимка: экран показывает отказ, выход удаляет временный файл. */
    @Test
    fun m13_brokenGalleryPhotoShowsFailureAndExitDeletesTemp() {
        startApp()
        openForm()

        tapTag(TAG_FORM_PHOTO)
        tapTag(TAG_SHEET_GALLERY)
        pickBrokenGalleryPhoto("gym_crop_broken.png")

        // Кадрирование открывается и сразу показывает отказ.
        displayed("Снимок не расшифровывается")
        tapTag(TAG_CROP_BACK)

        displayed("Новое упражнение")
        photoAbsent()
        val cache = File(context.cacheDir, "gallery").listFiles()
        check(cache == null || cache.isEmpty(), "временный каталог галереи пуст")
    }

    private fun assertIsClose(actual: Float, expected: Float, what: String) {
        if (abs(actual - expected) > 2f) {
            fail("$what: ожидалось $expected, получено $actual")
        }
    }

    /** Проверка условия: `assert` на ART пуст, проверка обязана работать. */
    private fun check(condition: Boolean, what: String) {
        if (!condition) {
            fail(what)
        }
    }

    /** Тексты всех строк с тегом: индекс созданного упражнения берётся из самого списка. */
    private fun textsOf(tag: String): List<String> =
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().map {
            it.config[SemanticsProperties.Text].joinToString()
        }
}
