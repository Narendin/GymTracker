package com.gymtracker.di

import android.content.Context
import android.net.Uri
import android.os.Environment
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
import com.gymtracker.data.PhotoMigrator
import com.gymtracker.data.PhotoWriter
import com.gymtracker.data.ResolverGalleryReader
import com.gymtracker.data.resolvePhotosDir
import com.gymtracker.export.ArchiveExporter
import com.gymtracker.export.ExportViewModel
import com.gymtracker.importer.ArchiveImporter
import com.gymtracker.importer.ImportViewModel
import com.gymtracker.settings.SettingsStore
import com.gymtracker.settings.ThemeMode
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
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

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
    /** Поток записи архива по URI выбора места; автотест подставляет свой файл. */
    exportOutput: (Uri) -> OutputStream? = { uri -> context.contentResolver.openOutputStream(uri) },
    /** Читаемый файл архива по URI выбора; автотест подставляет свой файл. */
    importArchive: (Uri) -> File? = { uri ->
        runCatching {
            val file = File(context.cacheDir, "import-archive.zip")
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            } ?: error("поток не открылся")
            file
        }.getOrNull()
    },
) {

    val cameraPermissions: CameraPermissionGate = cameraPermissions

    val settings = SettingsStore(context)

    /** Каталог фото: папка приложения внутри внешнего DCIM; при недоступном томе — приватный. */
    private val photosDir: File = resolvePhotosDir(
        context.getExternalFilesDir(Environment.DIRECTORY_DCIM),
        File(context.filesDir, "photos"),
    )

    private val db = GymDatabase.get(context)

    val repository = GymRepository(
        sessionDao = db.sessionDao(),
        catalogDao = db.catalogDao(),
        changeDao = db.changeDao(),
        templateDao = db.templateDao(),
        // Каталог фото — папка приложения в DCIM; запасной путь — приватный каталог.
        photosDir = photosDir,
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

    val exportVm = ExportViewModel(
        exporter = ArchiveExporter(
            catalogDao = db.catalogDao(),
            sessionDao = db.sessionDao(),
            templateDao = db.templateDao(),
            changeDao = db.changeDao(),
            photosDir = photosDir,
            themeMode = { settings.themeMode.value.name },
        ),
        openOutput = exportOutput,
    )

    val importVm = ImportViewModel(
        importer = ArchiveImporter(
            db = db,
            catalogDao = db.catalogDao(),
            sessionDao = db.sessionDao(),
            templateDao = db.templateDao(),
            changeDao = db.changeDao(),
            photosDir = photosDir,
            applyTheme = { name ->
                val mode = name?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                mode?.let(settings::setThemeMode)
            },
        ),
        archiveFile = importArchive,
    )

    val updateVm = UpdateViewModel(
        checker = updateChecker,
        // Скачанные APK — в приватном кэше: он объявлен в путях FileProvider.
        downloader = downloader,
        installer = installer,
        currentVersion = BuildConfig.VERSION_NAME,
        isDebug = isDebug,
    )

    init {
        // Стартовые фоновые задачи: чистка временных снимков и перенос старых
        // фото в каталог DCIM. Оба переживают повторный запуск: неудавшийся
        // перенос повторяется, пока флаг не выполнен.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val cameraCache = File(context.cacheDir, "camera")
            cameraCache.listFiles()
                ?.filter { it.name.startsWith("shot_") && it.name.endsWith(".jpg") }
                ?.forEach { it.delete() }
            PhotoMigrator(
                oldDir = File(context.filesDir, "photos"),
                newDir = photosDir,
                isDone = { settings.photosMovedToDcim },
                markDone = { settings.photosMovedToDcim = true },
                exerciseRows = { db.catalogDao().photoRows() },
                changeRows = { db.changeDao().photoRows() },
                updateExercisePath = { id, path -> db.catalogDao().setImagePath(id, path) },
                updateChangePath = { id, path -> db.changeDao().setPhotoPath(id, path) },
            ).migrateIfNeeded()
        }
    }
}
