package com.example.midad.core

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class InputToolTest {
    private val oldStrokeJson = """{"points":[{"x":4.0,"y":1.0},{"x":4.0,"y":9.0}]}"""
    @Test fun legacyStrokeJsonDefaultsToFingerAndKeepsPoints() {
        val old = Json.decodeFromString<Stroke>(oldStrokeJson)
        assertEquals(InputTool.FINGER, old.tool)
        assertEquals(listOf(Pt(4f, 1f), Pt(4f, 9f)), old.points)
        val oldAttempt = Json.decodeFromString<Attempt>("""{"glyphId":"alif","mode":"TRACE","strokes":[$oldStrokeJson]}""")
        assertEquals(InputTool.FINGER, oldAttempt.strokes.single().tool)
        assertEquals(Affine(), oldAttempt.canvasToTemplate)
    }
    @Test fun inputToolSurvivesStrokeAndAttemptSerialization() {
        for (tool in InputTool.entries) {
            val stroke = Stroke(listOf(Pt(1f, 2f, 50, 0.6f), Pt(2f, 3f, 90, 0.8f)), tool)
            val json = Json { encodeDefaults = true }
            val encoded = json.encodeToString(Stroke.serializer(), stroke)
            assertTrue(encoded.contains("\"tool\":\"${tool.name}\""))
            assertEquals(stroke, json.decodeFromString<Stroke>(encoded))
            val attempt = Attempt("alif", Mode.FREE, listOf(stroke))
            assertEquals(attempt, json.decodeFromString<Attempt>(json.encodeToString(Attempt.serializer(), attempt)))
        }
    }
    @Test fun scoringUsesGeometryIndependentlyOfInputTool() {
        val guide = GlyphTemplate("kufic", "alif", "ا", listOf(TemplateStroke("s1", 1, listOf(listOf(4f, 1f), listOf(4f, 9f)))))
        val points = listOf(Pt(4.02f, 1f), Pt(3.98f, 4f), Pt(4f, 9f))
        for (mode in Mode.entries) {
            val finger = score(Attempt("alif", mode, listOf(Stroke(points, InputTool.FINGER))), guide, Calibration(1.2f))
            val stylus = score(Attempt("alif", mode, listOf(Stroke(points, InputTool.STYLUS))), guide, Calibration(1.2f))
            assertEquals(finger, stylus)
        }
    }
}
