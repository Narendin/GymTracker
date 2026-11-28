package com.gymtracker.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller

/**
 * Ресивер статуса установки сессии.
 *
 * Подтверждение сессии система отвечает статусом. Когда требуется
 * действие пользователя (STATUS_PENDING_USER_ACTION), в статусе приходит
 * намерение подтверждения установки — по нему открывается экран
 * системного установщика с подготовленной сессией. Другие статусы
 * игнорируются: результат установки приложению не нужен.
 */
class InstallStatusReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, Int.MIN_VALUE)
        if (status != PackageInstaller.STATUS_PENDING_USER_ACTION) return
        // Ответ системы может прийти без намерения подтверждения или с
        // чужим типом — защищаем запуск от этого.
        runCatching {
            @Suppress("DEPRECATION")
            val confirm = intent.extras?.getParcelable<Intent>(Intent.EXTRA_INTENT)
            confirm?.let {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(it)
            }
        }
    }
}
