package com.example.midad.ui.shell

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import com.example.midad.core.InputTool
import com.example.midad.core.Stroke
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.midad.MainActivity
import com.example.midad.R
import com.example.midad.data.AppSettings
import com.example.midad.data.MidadDatabase
import com.example.midad.data.SettingsStore
import com.example.midad.ui.studio.decodeStudioDocument
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.util.Locale

/** Production activity + bundled curriculum + navigation + actual DataStore and Room. */
@RunWith(AndroidJUnit4::class)
class MidadEndToEndTest {
    @get:Rule val compose = createEmptyComposeRule()
    private var scenario: ActivityScenario<MainActivity>? = null
    private lateinit var context: Context
    private lateinit var settings: SettingsStore
    private lateinit var database: MidadDatabase
    @Before fun resetData() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        settings = GlobalContext.get().get(); database = GlobalContext.get().get()
        runBlocking {
            settings.reset(); settings.update(AppSettings(motionEffects = false, hapticsEnabled = false))
            database.dao().deleteAttempts(); database.dao().deleteProgress(); database.dao().deleteLawhas(); database.dao().deletePracticeDays()
        }
    }
    @After fun closeActivity() { scenario?.close(); scenario = null }
    private fun text(id: Int, language: String = "ar"): String = context.createConfigurationContext(
        Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) },
    ).getString(id)
    private fun awaitText(value: String) { compose.waitUntil(30_000) { compose.onAllNodes(hasText(value)).fetchSemanticsNodes().isNotEmpty() } }
    private fun click(label: String, scroll: Boolean = false) {
        val node = compose.onNode(hasText(label) and hasClickAction())
        if (scroll) node.performScrollTo()
        node.performClick()
    }
    private fun launchReady(language: String = "en") {
        runBlocking { settings.update(AppSettings(language = language, onboardingDone = true, motionEffects = false, hapticsEnabled = false)) }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        awaitText(text(R.string.shell_hero, language))
    }
    @Test fun onboardingSkipLoadsRealLibraryAndLessonRejectsBlankBeforeSavingAnAttempt() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        awaitText(text(R.string.shell_welcome)); click(text(R.string.start_learning), scroll = true)
        awaitText(text(R.string.shell_choose_script)); click(text(R.string.shell_calibrate), scroll = true)
        awaitText(text(R.string.shell_cal_line)); click(text(R.string.shell_cal_skip), scroll = true)
        awaitText(text(R.string.shell_hero)); assertTrue(runBlocking { settings.settings.first().onboardingDone })
        click(text(R.string.shell_library)); awaitText(text(R.string.shell_library_subtitle))
        // The first real letter from the shipped Kufic content, not an injected test provider.
        compose.onNodeWithText("ا").performClick(); awaitText(text(R.string.practice_lesson))
        compose.onNodeWithTag("lesson_submit").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("ink_canvas").performScrollTo().performTouchInput {
            swipe(start = percentOffset(.5f, .25f), end = percentOffset(.5f, .7f), durationMillis = 400)
        }
        compose.onNodeWithTag("lesson_submit").performScrollTo().assertIsEnabled().performClick()
        compose.waitUntil(30_000) { compose.onAllNodes(hasText(text(R.string.practice_retry))).fetchSemanticsNodes().isNotEmpty() }
        compose.waitUntil(30_000) { runBlocking { database.dao().allAttempts().size == 1 } }
        val attempt = runBlocking { database.dao().allAttempts().single() }
        assertEquals("kufic.alif.isolated", attempt.glyphId); assertTrue(attempt.total in 0f..1f)
        assertEquals(1, runBlocking { database.dao().progress(attempt.glyphId)!!.attempts })
    }
    @Test fun calibrationRestartsSafelyAfterActivityRecreationAndCanFinish() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        awaitText(text(R.string.shell_welcome))
        click(text(R.string.start_learning), scroll = true)
        awaitText(text(R.string.shell_choose_script))
        click(text(R.string.shell_calibrate), scroll = true)
        awaitText(text(R.string.shell_cal_line))
        compose.onNodeWithTag("ink_canvas").performScrollTo().performTouchInput {
            swipe(start = percentOffset(.75f, .4f), end = percentOffset(.25f, .4f), durationMillis = 400)
        }
        click(text(R.string.shell_next), scroll = true)
        awaitText(text(R.string.shell_cal_circle))
        // The step counter must not survive while its in-memory samples disappear.
        scenario!!.recreate()
        awaitText(text(R.string.shell_cal_line))
        listOf(R.string.shell_cal_line, R.string.shell_cal_circle, R.string.shell_cal_zigzag).forEachIndexed { index, prompt ->
            awaitText(text(prompt))
            compose.onNodeWithTag("ink_canvas").performScrollTo().performTouchInput {
                swipe(start = percentOffset(.75f, .4f), end = percentOffset(.25f, .6f), durationMillis = 400)
            }
            click(text(if (index == 2) R.string.shell_finish else R.string.shell_next), scroll = true)
        }
        awaitText(text(R.string.shell_hero))
        val stored = runBlocking { settings.settings.first() }
        assertTrue(stored.onboardingDone)
        assertTrue(stored.noiseFactor in .8f..1.4f)
        assertEquals(stored.noiseFactor, stored.fingerNoiseFactor, .00001f)
        assertEquals(1f, stored.stylusNoiseFactor, .00001f)
    }

    @Test fun favoritesSearchAndDailyGoalSurviveActivityRelaunch() {
        launchReady()
        click(text(R.string.shell_library, "en"))
        awaitText(text(R.string.shell_library_subtitle, "en"))
        val glyph = "kufic.alif.isolated"
        compose.onNodeWithTag("favorite_$glyph").performClick()
        compose.waitUntil(30_000) { runBlocking { glyph in settings.settings.first().favoriteGlyphIds } }
        compose.onNodeWithTag("library_favorites").performClick()
        compose.onNodeWithTag("library_search").performTextReplacement("أَ")
        compose.onNodeWithTag("glyph_$glyph").assertExists()
        compose.onNodeWithTag("favorite_$glyph").assertIsOn()
        click(text(R.string.shell_home, "en"))
        // Align the whole card: its horizontal row cannot scroll a clipped child vertically.
        compose.onNode(hasScrollToNodeAction()).performScrollToIndex(2)
        compose.onNodeWithTag("daily_goal_10").assertIsDisplayed().performClick()
        compose.waitUntil(30_000) { runBlocking { settings.settings.first().dailyGoal == 10 } }
        scenario!!.close(); scenario = ActivityScenario.launch(MainActivity::class.java)
        awaitText(text(R.string.shell_hero, "en"))
        assertEquals(10, runBlocking { settings.settings.first().dailyGoal })
        click(text(R.string.shell_library, "en"))
        awaitText(text(R.string.shell_library_subtitle, "en"))
        compose.onNodeWithTag("library_favorites").performClick()
        compose.onNodeWithTag("library_search").performTextReplacement("أَ")
        compose.onNodeWithTag("glyph_$glyph").assertExists()
        compose.onNodeWithTag("favorite_$glyph").assertIsOn()
        assertEquals(setOf(glyph), runBlocking { settings.settings.first().favoriteGlyphIds })
    }

    @Test fun lessonHistorySheetPreservesTheUnsavedDraftAndItsSavedStroke() {
        launchReady()
        click(text(R.string.shell_library, "en")); awaitText(text(R.string.shell_library_subtitle, "en"))
        compose.onNodeWithTag("glyph_kufic.alif.isolated").performClick()
        awaitText(text(R.string.practice_lesson, "en"))
        compose.onNodeWithTag("ink_canvas").performScrollTo().performTouchInput {
            swipe(start = percentOffset(.5f, .3f), end = percentOffset(.5f, .7f), durationMillis = 400)
        }
        fun fingerprint(): List<Int> {
            val pixels = compose.onNodeWithTag("ink_canvas").performScrollTo().captureToImage().toPixelMap()
            return buildList { for (y in 0 until pixels.height step 8) for (x in 0 until pixels.width step 8) add(pixels[x, y].toArgb()) }
        }
        val before = fingerprint()
        compose.onNodeWithTag("lesson_history").performScrollTo().performClick()
        compose.waitUntil(30_000) { compose.onAllNodesWithTag("history_empty").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("history_back").performClick()
        compose.waitUntil(30_000) { compose.onAllNodesWithTag("history_back").fetchSemanticsNodes().isEmpty() }
        assertEquals(before, fingerprint())
        compose.onNodeWithTag("lesson_submit").performScrollTo().assertIsEnabled().performClick()
        compose.waitUntil(30_000) { runBlocking { database.dao().allAttempts().size == 1 } }
        val attempt = runBlocking { database.dao().allAttempts().single() }
        val strokes = Json { ignoreUnknownKeys = true }.decodeFromString<List<Stroke>>(attempt.strokesJson)
        assertEquals("kufic.alif.isolated", attempt.glyphId)
        val stroke = strokes.single()
        assertEquals(InputTool.FINGER, stroke.tool)
        assertTrue(stroke.points.size > 2)
        assertTrue(stroke.points.all { kotlin.math.abs(it.x - 6f) < .05f })
        assertTrue(stroke.points.last().y - stroke.points.first().y > 3f)
        assertTrue(stroke.points.last().tMs > stroke.points.first().tMs)
    }

    @Test fun englishAndDarkAppearancePersistAfterActivityIsClosedAndRelaunched() {
        launchReady("ar"); click(text(R.string.shell_settings)); awaitText(text(R.string.shell_settings_subtitle))
        click(text(R.string.shell_english)); awaitText(text(R.string.shell_settings_subtitle, "en"))
        click(text(R.string.shell_dark, "en"), scroll = true)
        compose.waitUntil(30_000) { runBlocking { settings.settings.first().let { it.language == "en" && it.theme == "dark" } } }
        compose.onNode(hasText(text(R.string.shell_dark, "en")) and hasClickAction()).assertIsSelected()
        scenario!!.close(); scenario = ActivityScenario.launch(MainActivity::class.java)
        awaitText(text(R.string.shell_hero, "en")); click(text(R.string.shell_settings, "en")); awaitText(text(R.string.shell_settings_subtitle, "en"))
        compose.onNode(hasText(text(R.string.shell_english, "en")) and hasClickAction()).assertIsSelected()
        compose.onNode(hasText(text(R.string.shell_dark, "en")) and hasClickAction()).performScrollTo().assertIsSelected()
        assertEquals("dark", runBlocking { settings.settings.first().theme })
    }
    @Test fun studioAutosaveSurvivesActivityCloseAndGalleryReopensTheSameArtwork() {
        launchReady(); click(text(R.string.shell_create, "en")); awaitText(text(R.string.studio_title, "en"))
        val title = "Midad persistence study"
        compose.onNode(hasSetTextAction()).performTextReplacement(title)
        compose.onNodeWithTag("studio_canvas").performTouchInput {
            swipe(start = percentOffset(.3f, .4f), end = percentOffset(.7f, .6f), durationMillis = 400)
        }
        compose.waitUntil(30_000) { runBlocking { database.dao().allLawhas().any { it.title == title && decodeStudioDocument(it.canvasJson).strokes.size == 1 } } }
        val saved = runBlocking { database.dao().allLawhas().single { it.title == title } }
        val original = decodeStudioDocument(saved.canvasJson)
        scenario!!.close(); scenario = ActivityScenario.launch(MainActivity::class.java)
        awaitText(text(R.string.shell_hero, "en")); click(text(R.string.shell_gallery, "en")); awaitText(title)
        compose.onNodeWithText(title).performClick(); awaitText(text(R.string.studio_title, "en"))
        compose.onNode(hasSetTextAction() and hasText(title)).assertExists()
        val reopened = runBlocking { database.dao().lawha(saved.id)!! }
        assertEquals(original, decodeStudioDocument(reopened.canvasJson)); assertEquals(1, runBlocking { database.dao().allLawhas().size })
    }
}
