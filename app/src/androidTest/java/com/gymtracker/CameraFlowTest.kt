package com.gymtracker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import com.gymtracker.camera.CameraPermissionGate
import com.gymtracker.camera.FixedFileEngine
import com.gymtracker.camera.SystemCameraPermissionGate
import com.gymtracker.di.AppContainer
import com.gymtracker.ui.GymApp
import com.gymtracker.ui.camera.TAG_CAMERA_BACK
import com.gymtracker.ui.camera.TAG_CAMERA_CANCEL
import com.gymtracker.ui.camera.TAG_CAMERA_SETTINGS
import com.gymtracker.ui.camera.TAG_CAMERA_SHUTTER
import com.gymtracker.ui.crop.TAG_CROP_CONFIRM
import com.gymtracker.ui.crop.TAG_CROP_FRAME
import com.gymtracker.ui.crop.TAG_CROP_RETAKE
import com.gymtracker.ui.exercise.TAG_FORM_PHOTO
import com.gymtracker.ui.exercise.TAG_SHEET_CAMERA
import com.gymtracker.settings.ThemeMode
import com.gymtracker.ui.muscles.TAG_ADD_EXERCISE
import com.gymtracker.ui.theme.GymTrackerTheme
import java.io.File
import org.junit.FixMethodOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Автотесты экрана съёмки C3d: форма → лист источника фото → экран камеры.
 *
 * Камера эмулятора в тесте не снимает: движок съёмки подменяется фиксированным
 * файлом, и экран получает его по тому же пути, что даёт настоящая съёмка.
 * Разрешение CAMERA выдаётся до старта экрана; отказ проверяется подставным
 * шлюзом разрешения, который сразу отвечает отказом — системный диалог
 * разрешения проверяется ручной проверкой на эмуляторе.
 *
 * Экран подтверждения снимка удалён: после съёмки сразу открывается экран
 * кадрирования, и отбрасывание снимка делается его крестиком.
 *
 * Приложение строится на целевом контексте с подменённым движком, экран
 * рисуется напрямую: данные журнала в сценарии съёмки не нужны.
 *
 * Сценарии: съёмка сразу ведёт на кадрирование, галочка кадрирования сохраняет
 * вырез в форму; крестик кадрирования отбрасывает снимок и открывает съёмку
 * заново; отказ доступа даёт диалог с переходом в настройки и возвратом на
 * экран камеры; повторное открытие камеры даёт чистое превью.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class CameraFlowTest : FlowTestBase(createComposeRule()) {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** Подготовленный снимок движка: каталог съёмки, файл создается до первого тапа. */
    private val shotFile = File(context.cacheDir, "camera").let { dir ->
        dir.mkdirs()
        File(dir, "test_shot.png").apply {
            outputStream().use { out ->
                Bitmap.createBitmap(90, 60, Bitmap.Config.ARGB_8888)
                    .compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }
    }

    /** Подставной шлюз разрешения: разрешения нет, запрос получает отказ без системного диалога. */
    private val deniedPermissions = object : CameraPermissionGate {
        override fun isGranted(context: Context): Boolean = false

        override fun request(
            context: Context,
            launcher: ActivityResultLauncher<String>,
            onResult: (Boolean) -> Unit,
        ) {
            onResult(false)
        }
    }

    /** Подготовить снимок движка перед каждой съёмкой: кадрирование удаляет файл из каталога съёмки. */
    private fun prepareShot() {
        shotFile.outputStream().use { out ->
            Bitmap.createBitmap(90, 60, Bitmap.Config.ARGB_8888)
                .compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    /** Запустить приложение с фиксированным движком съёмки; снимок готовится перед стартом. */
    private fun startApp(
        cameraPermissions: CameraPermissionGate = SystemCameraPermissionGate,
    ) {
        prepareShot()
        val container = AppContainer(
            context,
            cameraEngine = FixedFileEngine(shotFile),
            cameraPermissions = cameraPermissions,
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

    /** Форма → лист источника фото (C3a) → экран съёмки (C3d). */
    private fun openCamera() {
        tapTag(TAG_FORM_PHOTO)
        displayed("Снять фото камерой")
        tapTag(TAG_SHEET_CAMERA)
        displayed("Съёмка упражнения")
    }

    /** Превью на экране камеры: над превью виден белый кружок съёмки. */
    private fun previewShown() {
        compose.waitUntil(10_000) { compose.onNodeWithTag(TAG_CAMERA_SHUTTER).isDisplayed() }
    }

    /** Съёмка: кружок съёмки, после него сразу экран кадрирования. */
    private fun shootToCrop() {
        tapTag(TAG_CAMERA_SHUTTER)
        compose.waitUntil(10_000) { compose.onNodeWithTag(TAG_CROP_FRAME).isDisplayed() }
    }

    /** Галочка кадрирования: снимок вырезается, путь выреза идёт в форму. */
    private fun confirmCrop() {
        tapTag(TAG_CROP_CONFIRM)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag(TAG_CROP_FRAME).fetchSemanticsNodes().isEmpty()
        }
    }

    /** Проверка условия: `assert` на ART пуст, проверка обязана работать. */
    private fun check(condition: Boolean, what: String) {
        if (!condition) {
            fail(what)
        }
    }

    /** Имена файлов каталога фото приложения. */
    private fun photoNames(): Set<String> =
        photosDir().listFiles()?.map { it.name }?.toSet() ?: emptySet()

    /** Каталог фото упражнений: подпапка каталога фото приложения (Exercises). */
    private fun photosDir(): File = com.gymtracker.data.exercisesDir(
        com.gymtracker.data.resolvePhotosDir(
            context.getExternalFilesDir(android.os.Environment.DIRECTORY_DCIM),
            File(context.filesDir, "photos"),
        )
    )

    /** Вырез, добавленный в каталог фото после кадрирования: файлы прошлых методов там остаются. */
    private fun addedPhotoSize(before: Set<String>): Pair<Int, Int> {
        val added = photoNames() - before
        if (added.size != 1) fail("Кадрирование добавило в каталог фото не один файл: $added")
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(File(photosDir(), added.first()).absolutePath, opts)
        return opts.outWidth to opts.outHeight
    }

    /** a1. Съёмка: кружок съёмки сразу ведёт на кадрирование, галочка сохраняет вырез в форму. */
    @Test
    fun a1_cameraShotGoesStraightToCropAndForm() {
        startApp()
        openForm()
        openCamera()
        previewShown()

        val before = photoNames()
        shootToCrop()
        confirmCrop()

        // Вырез сохранён в каталог фото приложения и показан в форме: новый файл 60×45,
        // рамка по умолчанию — 75 % показа с снимка 90×60.
        val (width, height) = addedPhotoSize(before)
        assertEquals(60, width)
        assertEquals(45, height)
        check(width * 3 == height * 4, "вырез в пропорции 4:3")
        photoPresent()
        displayed("Новое упражнение")

        // Снимок из каталога съёмки удалён после выреза.
        check(!shotFile.exists(), "снимок удалён из каталога съёмки после выреза")
    }

    /** b2. Крестик кадрирования отбрасывает снимок и открывает съёмку заново; выход из камеры — форма без фото. */
    @Test
    fun b2_cropRetakeReopensCameraAndExitKeepsForm() {
        startApp()
        openForm()
        openCamera()

        shootToCrop()
        tapTag(TAG_CROP_RETAKE)

        // Камера открылась заново: снимок отброшен, превью доступно.
        previewShown()
        tapTag(TAG_CAMERA_BACK)
        displayed("Новое упражнение")
        photoAbsent()
        check(!shotFile.exists(), "отброшенный снимок удалён из каталога съёмки при выходе из кадрирования")
    }

    /** c3. Отказ доступа: экран камеры показывает диалог с переходом в настройки, отмена возвращает в форму. */
    @Test
    fun c3_permissionDenialShowsSettingsDialog() {
        startApp(cameraPermissions = deniedPermissions)
        openForm()
        openCamera()

        // Разрешения нет: экран показывает диалог с переходом в настройки.
        displayed("Нет доступа к камере")

        // Переход в настройки: открывается системная страница приложения, экран
        // камеры остаётся в стеке. Возврат из настроек — тот же экран с диалогом.
        tapTag(TAG_CAMERA_SETTINGS)
        if (pollUntil(10_000) { device.findObject(By.text("Permissions")) } == null) {
            fail("Страница настроек приложения с разрешениями не открылась")
        }
        device.pressBack()
        displayed("Съёмка упражнения")
        displayed("Нет доступа к камере")

        // Отмена закрывает экран камеры: форма без фото.
        tapTag(TAG_CAMERA_CANCEL)
        displayed("Новое упражнение")
        photoAbsent()
    }

    /** d4. Повторное открытие камеры: экран открывается чистым превью, вторая съёмка даёт новый вырез. */
    @Test
    fun d4_reopenedCameraStartsCleanSession() {
        startApp()
        openForm()

        // Первая съёмка: вырез кадрирования лёг в форму.
        val first = photoNames()
        openCamera()
        previewShown()
        shootToCrop()
        confirmCrop()
        photoPresent()
        check(addedPhotoSize(first) == 60 to 45, "первый вырез 60×45 в каталоге фото")
        check(!shotFile.exists(), "снимок первой съёмки удалён из каталога съёмки")

        // Вторая съёмка: экран открывается превью, кружок съёмки даёт новый снимок.
        prepareShot()
        val second = photoNames()
        tapTag(TAG_FORM_PHOTO)
        tapTag(TAG_SHEET_CAMERA)
        displayed("Съёмка упражнения")
        previewShown()
        shootToCrop()
        confirmCrop()

        // Форма вернулась, и второй вырез — новый файл в каталоге фото.
        displayed("Новое упражнение")
        photoPresent()
        check(addedPhotoSize(second) == 60 to 45, "второй вырез 60×45 в каталоге фото")
        check(!shotFile.exists(), "снимок второй съёмки удалён из каталога съёмки")
    }
}
