package com.gymtracker.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/**
 * Передача скачанного APK системному установщику.
 *
 * Основной путь — ACTION_VIEW с content-URI FileProvider: система сама
 * читает файл и открывает экран подтверждения. Он работает, когда
 * обработчик такого намерения есть (проверка resolveActivity). Сессия
 * PackageInstaller — запасной путь: экран установщика открывается
 * статусным ресивером, и система обязана послать приложению широкаст
 * `android.content.pm.action.SESSION_COMMITTED`. На части систем такой
 * широкаст приложению не посылается — он создаётся приложением, а
 * широкаст защищённый, — ресивер не вызывается и экран не появляется.
 * Поэтому сессия не основной путь.
 *
 * Файл лежит в приватном каталоге приложения: с Android 10 установщик
 * не читает чужие файлы напрямую. Установка требует разрешения
 * «Установка из неизвестных источников» для этого приложения.
 * Результат установки приложению не виден — установщик вне приложения,
 * состояние «готов» означает, что передачу система приняла.
 */
open class ApkInstaller(private val context: Context) {

    /** Есть ли разрешение на установку из приложения. */
    open fun canInstall(): Boolean =
        runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)

    /**
     * Есть ли обработчик ACTION_VIEW для APK: основной путь доступен.
     * Намерение собирается с URI файла: фильтры установщика требуют
     * схему, намерение только с типом они не совпадают.
     */
    open fun canViewApk(file: File): Boolean = runCatching {
        val intent = viewIntent(file)
        context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null
    }.getOrDefault(false)

    /** Намерение ACTION_VIEW на APK: content-URI FileProvider, права на чтение. */
    private fun viewIntent(file: File): Intent = Intent(Intent.ACTION_VIEW).apply {
        type = MIME_APK
        data = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** Экран системных настроек с разрешением для этого приложения. */
    open fun openPermissionSettings(): Boolean = runCatching {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    /**
     * Передать файл установщику: основная передача — ACTION_VIEW, когда
     * обработчик доступен, сессия — запасной путь. Возвращает true, если
     * систему передача приняла; false — путей передачи нет, установщик
     * не откроется.
     */
    open fun install(file: File): Boolean = runCatching {
        val viewResolvable = canViewApk(file)
        // На основном пути сессию не создаём: файл читает установщик.
        val sessionId = if (viewResolvable) null else createSession(file)
        val plan = planInstallIntent(sessionId, viewResolvable)
        when {
            plan.sessionId != null -> {
                // Сессия подтверждена в createSession; установщик откроется
                // ресивером по статусу системы.
                true
            }
            plan.action != null -> {
                context.startActivity(viewIntent(file))
                true
            }
            else -> false
        }
    }.getOrDefault(false)

    /**
     * Создать сессию установщика, записать в неё APK и подтвердить.
     * Возвращает id сессии; null, если сессия недоступна.
     */
    private fun createSession(file: File): Int? = runCatching {
        // Подтверждение сессии через IntentSender доступно с Android 12;
        // на старых версиях остаётся путь ACTION_VIEW.
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(
            PackageInstaller.SessionParams.MODE_FULL_INSTALL,
        )
        val sessionId = installer.createSession(params)
        // При отказе createSession возвращает -1 — сессии нет.
        check(sessionId >= 0)
        installer.openSession(sessionId).use { session ->
            // Поток сессии закрываем до подтверждения: незакрытый поток
            // не даёт сессии стать готовой.
            session.openWrite(file.name, 0, file.length()).use { output ->
                file.inputStream().use { input -> input.copyTo(output) }
            }
            session.commit(statusPendingIntent().intentSender)
        }
        sessionId
    }.getOrNull()

    /**
     * PendingIntent для статуса сессии: система сама кладёт статус и
     * намерение подтверждения в широкаст-ответ ресиверу, поэтому ресиверу
     * нужно разрешить достраивать намерение (FLAG_MUTABLE).
     */
    private fun statusPendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(PackageInstaller.ACTION_SESSION_COMMITTED)
            .setPackage(context.packageName),
        PendingIntent.FLAG_MUTABLE,
    )

    companion object {
        // Код один на приложение: других PendingIntent этого типа нет.
        private const val REQUEST_CODE = 100
    }
}
