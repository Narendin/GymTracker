package com.gymtracker.update

import android.content.Intent

/** MIME-тип APK для намерения установки. */
const val MIME_APK = "application/vnd.android.package-archive"

/**
 * План передачи APK установщику. План — данные, а не Intent: логику
 * выбора пути проверяет юнит-тест на обычной JVM.
 *
 * [sessionId] — id сессии установщика. [action] — намерение, которое
 * приложение отправляет напрямую. План без намерения и без id сессии
 * означает, что передачу осуществить нечем.
 * [grantRead] — выдача получателю права чтения передаваемого файла.
 */
data class InstallIntentPlan(
    val sessionId: Int?,
    val action: String?,
    val mime: String,
    val grantRead: Boolean,
)

/**
 * План передачи: основной путь — ACTION_VIEW с FileProvider, когда система
 * находит обработчик такого намерения ([viewResolvable]): он не зависит от
 * широкаста подтверждения сессии, который система вправе не послать
 * приложению. Сессия ([sessionId]) — запасной путь, когда обработчика
 * нет: установщик откроется статусным ресивером по подтверждению сессии.
 * Если ни пути нет, план остаётся пустым, и установка не запускается.
 */
fun planInstallIntent(sessionId: Int?, viewResolvable: Boolean): InstallIntentPlan =
    when {
        viewResolvable ->
            InstallIntentPlan(null, Intent.ACTION_VIEW, MIME_APK, grantRead = true)
        sessionId != null ->
            InstallIntentPlan(sessionId, null, MIME_APK, grantRead = true)
        else ->
            InstallIntentPlan(null, null, MIME_APK, grantRead = true)
    }
