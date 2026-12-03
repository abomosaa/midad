package com.example.midad.ui.insights

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.platform.app.InstrumentationRegistry
import com.example.midad.R
import com.example.midad.core.GlyphTemplate
import com.example.midad.data.AttemptSummary
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.text.NumberFormat
import java.util.Locale

class InsightsScreenTest {
    @get:Rule val compose = createComposeRule()
    private val alif = GlyphTemplate("kufic", "kufic.alif.isolated", "ا", emptyList())

    @Test fun emptyHistoryHasNoInventedScoresOrTrend() {
        compose.setContent { MaterialTheme { HistoryScreen(listOf(alif), emptyList(), onBack = {}, onPractice = {}) } }
        compose.onNodeWithTag("history_empty").assertExists()
        compose.onNodeWithTag("history_chart").assertDoesNotExist()
        compose.onNodeWithTag("history_summary_best").assertDoesNotExist()
    }

    @Test fun loadingNeverBrieflyClaimsHistoryIsEmpty() {
        compose.setContent { MaterialTheme { HistoryScreen(listOf(alif), emptyList(), loading = true, onBack = {}, onPractice = {}) } }
        compose.onNodeWithTag("history_loading").assertExists()
        compose.onNodeWithTag("history_empty").assertDoesNotExist()
    }

    @Test fun failedHistoryShowsRetryWithoutClaimingAnEmptyHistory() {
        var retries = 0
        compose.setContent { MaterialTheme { HistoryScreen(listOf(alif), emptyList(), onBack = {}, onPractice = {}, error = true, onRetry = { retries++ }) } }
        compose.onNodeWithTag("history_error").assertExists()
        compose.onNodeWithTag("history_empty").assertDoesNotExist()
        compose.onNodeWithTag("history_retry").performClick()
        compose.runOnIdle { assertEquals(1, retries) }
    }

    @Test fun mixedGuideHistoryDoesNotPresentAnAggregateImprovementChart() {
        val other = GlyphTemplate("ruqah", "ruqah.ba.isolated", "ب", emptyList())
        val attempts = listOf(AttemptSummary("a", alif.glyphId, "FREE", .4f, 100), AttemptSummary("b", other.glyphId, "TRACE", .95f, 200))
        compose.setContent { MaterialTheme { HistoryScreen(listOf(alif, other), attempts, onBack = {}, onPractice = {}) } }
        compose.onNodeWithTag("history_list").assertExists()
        compose.onNodeWithTag("history_summary_best").assertDoesNotExist()
        compose.onNodeWithTag("history_summary_delta").assertDoesNotExist()
        compose.onNodeWithTag("history_chart").assertDoesNotExist()
    }

    @Test fun explicitAppLanguageUpdatesFormattingWithoutChangingTheDeviceLocale() {
        var language by mutableStateOf("ar")
        val deviceLocale = Locale.getDefault()
        val attempts = listOf(AttemptSummary("language-attempt", alif.glyphId, "FREE", .8f, 100))
        compose.setContent { MaterialTheme { HistoryScreen(listOf(alif), attempts, glyphId = alif.glyphId,
            onBack = {}, onPractice = {}, language = language) } }
        fun expected(tag: String) = NumberFormat.getPercentInstance(Locale.forLanguageTag(tag)).apply { maximumFractionDigits = 0 }.format(.8f)
        compose.onNodeWithTag("history_summary_best_value").assertTextEquals(expected("ar"))
        compose.runOnIdle { language = "en" }
        compose.onNodeWithTag("history_summary_best_value").assertTextEquals(expected("en"))
        compose.runOnIdle { assertEquals(deviceLocale, Locale.getDefault()) }
    }

    @Test fun perGuideSummaryAndPracticeCallbackUseTheRequestedGuide() {
        var practiced: String? = null
        val attempts = listOf(AttemptSummary("other", "ruqah.ba.isolated", "FREE", 1f, 400), AttemptSummary("new", alif.glyphId, "FREE", .8f, 300), AttemptSummary("old", alif.glyphId, "TRACE", .4f, 100))
        compose.setContent { MaterialTheme { HistoryScreen(listOf(alif), attempts, glyphId = alif.glyphId, onBack = {}, onPractice = { practiced = it }) } }
        val expected = NumberFormat.getPercentInstance(Locale.getDefault()).apply { maximumFractionDigits = 0 }.format(.8f)
        compose.onNodeWithTag("history_summary_best_value").assertTextEquals(expected)
        compose.onNodeWithTag("history_summary_latest_value").assertTextEquals(expected)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val number = NumberFormat.getNumberInstance(Locale.getDefault()).apply { maximumFractionDigits = 1 }.format(40)
        val delta = context.getString(R.string.insights_percentage_points, context.getString(R.string.insights_positive, number))
        compose.onNodeWithTag("history_summary_delta_value").assertTextEquals(delta)
        compose.onNodeWithTag("history_list").performScrollToNode(hasTestTag("history_practice_new"))
        compose.onNodeWithTag("history_practice_new").performClick()
        compose.runOnIdle { assertEquals(alif.glyphId, practiced) }
    }

    @Test fun goalCompletionIsCappedAndChangingGoalRevealsRemainingAttempts() {
        var goal by mutableIntStateOf(5)
        var openedHistory = false
        compose.setContent { MaterialTheme { DailyGoalCard(goal, 7, { goal = it }, { openedHistory = true }) } }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.onNodeWithTag("daily_goal_progress").assertTextEquals(context.getString(R.string.insights_goal_progress, 5, 5))
        compose.onNodeWithTag("daily_goal_complete").assertExists()
        compose.onNodeWithTag("daily_goal_10").performClick()
        compose.onNodeWithTag("daily_goal_complete").assertDoesNotExist()
        compose.onNodeWithTag("daily_goal_remaining").assertExists()
        compose.onNodeWithTag("daily_goal_progress").assertTextEquals(context.getString(R.string.insights_goal_progress, 7, 10))
        compose.runOnIdle { assertEquals(10, goal) }
        compose.onNodeWithTag("daily_goal_history").performClick()
        compose.runOnIdle { assertEquals(true, openedHistory) }
    }
}
