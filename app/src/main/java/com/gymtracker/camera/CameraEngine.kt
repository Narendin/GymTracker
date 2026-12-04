package com.gymtracker.camera

import android.content.Context
import android.view.View
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.CameraController.IMAGE_CAPTURE
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import java.io.File
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Движок съёмки как шов приложения: экран камеры обращается только к нему,
 * прямых вызовов CameraX в экранах нет.
 *
 * [preview] отдаёт вид превью, который экран вставляет в Compose; [capture]
 * снимает кадр и возвращает файл, null при неудаче. [release] отпускает
 * камеру при выходе из экрана.
 *
 * Тестовая реализация подаёт заранее подготовленный файл: автотест не снимает
 * камерой эмулятора, а кладёт свой файл, и экран получает его по тому же пути,
 * что даёт настоящая съёмка.
 */
interface CaptureEngine {

    /** Превью задней камеры; вид создаётся на вход в экран камеры. */
    fun preview(context: Context, owner: LifecycleOwner): View

    /** Снять кадр; null, если снять не удалось. */
    suspend fun capture(): File?

    /** Отпустить камеру: выход из экрана камеры. */
    fun release()
}

/**
 * Движок на CameraX: превью через PreviewView, снимок — файл [shotsDir]/shot_<timestamp>.jpg.
 *
 * Разрешение и качество — дефолт CameraX. Ориентация снимка берётся из EXIF:
 * CameraX сам выставляет поворот кадров по ориентации экрана, отдельного
 * поворота файла здесь нет. Камера одна — задняя, переключения нет.
 */
class CameraXEngine(private val context: Context, private val shotsDir: File) : CaptureEngine {

    private var controller: LifecycleCameraController? = null
    private var ioExecutor = Executors.newSingleThreadExecutor()

    override fun preview(context: Context, owner: LifecycleOwner): View {
        val current = controller
            ?: LifecycleCameraController(context)
                .apply { setEnabledUseCases(IMAGE_CAPTURE) }
                .also { controller = it }
        val view = PreviewView(context)
        view.scaleType = PreviewView.ScaleType.FILL_CENTER
        // Привязка к жизненному циклу окна: камера открывается на старте и
        // останавливается, когда экран камеры уходит из вида.
        current.bindToLifecycle(owner)
        view.setController(current)
        return view
    }

    override fun release() {
        controller?.unbind()
        // Поток сохранения снимков закрываем: он не нужен между сессиями.
        // Новый поток создаётся сразу — следующий вход на экран даёт рабочий executor.
        ioExecutor.shutdown()
        ioExecutor = Executors.newSingleThreadExecutor()
    }

    override suspend fun capture(): File? = suspendCancellableCoroutine { cont ->
        val dir = shotsDir.apply { mkdirs() }
        val file = File(dir, "shot_${System.currentTimeMillis()}.jpg")
        val current = controller
        if (current == null) {
            cont.resume(null)
            return@suspendCancellableCoroutine
        }
        current.takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(),
            ioExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                    cont.resume(file)
                }

                override fun onError(exc: ImageCaptureException) {
                    cont.resume(null)
                }
            },
        )
    }
}

/** Движок для автотестов: вместо съёмки отдаёт подготовленный файл. */
class FixedFileEngine(private val file: File) : CaptureEngine {

    override fun preview(context: Context, owner: LifecycleOwner): View = View(context)

    override suspend fun capture(): File? = if (file.exists()) file else null

    override fun release() = Unit
}

/** Движок для автотестов: отдаёт снимок и удаляет его, экран кадрирования видит отсутствующий файл. */
class DeletedAfterCaptureEngine(private val file: File) : CaptureEngine {

    override fun preview(context: Context, owner: LifecycleOwner): View = View(context)

    override suspend fun capture(): File? {
        if (!file.exists()) {
            return null
        }
        file.delete()
        return file
    }

    override fun release() = Unit
}
