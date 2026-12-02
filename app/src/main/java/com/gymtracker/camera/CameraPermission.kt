package com.gymtracker.camera

import android.Manifest
import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.core.content.PermissionChecker

/**
 * Шлюз разрешения CAMERA: проверка состояния и запрос через лаунчер экрана.
 * Системный диалог разрешения живёт вне приложения, поэтому в автотестах
 * состояние отказа подаётся подставным шлюзом: поведение приложения при
 * отказе (диалог с переходом в настройки, возврат из настроек) проверяется
 * без системного диалога. Сам системный диалог проверяется ручной проверкой.
 */
interface CameraPermissionGate {
    /** Проверка текущего состояния разрешения. */
    fun isGranted(context: Context): Boolean

    /**
     * Запрос разрешения: системный шлюз запускает лаунчер, подставной шлюз
     * отвечает сразу. [onResult] получает ответ, когда лаунчер вернёт результат.
     */
    fun request(context: Context, launcher: ActivityResultLauncher<String>, onResult: (Boolean) -> Unit)
}

/** Системный шлюз: `PermissionChecker` и системный запрос разрешения. */
object SystemCameraPermissionGate : CameraPermissionGate {
    override fun isGranted(context: Context): Boolean =
        PermissionChecker.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PermissionChecker.PERMISSION_GRANTED

    override fun request(
        context: Context,
        launcher: ActivityResultLauncher<String>,
        onResult: (Boolean) -> Unit,
    ) {
        launcher.launch(Manifest.permission.CAMERA)
    }
}
