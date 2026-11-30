package com.gymtracker.update

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Проверка плана передачи APK установщику: основной путь — ACTION_VIEW,
 * когда система находит обработчик намерения; сессия — запасной путь,
 * когда обработчика нет; пустой план — когда обоих путей нет.
 */
class InstallIntentPlanTest {

    @Test
    fun `view is the primary path when a handler exists`() {
        // Сессия тоже доступна — план выбирает ACTION_VIEW, сессия не нужна.
        val plan = planInstallIntent(42, viewResolvable = true)
        assertEquals(Intent.ACTION_VIEW, plan.action)
        assertNull(plan.sessionId)
        assertEquals(MIME_APK, plan.mime)
        assertTrue(plan.grantRead)
    }

    @Test
    fun `session is the fallback without a view handler`() {
        val plan = planInstallIntent(42, viewResolvable = false)
        // Запасной путь: прямого намерения нет, установщик откроется
        // ресивером по статусу сессии.
        assertEquals(42, plan.sessionId)
        assertNull(plan.action)
        assertEquals(MIME_APK, plan.mime)
        assertTrue(plan.grantRead)
    }

    @Test
    fun `zero session id is a session, not absence`() {
        val plan = planInstallIntent(0, viewResolvable = false)
        assertEquals(0, plan.sessionId)
        assertNull(plan.action)
    }

    @Test
    fun `no path leaves an empty plan`() {
        val plan = planInstallIntent(null, viewResolvable = false)
        assertNull(plan.sessionId)
        assertNull(plan.action)
        assertEquals(MIME_APK, plan.mime)
    }
}
