package com.example.midad.ui.studio

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.platform.app.InstrumentationRegistry
import com.example.midad.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicReference

class StudioInputTest {
    @get:Rule val compose = createComposeRule()
    @Test fun drawnStrokeIsAutosavedAndUndoPersistsPreviousDocument() {
        val saved = AtomicReference<StudioDocument?>(null)
        compose.setContent { MaterialTheme { StudioScreen(null, {}, { _, json -> saved.set(decodeStudioDocument(json)) }) } }
        compose.onNodeWithTag("studio_canvas").performTouchInput {
            swipe(start = percentOffset(.3f, .4f), end = percentOffset(.7f, .6f), durationMillis = 400)
        }
        compose.waitUntil(5_000) { saved.get()?.strokes?.size == 1 }
        assertEquals(0, saved.get()!!.strokes.single().layer)
        val undo = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.studio_undo)
        compose.onNodeWithText(undo).performClick()
        compose.waitUntil(5_000) { saved.get()?.strokes?.isEmpty() == true }
    }
}
