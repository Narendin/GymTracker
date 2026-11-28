package com.gymtracker.update

import android.content.Intent

/** MIME-тип APK для намерения установки. */
const val MIME_APK = "application/vnd.android.package-archive"

/**
 * План передачи APK установщику. План — данные, а не Intent: логику
 * выбора пути проверяет юнит-test на обычной JVM.
 *
 * [sessionId] — id сессии установщика. [action] — намерение, которое
 * приложение отправляет напрямую: null означает основной путь, сессия
 * подтверждена и установщик откроется через статусный ресивер;
 * ACTION_VIEW с FileProvider выбирается только когда сессия недоступна.
 * [grantRead] — выдача получателю права чтения передаваемого файла.
 */
data class InstallIntentPlan(
    val sessionId: Int?,
    val action: String?,
    val mime: String,
    val grantRead: Boolean,
)

/**
 * План передачи: есть сессия — прямого намерения нет, установщик откроется
 * по статусу сессии; ACTION_VIEW с FileProvider — только при недоступной
 * сессии.
 */
fun planInstallIntent(sessionId: Int?): InstallIntentPlan =
    if (sessionId != null) {
        InstallIntentPlan(sessionId, null, MIME_APK, grantRead = true)
    } else {
        InstallIntentPlan(null, Intent.ACTION_VIEW, MIME_APK, grantRead = true)
    }
