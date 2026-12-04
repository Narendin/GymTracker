package com.gymtracker.di

import android.content.Context
import com.gymtracker.BuildConfig
import com.gymtracker.camera.CameraPermissionGate
import com.gymtracker.camera.CameraViewModel
import com.gymtracker.camera.CameraXEngine
import com.gymtracker.camera.CaptureEngine
import com.gymtracker.camera.SystemCameraPermissionGate
import com.gymtracker.crop.CropViewModel
import com.gymtracker.data.FilePhotoWriter
import com.gymtracker.data.GymDatabase
import com.gymtracker.data.GymRepository
import com.gymtracker.data.GalleryReader
import com.gymtracker.data.PhotoWriter
import com.gymtracker.data.ResolverGalleryReader
import com.gymtracker.settings.SettingsStore
import com.gymtracker.ui.changes.ChangesViewModel
import com.gymtracker.ui.exercise.ExerciseViewModel
import com.gymtracker.ui.history.HistoryViewModel
import com.gymtracker.ui.muscles.MusclesViewModel
import com.gymtracker.ui.workout.PickerViewModel
import com.gymtracker.ui.workout.TemplatesViewModel
import com.gymtracker.ui.workout.WorkoutsViewModel
import com.gymtracker.update.ApkDownloader
import com.gymtracker.update.ApkInstaller
import com.gymtracker.update.GithubUpdateChecker
import com.gymtracker.update.UpdateChecker
import com.gymtracker.update.UpdateViewModel
import java.io.File

/**
 * Простой ручной DI: один контейнер на всё приложение, без Hilt.
 *
 * [updateChecker] передаётся извне, чтобы автотесты ставили фиксированный
 * ответ проверки обновлений: сеть в тесте недоступна, а состояния
 * «есть версия», «актуальна» и «сеть недоступна» должны проверяться.
 * [downloader], [installer] и [isDebug] — те же швы: автотест подставляет
 * фиксированное скачивание и запись вызовов установщика.
 * [cameraEngine] — шов движка съёмки: автотест подставляет движок с
 * подготовленным файлом, камера эмулятора в тесте не снимает.
 * [cameraPermissions] — шов разрешения CAMERA: автотест подставляет состояние
 * «разрешения нет», чтобы проверить диалог отказа без системного диалога.
 */
class AppContainer(
    context: Context,
    updateChecker: UpdateChecker = GithubUpdateChecker(),
    downloader: ApkDownloader = ApkDownloader(File(context.cacheDir, "updates")),
    installer: ApkInstaller = ApkInstaller(context),
    isDebug: Boolean = BuildConfig.DEBUG,
    cameraEngine: CaptureEngine = CameraXEngine(context, File(context.cacheDir, "camera")),
    cameraPermissions: CameraPermissionGate = SystemCameraPermissionGate,
    photoWriter: PhotoWriter = FilePhotoWriter(),
    galleryReader: GalleryReader = ResolverGalleryReader(),
) {

    val cameraPermissions: CameraPermissionGate = cameraPermissions

    val settings = SettingsStore(context)

    private val db = GymDatabase.get(context)

    val repository = GymRepository(
        sessionDao = db.sessionDao(),
        catalogDao = db.catalogDao(),
        changeDao = db.changeDao(),
        templateDao = db.templateDao(),
        // Основной каталог фото — приватный каталог приложения, он переживает обновления.
        photosDir = File(context.filesDir, "photos"),
        // Снимок из галереи перед кадрированием — временный каталог, файл удаляется после выреза.
        galleryCacheDir = File(context.cacheDir, "gallery"),
        photoWriter = photoWriter,
        galleryReader = galleryReader,
    )

    val workoutsVm = WorkoutsViewModel(repository)
    val pickerVm = PickerViewModel(repository)
    val templatesVm = TemplatesViewModel(repository)
    val historyVm = HistoryViewModel(repository)
    val musclesVm = MusclesViewModel(repository)
    val changesVm = ChangesViewModel(repository)
    val exerciseVm = ExerciseViewModel(repository)

    val cameraVm = CameraViewModel(cameraEngine)
    val cropVm = CropViewModel(repository)

    val updateVm = UpdateViewModel(
        checker = updateChecker,
        // Скачанные APK — в приватном кэше: он объявлен в путях FileProvider.
        downloader = downloader,
        installer = installer,
        currentVersion = BuildConfig.VERSION_NAME,
        isDebug = isDebug,
    )
}
