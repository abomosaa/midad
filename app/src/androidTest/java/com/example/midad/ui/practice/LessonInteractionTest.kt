package com.example.midad.ui.practice

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.platform.app.InstrumentationRegistry

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.example.midad.core.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicReference

class LessonInteractionTest {
    @get:Rule val compose = createComposeRule()
    @Test fun touchDrawsOneContinuousStrokeWithIncreasingTime() {
        val captured = AtomicReference<Stroke?>()
        compose.setContent { MaterialTheme {
            var strokes by remember { mutableStateOf<List<Stroke>>(emptyList()) }
            InkCanvas(strokes, { captured.set(it); strokes = strokes + it }, Modifier.size(300.dp))
        } }
        compose.onNodeWithTag("ink_canvas").performTouchInput { swipe(Offset(width * .2f, height * .3f), Offset(width * .8f, height * .7f), 400) }
        compose.runOnIdle {
            val s = requireNotNull(captured.get()); assertEquals(InputTool.FINGER, s.tool); assertTrue(s.points.size > 2)
            assertTrue(s.points.last().tMs > s.points.first().tMs); assertTrue(s.points.last().x > s.points.first().x)
        }
    }
    @Test fun stylusMotionEventsPreserveToolPressureAndHistoricalPositions() {
        val captured = AtomicReference<Stroke?>()
        val announced = AtomicReference<InputTool?>()
        var host: View? = null
        var changes = 0
        compose.setContent {
            val view = LocalView.current
            SideEffect { host = view }
            MaterialTheme { InkCanvas(emptyList(), { captured.set(it) }, Modifier.size(300.dp), stylusOnly = true,
                onInputToolChange = { announced.set(it); changes++ }) }
        }
        compose.waitForIdle()
        val bounds = compose.onNodeWithTag("ink_canvas").fetchSemanticsNode().boundsInRoot
        val start = Offset(bounds.left + bounds.width * .2f, bounds.top + bounds.height * .3f)
        val middle = Offset(bounds.left + bounds.width * .5f, bounds.top + bounds.height * .5f)
        val finish = Offset(bounds.left + bounds.width * .8f, bounds.top + bounds.height * .7f)
        val now = SystemClock.uptimeMillis()
        val properties = arrayOf(MotionEvent.PointerProperties().apply { id = 7; toolType = MotionEvent.TOOL_TYPE_STYLUS })
        fun coordinates(p: Offset, value: Float) = MotionEvent.PointerCoords().apply { x = p.x; y = p.y; pressure = value; size = .2f }
        fun event(action: Int, time: Long, point: Offset, pressure: Float): MotionEvent = MotionEvent.obtain(
            now, time, action, 1, properties, arrayOf(coordinates(point, pressure)), 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_STYLUS, 0)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            event(MotionEvent.ACTION_DOWN, now, start, .3f).let { e -> try { requireNotNull(host).dispatchTouchEvent(e) } finally { e.recycle() } }
            event(MotionEvent.ACTION_MOVE, now + 16, middle, .5f).let { e ->
                try {
                    e.addBatch(now + 32, arrayOf(coordinates(finish, .85f)), 0)
                    requireNotNull(host).dispatchTouchEvent(e)
                } finally { e.recycle() }
            }
            event(MotionEvent.ACTION_UP, now + 48, finish, .9f).let { e -> try { requireNotNull(host).dispatchTouchEvent(e) } finally { e.recycle() } }
        }
        compose.waitUntil(10_000) { captured.get() != null }
        compose.runOnIdle {
            val stroke = requireNotNull(captured.get())
            assertEquals(InputTool.STYLUS, stroke.tool); assertEquals(InputTool.STYLUS, announced.get()); assertEquals(1, changes)
            assertTrue(stroke.points.any { it.tMs == now + 16 })
            assertTrue(stroke.points.any { it.pressure < .4f }); assertTrue(stroke.points.any { it.pressure > .8f })
            assertTrue(stroke.points.last().x > stroke.points.first().x)
        }
    }

    @Test fun changingGuideOpacityDuringDrawingDoesNotCancelTheActiveStroke() {
        val captured = AtomicReference<Stroke?>()
        var opacity by mutableFloatStateOf(.1f)
        compose.setContent { MaterialTheme { InkCanvas(emptyList(), { captured.set(it) }, Modifier.size(300.dp), guideOpacity = opacity) } }
        compose.onNodeWithTag("ink_canvas").performTouchInput {
            down(Offset(width * .2f, height * .5f)); moveTo(Offset(width * .4f, height * .5f))
        }
        compose.runOnIdle { opacity = .6f }
        compose.onNodeWithTag("ink_canvas").performTouchInput { moveTo(Offset(width * .8f, height * .5f)); up() }
        compose.runOnIdle {
            val stroke = requireNotNull(captured.get())
            assertTrue(stroke.points.first().x < 250f); assertTrue(stroke.points.last().x > 750f)
            assertEquals(InputTool.FINGER, stroke.tool)
        }
    }

    @Test fun lessonUsesFingerCalibrationAndControlsKeepTheAttemptReady() {
        val completed = AtomicReference<Pair<Attempt, Feedback>?>()
        var opacityValue: Float? = null
        var gridValue: Boolean? = null
        var historyClicks = 0
        val template = GlyphTemplate("kufic", "test.offset", "ا", listOf(TemplateStroke("s1", 1, listOf(listOf(2f, 5f), listOf(8f, 5f)))), box = Box(10f, 10f), baselineY = 5f)
        compose.setContent { MaterialTheme {
            LessonScreen(template, Calibration(.8f), false, false, null, {}, { a, f -> completed.set(a to f) }, {}, false,
                onGuideOpacityChange = { opacityValue = it }, onGridChange = { gridValue = it },
                fingerCalibration = Calibration(1.4f), stylusCalibration = Calibration(.8f), onHistory = { historyClicks++ })
        } }
        compose.onNodeWithTag("ink_canvas").performScrollTo().performTouchInput {
            val y = height / 2f + width * .0381356f
            swipe(Offset(width * .2458f, y), Offset(width * .7542f, y), 400)
        }
        compose.onNodeWithTag("guide_opacity").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(.55f) }
        compose.onNodeWithTag("lesson_grid_toggle").performScrollTo().performClick()
        compose.onNodeWithTag("lesson_history").performScrollTo().performClick()
        compose.onNodeWithTag("lesson_submit").performScrollTo().assertIsEnabled().performClick()
        compose.waitUntil(10_000) { completed.get() != null }
        compose.runOnIdle {
            assertEquals(.55f, requireNotNull(opacityValue), .001f); assertEquals(false, gridValue); assertEquals(1, historyClicks)
            val (attempt, feedback) = requireNotNull(completed.get())
            assertEquals(InputTool.FINGER, attempt.strokes.single().tool)
            assertEquals(ScoringEngine.score(attempt, template, Calibration(1.4f)).total, feedback.total, .00001f)
            assertTrue(feedback.total > ScoringEngine.score(attempt, template, Calibration(.8f)).total)
        }
    }

    @Test fun stylusOnlyRejectsFingerDrawing() {
        var count = 0
        var toolChanges = 0
        compose.setContent { MaterialTheme { InkCanvas(emptyList(), { count++ }, Modifier.size(300.dp), stylusOnly = true, onInputToolChange = { toolChanges++ }) } }
        compose.onNodeWithTag("ink_canvas").performTouchInput { swipe(Offset(20f, 20f), Offset(180f, 180f), 300) }
        compose.runOnIdle { assertEquals(0, count); assertEquals(0, toolChanges) }
    }
    @Test fun tracedStrokeCanBeSubmittedAndRetriedWithoutDuplicateCompletion() {
        val result = AtomicReference<Feedback?>(); var completions = 0
        val template = GlyphTemplate("kufic", "test.line", "ا", listOf(TemplateStroke("s1", 1, listOf(listOf(2f, 5f), listOf(8f, 5f)))), box = Box(10f, 10f), baselineY = 5f)
        compose.setContent { MaterialTheme { LessonScreen(template, Calibration(), false, false, null, {}, { _, f -> completions++; result.set(f) }, {}, false) } }
        compose.onNodeWithTag("ink_canvas").performScrollTo().performTouchInput { swipe(Offset(width * .2458f, height / 2f), Offset(width * .7542f, height / 2f), 400) }
        compose.onNodeWithTag("lesson_submit").performScrollTo().performClick()
        compose.waitUntil(10000) { result.get() != null }
        compose.onNodeWithTag("lesson_feedback").assertExists()
        compose.runOnIdle { assertTrue(requireNotNull(result.get()).stars >= 2); assertEquals(1, completions) }
        compose.onNodeWithTag("lesson_retry").performScrollTo().performClick()
        compose.onNodeWithTag("lesson_submit").assertExists()
        compose.runOnIdle { assertEquals(1, completions) }
    }
}
