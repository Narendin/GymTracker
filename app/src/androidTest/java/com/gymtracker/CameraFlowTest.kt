package com.gymtracker

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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
import com.gymtracker.ui.camera.TAG_CAMERA_CONFIRM
import com.gymtracker.ui.camera.TAG_CAMERA_RETAKE
import com.gymtracker.ui.camera.TAG_CAMERA_SETTINGS
import com.gymtracker.ui.camera.TAG_CAMERA_SHUTTER
import com.gymtracker.ui.crop.TAG_CROP_CONFIRM
import com.gymtracker.ui.crop.TAG_CROP_FRAME
import com.gymtracker.ui.exercise.TAG_FORM_PHOTO
import com.gymtracker.ui.exercise.TAG_SHEET_CAMERA
import com.gymtracker.settings.ThemeMode
import com.gymtracker.ui.muscles.TAG_ADD_EXERCISE
import com.gymtracker.ui.theme.GymTrackerTheme
import java.io.File
import org.junit.FixMethodOrder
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
 * Приложение строится на целевом контексте с подменённым движком, экран
 * рисуется напрямую: данные журнала в сценарии съёмки не нужны.
 *
 * Сценарии: галочка на снимке отдаёт снимок на кадрирование, галочка
 * кадрирования сохраняет вырез в форму; крестик отбрасывает снимок и
 * возвращает превью, отказ доступа даёт диалог с переходом в настройки и
 * возвратом на экран камеры, повторное открытие камеры даёт чистую сессию
 * вместо подтверждённого снимка прошлой сессии.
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

    /** Снимок на экране камеры: узел снимка с описанием виден (ждёт, пока Coil загрузит файл). */
    private fun shotShown() {
        compose.waitUntil(10_000) {
            compose.onNodeWithContentDescription("Снятый снимок").isDisplayed()
        }
    }

    /** Превью на экране камеры: над превью виден белый кружок съёмки. */
    private fun previewShown() {
        compose.waitUntil(10_000) { compose.onNodeWithTag(TAG_CAMERA_SHUTTER).isDisplayed() }
    }

    /** Галочка кадрирования: снимок вырезается, путь выреза идёт в форму. */
    private fun confirmCrop() {
        compose.waitUntil(10_000) { compose.onNodeWithTag(TAG_CROP_FRAME).isDisplayed() }
        tapTag(TAG_CROP_CONFIRM)
    }

    /** a1. Съёмка: лист источника открывает экран камеры, «Подтвердить» отдаёт снимок на кадрирование, вырез лёг в форму. */
    @Test
    fun a1_cameraShotConfirmedGoesIntoForm() {
        startApp()
        openForm()
        openCamera()
        previewShown()

        tapTag(TAG_CAMERA_SHUTTER)
        shotShown()
        tapTag(TAG_CAMERA_CONFIRM)
        confirmCrop()

        // Вырез сохранён в каталог фото приложения и показан в форме.
        photoPresent()
        displayed("Новое упражнение")
    }

    /** b2. Пересъёмка: «Переснять» возвращает превью, снимок отбрасывается и фото формы не появляется. */
    @Test
    fun b2_retakeDiscardsShotAndKeepsFormPhoto() {
        startApp()
        openForm()
        openCamera()

        tapTag(TAG_CAMERA_SHUTTER)
        shotShown()
        tapTag(TAG_CAMERA_RETAKE)
        previewShown()

        // Выход из экрана без подтверждения: форма остаётся без фото.
        tapTag(TAG_CAMERA_BACK)
        displayed("Новое упражнение")
        photoAbsent()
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

    /** d4. Повторное открытие камеры: снимок прошлой сессии не показывается, снимается заново. */
    @Test
    fun d4_reopenedCameraStartsCleanSession() {
        startApp()
        openForm()

        // Первая сессия: снимок подтверждён, вырез кадрирования лёг в форму.
        openCamera()
        previewShown()
        tapTag(TAG_CAMERA_SHUTTER)
        shotShown()
        tapTag(TAG_CAMERA_CONFIRM)
        confirmCrop()
        photoPresent()

        // Вторая сессия: экран открывается превью, а не зависшим снимком;
        // кружок съёмки доступен и даёт новый снимок (файл снимка готовится заново).
        prepareShot()
        tapTag(TAG_FORM_PHOTO)
        tapTag(TAG_SHEET_CAMERA)
        displayed("Съёмка упражнения")
        previewShown()
        tapTag(TAG_CAMERA_SHUTTER)
        shotShown()
        tapTag(TAG_CAMERA_CONFIRM)
        confirmCrop()

        // Форма вернулась с новым подтверждённым снимком.
        displayed("Новое упражнение")
        photoPresent()
    }
}
