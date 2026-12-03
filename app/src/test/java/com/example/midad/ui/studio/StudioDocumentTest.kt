package com.example.midad.ui.studio

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class StudioDocumentTest {
    @Test fun roundTripPreservesIndependentStrokeAppearanceAndVisibility() {
        val d = StudioDocument(height = 1778f, paper = 0xFFFFFFFF, hiddenLayers = setOf(1), strokes = listOf(
            StudioStroke(listOf(StudioPoint(100f, 200f, .3f), StudioPoint(300f, 500f, .8f)), ink = 0xFF123456, width = 17f, angle = 23f, layer = 1, symmetry = 8, mirror = true),
            StudioStroke(listOf(StudioPoint(200f, 700f)), ink = 0xFF000000, width = 5f, angle = 90f, layer = 2),
        ))
        assertEquals(d, decodeStudioDocument(studioJson.encodeToString(d)))
    }
    @Test fun malformedAndUnsupportedDocumentsAreRejected() {
        listOf("not json", "[]", "{\"schema\":99}", "{\"width\":0}", "{\"height\":100000}",
            "{\"hiddenLayers\":[9]}", "{\"guide\":4}", "{\"paper\":-1}",
            "{\"strokes\":[{\"points\":[{\"x\":1,\"y\":1}],\"layer\":4}]}",
            "{\"strokes\":[{\"points\":[{\"x\":-1,\"y\":1}]}]}",
            "{\"strokes\":[{\"points\":[{\"x\":1,\"y\":1,\"pressure\":2}]}]}",
            "{\"strokes\":[{\"points\":[],\"symmetry\":1000}]}").forEach {
            assertTrue(it, runCatching { decodeStudioDocument(it) }.isFailure)
        }
    }
    @Test fun futureMetadataDoesNotLoseExistingArtwork() {
        val d = decodeStudioDocument("{\"schema\":1,\"futureMetadata\":\"ignored\",\"strokes\":[{\"points\":[{\"x\":50,\"y\":60}]}]}")
        assertEquals(50f, d.strokes.single().points.single().x, 0f)
        assertEquals(1, d.strokes.single().symmetry)
    }
    @Test fun excessiveStrokeCountIsRejected() {
        val raw = studioJson.encodeToString(StudioDocument(strokes = List(10001) { StudioStroke(emptyList()) }))
        assertTrue(runCatching { decodeStudioDocument(raw) }.isFailure)
    }
}
