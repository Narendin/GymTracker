package com.gymtracker.update

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Проверка плана передачи APK установщику: основной путь — сессия,
 * ACTION_VIEW выбирается только при недоступной сессии.
 */
class InstallIntentPlanTest {

    @Test
    fun `session is the primary path`() {
        val plan = planInstallIntent(42)
        assertEquals(42, plan.sessionId)
        // Основной путь: прямого намерения нет, установщик откроется
        // ресивером по статусу сессии.
        assertNull(plan.action)
        assertEquals(MIME_APK, plan.mime)
        assertTrue(plan.grantRead)
    }

    @Test
    fun `view is the fallback only without session`() {
        val plan = planInstallIntent(null)
        assertEquals(Intent.ACTION_VIEW, plan.action)
        assertNull(plan.sessionId)
        assertEquals(MIME_APK, plan.mime)
        assertTrue(plan.grantRead)
    }

    @Test
    fun `zero session id is a session, not absence`() {
        val plan = planInstallIntent(0)
        assertEquals(0, plan.sessionId)
        assertNull(plan.action)
    }
}
