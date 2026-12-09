package com.gymtracker

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.gymtracker.di.AppContainer
import com.gymtracker.export.ARCHIVE_SCHEMA_VERSION
import com.gymtracker.export.parseArchive
import com.gymtracker.settings.ThemeMode
import com.gymtracker.ui.GymApp
import com.gymtracker.ui.settings.TAG_EXPORT_CLOSE
import com.gymtracker.ui.settings.TAG_EXPORT_ROW
import com.gymtracker.ui.theme.GymTrackerTheme
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.ZipFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Автотесты экспорта архива из настроек D1.
 *
 * Выбор места файла — системный экран вне приложения, поэтому поток записи
 * подменяется швом контейнера: экспорт вызывается напрямую по тестовому URI,
 * файл пишется в кэш прогона. Проверяются активность строки, создание файла
 * архива с корректным `data.json` и поведение при неудачной записи.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class ExportArchiveTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context =
        InstrumentationRegistry.getInstrumentation().targetContext

    private fun startWith(output: (Uri) -> OutputStream?): AppContainer {
        val container = AppContainer(context, exportOutput = output)
        compose.setContent {
            GymTrackerTheme(ThemeMode.SYSTEM) {
                GymApp(container)
            }
        }
        return container
    }

    private fun openSettings() {
        compose.onNodeWithContentDescription("Настройки").performClick()
        compose.waitUntil(30_000) { compose.onNodeWithText("Настройки").isDisplayed() }
    }

    private fun displayed(text: String) {
        compose.waitUntil(30_000) { compose.onNodeWithText(text).isDisplayed() }
    }

    private fun tapTag(tag: String) {
        compose.waitUntil(30_000) { compose.onNodeWithTag(tag).isDisplayed() }
        compose.onNodeWithTag(tag).performClick()
    }

    /** s1. Строка «Экспорт» активна: видна и кликабельна. */
    @Test
    fun s1_exportRowIsActive() {
        startWith { null }
        openSettings()

        compose.onNodeWithTag(TAG_EXPORT_ROW).assertIsDisplayed()
        compose.onNodeWithTag(TAG_EXPORT_ROW).assert(hasClickAction())
    }

    /** s2. Экспорт создаёт файл архива: ZIP с `data.json` и номером версии схемы. */
    @Test
    fun s2_exportWritesArchiveFile() {
        val target = File(context.cacheDir, "export-archive-test.zip")
        target.delete()
        val container = startWith { uri -> FileOutputStream(target) }
        openSettings()

        container.exportVm.export(Uri.parse("content://test/archive"))

        displayed("архив сохранён")
        assertTrue("Файл архива не создан", target.isFile)
        ZipFile(target).use { zip ->
            val entry = zip.getEntry("data.json")
            assertNotNull("В архиве нет data.json", entry)
            val archive = parseArchive(zip.getInputStream(entry!!).reader().readText())
            assertEquals(ARCHIVE_SCHEMA_VERSION, archive.schemaVersion)
            assertTrue(archive.exportedAt > 0)
        }
    }

    /** s3. Поток не открылся: диалог ошибки, повтор и закрытие по кнопкам. */
    @Test
    fun s3_writeFailureShowsDialog() {
        val container = startWith { null }
        openSettings()

        container.exportVm.export(Uri.parse("content://test/archive"))

        displayed("Экспорт не удался")
        tapTag(TAG_EXPORT_CLOSE)
        displayed("не удалось")
    }
}