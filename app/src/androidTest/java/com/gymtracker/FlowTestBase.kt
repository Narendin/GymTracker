package com.gymtracker

import androidx.compose.ui.test.assert
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.filter
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.gymtracker.ui.history.TAG_ROW_DATE
import com.gymtracker.ui.muscles.TAG_AREA
import com.gymtracker.ui.muscles.TAG_MUSCLE
import com.gymtracker.ui.workout.TAG_PICK_ROW
import com.gymtracker.ui.workout.TAG_REST_TIMER
import com.gymtracker.ui.workout.TAG_SEARCH
import com.gymtracker.ui.workout.TAG_START
import com.gymtracker.util.formatDateFull
import com.gymtracker.util.formatDateShort
import org.junit.Assert.fail
import org.junit.Rule

/**
 * Общая основа функциональных автотестов: один файл = функциональная область,
 * каждый файл самодостаточен.
 *
 * Данные приложения очищаются параметром прогона `clearPackageData=true`
 * перед стартом инстументации: первый метод прогона стартует с чистой базы,
 * и порядок методов задаёт накапливающееся состояние внутри файла. Поэтому
 * методы одного файла завязаны только на свои результаты, а файлы между
 * собой не связаны и запускаются по отдельности. Очищать данные внутри теста
 * (`pm clear`) нельзя — инстументация живёт в процессе приложения, и
 * очистка убивает прогон.
 *
 * Элементы находятся по тексту, `testTag` и `contentDescription`, координаты не
 * используются. Экраны прокручиваются (`performScrollTo`): элемент под сгибом
 * экрана не считается видимым. Лист (`ModalBottomSheet`) не прокручивается,
 * поэтому тап берут по элементу из его видимой части. Состояние ViewModel
 * асинхронно (Room на фоновом потоке) и живёт между методами, поэтому шаги
 * ждут появления элемента (30 секунд) и явно выставляют нужное состояние.
 */
abstract class FlowTestBase {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    protected val device: UiDevice =
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    /** Пакет приложения — из целевого контекста, id задаёт secrets.properties. */
    protected val appPackage: String =
        InstrumentationRegistry.getInstrumentation().targetContext.packageName

    /** Старт сессии: тап по кнопке (testTag), затем ждём экран с секундомером отдыха. */
    protected fun startSession() {
        tapTag(TAG_START)
        compose.waitUntil(30_000) { compose.onNodeWithTag(TAG_REST_TIMER).isDisplayed() }
    }

    /** Секундомер отдыха показывает значение с таким префиксом («00:0x.x» — меньше десяти секунд). */
    protected fun timerHas(prefix: String): Boolean =
        compose.onAllNodesWithTag(TAG_REST_TIMER)
            .filter(hasText(prefix, substring = true))
            .fetchSemanticsNodes().isNotEmpty()

    /** Целые секунды на секундомере отдыха (формат «мм:сс.д»). */
    protected fun timerSeconds(): Int {
        val text = compose.onNodeWithTag(TAG_REST_TIMER)
            .fetchSemanticsNode().config[SemanticsProperties.Text].joinToString()
        return text.substring(0, 2).toInt() * 60 + text.substring(3, 5).toInt()
    }

    /** Есть ли элемент в дереве (не обязательно виден). */
    protected fun exists(text: String): Boolean =
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    /** Число элементов с тегом: ждём, пока состояние придёт из ViewModel. */
    protected fun countTag(tag: String, n: Int) {
        compose.waitUntil(30_000) {
            try {
                compose.onAllNodesWithTag(tag).assertCountEquals(n)
                true
            } catch (_: Throwable) {
                false
            }
        }
        compose.onAllNodesWithTag(tag).assertCountEquals(n)
    }

