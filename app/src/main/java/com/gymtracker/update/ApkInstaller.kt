package com.gymtracker.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/**
 * Передача скачанного APK системному установщику.
 *
 * Основной путь — сессия PackageInstaller: создаём сессию, записываем
 * файл в поток сессии и подтверждаем её с статусным ресивером. Система
 * отвечает статусом; при STATUS_PENDING_USER_ACTION ресивер открывает
 * экран установщика с подготовленной сессией. ACTION_VIEW с content-URI
 * FileProvider — запасной путь, только когда сессия недоступна: на части
 * телефонов ACTION_VIEW подхватывает просмотрщик файлов, а не установщик.
 *
 * Файл лежит в приватном каталоге приложения: с Android 10 установщик
 * не читает чужие файлы напрямую. Установка требует разрешения
 * «Установка из неизвестных источников» для этого приложения.
 * Результат установки приложению не виден — установщик вне приложения,
 * состояние «готов» означает, что передача принята.
 */
open class ApkInstaller(private val context: Context) {

    /** Есть ли разрешение на установку из приложения. */
    open fun canInstall(): Boolean =
        runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)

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
     * Передать файл установщику: основная передача — сессия,
     * ACTION_VIEW остаётся запасным путём. Возвращает true, если
     * передача принята.
     */
    open fun install(file: File): Boolean = runCatching {
        val plan = planInstallIntent(createSession(file))
        if (plan.action == null) {
            // Сессия подтверждена в createSession; установщик откроется
            // ресивером по статусу системы.
            true
        } else {
            // Запасной путь: URI файла через FileProvider.
            val intent = Intent(plan.action).apply {
                type = plan.mime
                data = FileProvider.getUriForFile(
                    context, "${context.packageName}.fileprovider", file,
                )
                if (plan.grantRead) addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }
    }.getOrDefault(false)

    /**
     * Создать сессию установщика, записать в неё APK и подтвердить.
     * Возвращает id сессии; null, если сессия недоступна — тогда
     * запасной путь ACTION_VIEW.
     */
    private fun createSession(file: File): Int? = runCatching {
        // Подтверждение сессии через IntentSender доступно с Android 12;
        // на старых версиях остаётся запасной путь ACTION_VIEW.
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
