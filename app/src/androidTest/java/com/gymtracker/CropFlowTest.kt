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
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import com.gymtracker.camera.CaptureEngine
import com.gymtracker.camera.DeletedAfterCaptureEngine
import com.gymtracker.camera.FixedFileEngine
import com.gymtracker.data.FilePhotoWriter
import com.gymtracker.data.GalleryReader
import com.gymtracker.data.PhotoWriter
import com.gymtracker.data.ResolverGalleryReader
import com.gymtracker.di.AppContainer
import com.gymtracker.ui.GymApp
import com.gymtracker.ui.camera.TAG_CAMERA_BACK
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
import com.gymtracker.ui.exercise.TAG_FORM_BACK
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
import java.io.IOException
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

    /** Каталог фото упражнений: подпапка каталога фото приложения (Exercises). */
    private fun photosDir(): File = com.gymtracker.data.exercisesDir(
        com.gymtracker.data.resolvePhotosDir(
            context.getExternalFilesDir(android.os.Environment.DIRECTORY_DCIM),
            File(context.filesDir, "photos"),
        )
    )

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
    private fun startApp(
        engine: CaptureEngine = FixedFileEngine(shotFile),
        writer: PhotoWriter = FilePhotoWriter(),
        reader: GalleryReader = ResolverGalleryReader(),
    ) {
        shotFile.outputStream().use { out ->
            Bitmap.createBitmap(90, 60, Bitmap.Config.ARGB_8888)
                .compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val container = AppContainer(
            context,
            cameraEngine = engine,
            photoWriter = writer,
            galleryReader = reader,
        )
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

    /** Форма → лист источника фото (C3a) → экран съёмки (C3d) → сразу экран кадрирования. */
    private fun shoot() {
        tapTag(TAG_FORM_PHOTO)
        displayed("Снять фото камерой")
        tapTag(TAG_SHEET_CAMERA)
        displayed("Съёмка упражнения")
        compose.waitUntil(10_000) { compose.onNodeWithTag(TAG_CAMERA_SHUTTER).isDisplayed() }
        tapTag(TAG_CAMERA_SHUTTER)
        cropShown()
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
        val dir = photosDir()
        val file = dir.listFiles()?.maxByOrNull { it.lastModified() }
        if (file == null) fail("Вырез не сохранён в каталог фото приложения")
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file!!.absolutePath, opts)
        return opts.outWidth to opts.outHeight
    }

    /** Имена файлов каталога фото приложения. */
    private fun photoNames(): Set<String> =
        photosDir().listFiles()?.map { it.name }?.toSet() ?: emptySet()

    /** Размеры файла, добавленного в каталог фото после кадрирования (файлы прошлых
     * тестов имеют те же 80×60, поэтому берётся только новый файл). */
    private fun addedPhotoSize(before: Set<String>): Pair<Int, Int> {
        val added = photoNames() - before
        if (added.size != 1) fail("Кадрирование добавило в каталог фото не один файл: $added")
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(File(photosDir(), added.first()).absolutePath, opts)
        return opts.outWidth to opts.outHeight
    }

    /** a1. Галочка: рамка по умолчанию — 4:3 по центру, вырез сохраняется в форму, экран закрывается. */
    @Test
    fun a1_cropConfirmSavesCutIntoForm() {
        startApp()
        openForm()
        shoot()
        cropShown()

        // Рамка по умолчанию для снимка 3:2: по высоте 75 % показа,
        // по ширине 4:3 (8/9 от высоты рамки) и центрирована.
        val image = bounds(TAG_CROP_IMAGE)
        val frame = bounds(TAG_CROP_FRAME)
        assertIsClose(frame.height, image.height * 3f / 4f, "высота рамки — 75 % показа")
        assertIsClose(frame.width, image.width * 2f / 3f, "ширина рамки в пропорции 4:3")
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
        assertEquals(60, width)
        assertEquals(45, height)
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
        val photosBefore = photosDir().listFiles()?.size ?: 0
        startApp()
        openForm()
        shoot()
        cropShown()

        tapTag(TAG_CROP_BACK)

        displayed("Новое упражнение")
        photoAbsent()
        check(!shotFile.exists(), "снимок удалён из каталога съёмки")
        assertEquals(photosBefore, photosDir().listFiles()?.size ?: 0)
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
        // Рамка по умолчанию не заполняет показ: закреплённый угол на 7/8 высоты показа.
        assertIsClose(after.bottom, image.top + image.height * 7f / 8f, "закреплённый угол внутри показа")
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
        // Строка появляется после записи в Room на фоновом потоке: индекс ждать, а не снимать.
        var idx = -1
        compose.waitUntil(30_000) {
            idx = textsOf(TAG_MUSCLE_ROW).indexOf("Кадрирование")
            idx >= 0
        }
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

    /** g7. Миниатюры в списке мышц: одна пропорция 4:3 у посевных строк и у строки созданного упражнения. */
    @Test
    fun g7_listMiniaturIsFourThree() {
        startApp()
        tapTab("Мышцы")

        // Посевные строки области «Спина».
        openArea("Спина")
        checkAreaThumbs("Спина")

        // Строка «Кадрирование» из f6 — она в области «Руки» (основная мышца «Бицепс»):
        // миниатюра именно этого выреза, созданного кадрированием.
        openArea("Руки")
        var idx = -1
        compose.waitUntil(30_000) {
            idx = textsOf(TAG_MUSCLE_ROW).indexOf("Кадрирование")
            idx >= 0
        }
        if (idx < 0) fail("«Кадрирование» не в списке области «Руки»")
        compose.onAllNodesWithTag(TAG_MUSCLE_ROW)[idx].performScrollTo()
        val thumb = compose.onAllNodesWithTag(TAG_EXERCISE_THUMB, useUnmergedTree = true)[idx]
        val b = thumb.getBoundsInRoot()
        val width = b.right.value - b.left.value
        val height = b.bottom.value - b.top.value
        check(width > height, "миниатюра созданного упражнения шире высоты")
        check(isFourThree(width, height), "миниатюра созданного упражнения в пропорции 4:3")
    }

    /** Все миниатюры открытой области: пропорция 4:3, ширина больше высоты. */
    private fun checkAreaThumbs(area: String) {
        val thumbs = compose.onAllNodesWithTag(TAG_EXERCISE_THUMB, useUnmergedTree = true)
        val count = thumbs.fetchSemanticsNodes().size
        check(count > 0, "миниатюры в области «$area» найдены")
        for (i in 0 until count) {
            val b = thumbs.get(i).getBoundsInRoot()
            val width = b.right.value - b.left.value
            val height = b.bottom.value - b.top.value
            check(width > height, "миниатюра области «$area» шире высоты")
            check(isFourThree(width, height), "миниатюра области «$area» в пропорции 4:3")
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

        // Вырез снимка галереи 90×60 — рамка по умолчанию (75 % показа) даёт тот же
        // 4:3: новый файл 60×45.
        val (width, height) = addedPhotoSize(before)
        assertEquals(60, width)
        assertEquals(45, height)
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
        BitmapFactory.decodeFile(File(photosDir(), added.first()).absolutePath, opts)
        assertEquals(60, opts.outWidth)
        assertEquals(45, opts.outHeight)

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

    /** n14. Рамка растянута к закреплённому углу до минимума: вырез меньше целой единицы 4:3, экран показывает причину, выход удаляет временный файл. */
    @Test
    fun n14_tinyPhotoShowsTooSmallAndExitDeletesTemp() {
        startApp()
        openForm()

        tapTag(TAG_FORM_PHOTO)
        tapTag(TAG_SHEET_GALLERY)
        pickFromGallery("gym_crop_tiny.png", width = 20, height = 15)
        cropShown()

        val before = bounds(TAG_CROP_FRAME)
        // Тяга за левый верхний угол к правому нижнему: тяга длиннее рамки,
        // она упор в минимум; начало жеста в 94 px от края, вне зоны системного
        // жеста «назад».
        dragCenter(TAG_CROP_HANDLE_TOP_LEFT, 600, 600)
        val after = bounds(TAG_CROP_FRAME)
        check(after.width < before.width - 20f / density, "рамка сужена")

        tapTag(TAG_CROP_CONFIRM)
        displayed("Вырез слишком мал")

        tapTag(TAG_CROP_BACK)
        displayed("Новое упражнение")
        photoAbsent()
        val cache = File(context.cacheDir, "gallery").listFiles()
        check(cache == null || cache.isEmpty(), "временный каталог галереи пуст")
    }

    /** o15. Запись выреза не удалась: экран показывает отказ, форма остаётся без фото. */
    @Test
    fun o15_writeFailureShowsMessageAndFormStays() {
        startApp(writer = FailingWriter())
        openForm()
        shoot()
        cropShown()
        val before = photoNames()

        tapTag(TAG_CROP_CONFIRM)
        displayed("Вырез не записан")

        tapTag(TAG_CROP_BACK)
        displayed("Новое упражнение")
        photoAbsent()
        check(photoNames() == before, "отказ записи не добавил файл в каталог фото")
    }

    /** p16. Поток выбранного снимка не читается: лист закрывается, форма остаётся, сообщается о сбое копирования. */
    @Test
    fun p16_galleryReadFailureShowsSnackbarAndFormStays() {
        startApp(reader = FailingReader())
        openForm()

        tapTag(TAG_FORM_PHOTO)
        tapTag(TAG_SHEET_GALLERY)
        pickFromGallery("gym_crop_readfail.png")

        displayed("Снимок из галереи не скопирован")
        displayed("Новое упражнение")
        photoAbsent()
        val cache = File(context.cacheDir, "gallery").listFiles()
        check(cache == null || cache.isEmpty(), "временный каталог галереи пуст")
        deletePickedPhoto()
    }

    /** q17. Форма снимается со стека во время копирования снимка: временный файл удаляется, кадрирование не открывается. */
    @Test
    fun q17_formGoneDuringCopyDeletesTempFile() {
        startApp(reader = SlowReader(3000))
        openForm()

        tapTag(TAG_FORM_PHOTO)
        tapTag(TAG_SHEET_GALLERY)
        // Поток держится 3 секунды: «← Форма» нажимается в середине копирования.
        pickFromGallery("gym_crop_big.png")
        tapTag(TAG_FORM_BACK)

        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(TAG_CROP_FRAME).fetchSemanticsNodes().isEmpty()
        }
        displayed("Мышцы")
        // Копия пришла уже снятой со стека форме: файл удаляется, каталог освобождается.
        compose.waitUntil(10_000) {
            File(context.cacheDir, "gallery").listFiles()?.isEmpty() != false
        }
    }

    /** r18. Снимок удаляется сразу после съёмки: экран кадрирования сообщает, что снимок не найден. */
    @Test
    fun r18_missingShotFileShowsNotFound() {
        startApp(engine = DeletedAfterCaptureEngine(shotFile))
        openForm()

        tapTag(TAG_FORM_PHOTO)
        displayed("Снять фото камерой")
        tapTag(TAG_SHEET_CAMERA)
        displayed("Съёмка упражнения")
        compose.waitUntil(10_000) { compose.onNodeWithTag(TAG_CAMERA_SHUTTER).isDisplayed() }
        tapTag(TAG_CAMERA_SHUTTER)

        // Снимок открылся кадрированием, но файла нет: рамка не показывается,
        // экран сразу сообщает причину.
        displayed("Снимок не найден")

        tapTag(TAG_CROP_BACK)
        displayed("Новое упражнение")
        photoAbsent()
    }

    /** s19. Содержимое выреза — зона рамки: рамка растянута за угол, средний цвет выреза совпадает с фрагментом снимка под рамкой. */
    @Test
    fun s19_savedCropContentMatchesFrame() {
        val pattern = File(File(context.cacheDir, "camera"), "pattern_shot.png")
        // Снимок вертикальный (300×400, пропорция 0.75): область показа
        // заметнее уже по ширине, чем высота по фото — показ обязан
        // оставаться в пропорции фото, иначе доли рамки и вырез расходятся.
        writePatternShot(pattern, width = 300, height = 400)
        startApp(engine = FixedFileEngine(pattern))
        openForm()
        shoot()
        cropShown()

        // Рамку растягиваем за левый верхний угол к правому нижнему: размер
        // рамки меняется, проверка ловит сдвиг выреза при изменении размера.
        dragCenter(TAG_CROP_HANDLE_TOP_LEFT, 100, 100)
        val image = bounds(TAG_CROP_IMAGE)
        val frame = bounds(TAG_CROP_FRAME)
        val before = photoNames()

        // Бокс показа — строго в пропорции снимка 3:4: доли рамки равны
        // долям снимка. Округление даёт остаток ≤ 2 px по модулю, dp-округление
        // добавляет ~3 px — допуск 8 dp², сломанный бокс (весь экран) не проходит.
        check(abs(image.width * 4f - image.height * 3f) <= 8f, "бокс показа в пропорции снимка")

        tapTag(TAG_CROP_CONFIRM)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(TAG_CROP_FRAME).fetchSemanticsNodes().isEmpty()
        }
        photoPresent()

        val added = photoNames() - before
        check(added.size == 1, "кадрирование добавило ровно один файл в каталог фото")
        val saved = BitmapFactory.decodeFile(File(photosDir(), added.first()).absolutePath)
        if (saved == null) fail("вырез не расшифровывается")

        // Доли рамки в показе снимка = доли выреза в исходном снимке 300×400;
        // средний цвет градиента задаётся центром выреза, сдвиг по вертикали
        // меняет значение зелёного канала заметно сильнее допуска измерений.
        val fx = (frame.left - image.left) / image.width
        val fy = (frame.top - image.top) / image.height
        val fw = frame.width / image.width
        val fh = frame.height / image.height
        val pixels = saved.width.toLong() * saved.height
        var red = 0L
        var green = 0L
        for (x in 0 until saved.width) {
            for (y in 0 until saved.height) {
                val c = saved.getPixel(x, y)
                red += Color.red(c)
                green += Color.green(c)
            }
        }
        val avgRed = red.toDouble() / pixels
        val avgGreen = green.toDouble() / pixels
        val expectedRed = (fx + fw / 2f) * 300 * 255 / 299
        val expectedGreen = (fy + fh / 2f) * 400 * 255 / 399
        check(abs(avgRed - expectedRed) <= 6, "вырез по горизонтали в зоне рамки: ожидалось $expectedRed, получено $avgRed")
        check(abs(avgGreen - expectedGreen) <= 6, "вырез по вертикали в зоне рамки: ожидалось $expectedGreen, получено $avgGreen")
    }

    /** s20. Крупный снимок (1920×2560): вырез проверяется на снимке, расшифрованном в половинном размере — путь downsampling. */
    @Test
    fun s20_savedCropContentMatchesFrameLargeShot() {
        val pattern = File(File(context.cacheDir, "camera"), "pattern_shot.png")
        // Длинная сторона 2560: снимок расшифровывается в 960×1280, масштаб 0.5
        // связывает доли рамки полного снимка с вырезом в половинном.
        writePatternShot(pattern, width = 1920, height = 2560)
        startApp(engine = FixedFileEngine(pattern))
        openForm()
        shoot()
        cropShown()

        dragCenter(TAG_CROP_HANDLE_TOP_LEFT, 100, 100)
        val image = bounds(TAG_CROP_IMAGE)
        val frame = bounds(TAG_CROP_FRAME)
        val before = photoNames()

        tapTag(TAG_CROP_CONFIRM)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(TAG_CROP_FRAME).fetchSemanticsNodes().isEmpty()
        }
        photoPresent()

        val added = photoNames() - before
        check(added.size == 1, "кадрирование добавило ровно один файл в каталог фото")
        val saved = BitmapFactory.decodeFile(File(photosDir(), added.first()).absolutePath)
        if (saved == null) fail("вырез не расшифровывается")

        val fx = (frame.left - image.left) / image.width
        val fy = (frame.top - image.top) / image.height
        val fw = frame.width / image.width
        val fh = frame.height / image.height
        val pixels = saved.width.toLong() * saved.height
        var red = 0L
        var green = 0L
        for (x in 0 until saved.width) {
            for (y in 0 until saved.height) {
                val c = saved.getPixel(x, y)
                red += Color.red(c)
                green += Color.green(c)
            }
        }
        val avgRed = red.toDouble() / pixels
        val avgGreen = green.toDouble() / pixels
        val expectedRed = (fx + fw / 2f) * 1920 * 255 / 1919
        val expectedGreen = (fy + fh / 2f) * 2560 * 255 / 2559
        check(abs(avgRed - expectedRed) <= 6, "вырез по горизонтали в зоне рамки: ожидалось $expectedRed, получено $avgRed")
        check(abs(avgGreen - expectedGreen) <= 6, "вырез по вертикали в зоне рамки: ожидалось $expectedGreen, получено $avgGreen")
    }

    /** s21. Крупный ландшафтный снимок (2560×1920) и рамка по умолчанию: сторона рамки 1920 px,
     * вырез обязан остаться в зоне рамки, а не срезаться ограничением целевого размера. */
    @Test
    fun s21_defaultFrameOnLargeLandscapeShotCropsWholeFrame() {
        val pattern = File(File(context.cacheDir, "camera"), "pattern_shot.png")
        // Длинная сторона 2560: снимок расшифровывается в 1280×960, масштаб 0.5.
        writePatternShot(pattern, width = 2560, height = 1920)
        startApp(engine = FixedFileEngine(pattern))
        openForm()
        shoot()
        cropShown()

        val image = bounds(TAG_CROP_IMAGE)
        val frame = bounds(TAG_CROP_FRAME)
        val before = photoNames()

        tapTag(TAG_CROP_CONFIRM)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(TAG_CROP_FRAME).fetchSemanticsNodes().isEmpty()
        }
        photoPresent()

        val added = photoNames() - before
        check(added.size == 1, "кадрирование добавило ровно один файл в каталог фото")
        val saved = BitmapFactory.decodeFile(File(photosDir(), added.first()).absolutePath)
        if (saved == null) fail("вырез не расшифровывается")

        // Рамка 1920×1440 px полного снимка при масштабе 0.5: вырез обязан
        // остаться зоной рамки целиком, а не срезаться целевым размером.
        // Округление dp рамки даёт единицу 239–240, вырез 956–960 на 717–720.
        check(abs(saved.width - 960) <= 4 && abs(saved.height - 720) <= 3,
            "вырез = зона рамки целиком (960×720), получено ${saved.width}×${saved.height}")
        check(saved.width * 3 == saved.height * 4, "пропорция выреза 4:3")

        val fx = (frame.left - image.left) / image.width
        val fy = (frame.top - image.top) / image.height
        val fw = frame.width / image.width
        val fh = frame.height / image.height
        val pixels = saved.width.toLong() * saved.height
        var red = 0L
        var green = 0L
        for (x in 0 until saved.width) {
            for (y in 0 until saved.height) {
                val c = saved.getPixel(x, y)
                red += Color.red(c)
                green += Color.green(c)
            }
        }
        val avgRed = red.toDouble() / pixels
        val avgGreen = green.toDouble() / pixels
        val expectedRed = (fx + fw / 2f) * 2560 * 255 / 2559
        val expectedGreen = (fy + fh / 2f) * 1920 * 255 / 1919
        check(abs(avgRed - expectedRed) <= 6, "вырез по горизонтали в зоне рамки: ожидалось $expectedRed, получено $avgRed")
        check(abs(avgGreen - expectedGreen) <= 6, "вырез по вертикали в зоне рамки: ожидалось $expectedGreen, получено $avgGreen")
    }
    private class SlowReader(private val millis: Long) : GalleryReader {
        override fun read(resolver: ContentResolver, uri: Uri): ByteArray {
            val bytes = requireNotNull(resolver.openInputStream(uri)) { "Поток снимка не открылся" }
                .use { it.readBytes() }
            Thread.sleep(millis)
            return bytes
        }
    }

    private class FailingWriter : PhotoWriter {
        override fun write(target: File, bitmap: Bitmap): Boolean = false
    }

    private class FailingReader : GalleryReader {
        override fun read(resolver: ContentResolver, uri: Uri): ByteArray =
            throw IOException("Поток снимка не читается")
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

    /** Снимок для проверки содержимого выреза: градиент, каналы = координаты пикселя;
     * средний цвет фрагмента под рамкой меняется при любом сдвиге выреза. */
    private fun writePatternShot(file: File, width: Int = 400, height: Int = 300) {
        File(file.parent).mkdirs()
        val shot = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (x in 0 until width) {
            for (y in 0 until height) {
                shot.setPixel(x, y, Color.rgb(x * 255 / (width - 1), y * 255 / (height - 1), 200))
            }
        }
        file.outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
        shot.recycle()
    }
}