    /** Тап по элементу с тегом по порядку (ряд одинаковых элементов). */
    protected fun tapTagIndex(tag: String, index: Int) {
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes().size > index
        }
        val node = compose.onAllNodesWithTag(tag).get(index)
        try {
            node.performScrollTo()
        } catch (_: Throwable) {
            // Прокрутка не нужна: элемент вне прокручиваемого контейнера.
        }
        node.performClick()
    }

    /** Строка длиной n знаков для проверки лимита комментария. */
    protected fun longText(n: Int): String = "0123456789".repeat(30).substring(0, n)

    /**
     * Строка с тегом показывает текст (ждёт: состояние приходит из Room). Дерево
     * берётся неразбитым: строка комментария в журнале лежит внутри кликабельной
     * карточки и в слитом дереве сливается с ней.
     */
    protected fun tagHas(tag: String, text: String) {
        compose.waitUntil(30_000) {
            try {
                compose.onNodeWithTag(tag, useUnmergedTree = true).assert(hasText(text))
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    /** Строка с тегом исчезла из дерева (блок свёрнут, комментария нет). */
    protected fun tagGone(tag: String) {
        compose.waitUntil(30_000) {
            try {
                compose.onAllNodesWithTag(tag, useUnmergedTree = true).assertCountEquals(0)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    /**
     * Строка с тегом содержит одно из времени «чч:мм» (подстрока). Дерево берётся
     * неразбитым: дата строки журнала лежит внутри кликабельной карточки. Время
     * действия лежит между минутами, снятыми до и после него, поэтому допускается
     * любое из снятых.
     */
    protected fun tagHasTime(tag: String, times: List<String>) {
        compose.waitUntil(30_000) {
            try {
                val node = compose.onNodeWithTag(tag, useUnmergedTree = true)
                times.any { t ->
                    try {
                        node.assert(hasText(t, substring = true))
                        true
                    } catch (_: Throwable) {
                        false
                    }
                }
            } catch (_: Throwable) {
                false
            }
        }
    }

    /** Дата строки журнала с индексом i содержит одно из времён начала. */
    protected fun rowHasTime(index: Int, times: List<String>) {
        compose.waitUntil(30_000) {
            try {
                val node = compose.onAllNodesWithTag(TAG_ROW_DATE, useUnmergedTree = true).get(index)
                times.any { t ->
                    try {
                        node.assert(hasText(t, substring = true))
                        true
                    } catch (_: Throwable) {
                        false
                    }
                }
            } catch (_: Throwable) {
                false
            }
        }
    }

    /** Значение счётчика: проверка внутри строки с тегом, а не по всей экрану. */
    protected fun counterValue(tag: String, value: String) {
        compose.waitUntil(30_000) {
            try {
                compose.onNodeWithTag(tag).assert(hasText(value))
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    /** Поле ввода содержит значение: ждём, пока значение придёт из ViewModel. */
    protected fun fieldHas(tag: String, value: String) {
        compose.waitUntil(30_000) {
            try {
                compose.onNodeWithTag(tag).assertTextEquals(value)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    /** Поле ввода исчезло (блок свёрнут). */
    protected fun fieldGone(tag: String) {
        compose.waitUntil(30_000) {
            try {
                compose.onNodeWithTag(tag).assertDoesNotExist()
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    /** Текст исчез из дерева (свернутый блок, закрытый диалог): ждёт, а не проверяет мгновенно. */
    protected fun textGone(text: String) {
        compose.waitUntil(30_000) { !exists(text) }
    }

    /**
     * Текст на экране как часть подписи: `hasText` требует точного совпадения,
     * а тоннаж в деталях тренировки идёт в одной строке с числом упражнений
     * («1 упражнение · 480 кг»), поэтому здесь ищем подстроку.
     */
    protected fun displayedInLabel(text: String) {
        compose.waitUntil(30_000) {
            compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Элемент на экране: при необходимости прокручиваем список до него. */
    protected fun displayed(text: String) {
        compose.waitUntil(30_000) { exists(text) }
        val node = compose.onNodeWithText(text)
        try {
            node.performScrollTo()
        } catch (_: Throwable) {
            // Прокрутка не нужна: элемент вне прокручиваемого контейнера.
        }
        compose.waitUntil(30_000) { node.isDisplayed() }
        node.assertIsDisplayed()
    }

    /**
     * Открыть область аккордеона «Мышцы». Открытая область и выбранная мышца
     * живут всю сессию приложения (ViewModel), поэтому первый тап может
     * свернуть уже открытую область — тогда открываем повторно.
     */
    protected fun openArea(name: String) {
        tapText(name)
        val chips = { compose.onAllNodesWithTag(TAG_MUSCLE).fetchSemanticsNodes().isNotEmpty() }
        try {
            compose.waitUntil(5_000) { chips() }
        } catch (_: Throwable) {
            tapText(name)
            compose.waitUntil(30_000) { chips() }
        }
    }

    /**
     * Открыть область по заголовку-testTag: имена областей совпадают с
     * именами одноимённых мышц («Грудь»), текст двусмысленен.
     */
    protected fun openAreaHeader(index: Int) {
        tapTagIndex(TAG_AREA, index)
        val chips = { compose.onAllNodesWithTag(TAG_MUSCLE).fetchSemanticsNodes().isNotEmpty() }
        try {
            compose.waitUntil(5_000) { chips() }
        } catch (_: Throwable) {
            tapTagIndex(TAG_AREA, index)
            compose.waitUntil(30_000) { chips() }
        }
    }

    /** Тап по табу таб-панели: у иконки есть подпись-описание, узел с описанием кликабелен. */
    protected fun tapTab(label: String) {
        compose.waitUntil(30_000) { compose.onNodeWithContentDescription(label).isDisplayed() }
        compose.onNodeWithContentDescription(label).performClick()
    }

    /** Поиск по названию и тап по первой строке списка выбора (A4). */
    protected fun pickExercise(name: String) {
        // Запрос в ViewModel живёт между заходами в выбор: поле очищаем перед вводом.
        compose.onNodeWithTag(TAG_SEARCH).performTextClearance()
        compose.onNodeWithTag(TAG_SEARCH).performTextInput(name)
        compose.waitUntil(30_000) { compose.onAllNodesWithTag(TAG_PICK_ROW).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithTag(TAG_PICK_ROW).get(0).performClick()
        displayed(name)
    }

    /** Ввод в числовое поле: поле очищается, затем вводится значение. */
    protected fun typeInto(tag: String, text: String) {
        compose.onNodeWithTag(tag).performTextClearance()
        compose.onNodeWithTag(tag).performTextInput(text)
    }

    protected fun tapText(text: String) {
        compose.waitUntil(30_000) { exists(text) }
        val node = compose.onNodeWithText(text)
        try {
            node.performScrollTo()
        } catch (_: Throwable) {
            // Прокрутка не нужна: элемент вне прокручиваемого контейнера.
        }
        compose.waitUntil(30_000) { node.isDisplayed() }
        node.performClick()
    }

    protected fun tapTag(tag: String) {
        // Ждём появления в дереве: узел под сгибом экрана не «displayed»,
        // поэтому сначала доскроллить, затем клик.
        try {
            compose.waitUntil(30_000) {
                compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: Throwable) {
            fail("Нет узла с тегом $tag")
        }
        val node = compose.onNodeWithTag(tag)
        try {
            node.performScrollTo()
        } catch (_: Throwable) {
            // Прокрутка не нужна: элемент вне прокручиваемого контейнера.
        }
        compose.waitUntil(30_000) { node.isDisplayed() }
        node.performClick()
    }

    protected fun todayFull(): String = formatDateFull(System.currentTimeMillis())

    protected fun todayShort(): String = formatDateShort(System.currentTimeMillis())
}
