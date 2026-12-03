package com.example.midad.core

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

/** Test-only corpus integration: production core has no Android or asset dependency. */
class TemplateCorpusIntegrationTest {
    private val json = Json { ignoreUnknownKeys = true }
    private fun templates(): List<GlyphTemplate> {
        val directory = listOf(File("../app/src/main/assets/packs"), File("app/src/main/assets/packs"))
            .firstOrNull { it.isDirectory } ?: error("The checked-in curriculum pack is missing")
        return directory.walkTopDown().filter { it.isFile && it.extension == "json" }.sortedBy { it.path }.mapNotNull { file ->
            val text = file.readText()
            if (json.parseToJsonElement(text).jsonObject["glyphId"] == null) null else json.decodeFromString<GlyphTemplate>(text)
        }.toList()
    }
    @Test fun everyShippedGuideMatchesItselfAndBlankNeverPasses() {
        val all = templates()
        assertTrue("Expected both script packs and their forms", all.size >= 224)
        all.forEach { template ->
            val attempt = Attempt(template.glyphId, Mode.TRACE, template.strokes.map { it.toStroke() })
            assertEquals("Self match: ${template.glyphId}", 1f, score(attempt, template).total, 0.0001f)
            assertEquals("Blank: ${template.glyphId}", 0f, score(attempt.copy(strokes = emptyList()), template).total, 0f)
            assertEquals("Expert review cannot be invented: ${template.glyphId}", "unreviewed", template.provenance.reviewStatus)
            assertNull(template.provenance.reviewedBy)
        }
    }
    @Test fun allWordGuidesHaveRealAnchorsAndMeasurableBaselineAndSpacing() {
        val words = templates().filter { it.form == "word" }
        assertEquals(8, words.size)
        words.forEach { template ->
            assertTrue("Missing anchors: ${template.glyphId}", template.anchors.size >= 2)
            val result = score(Attempt(template.glyphId, Mode.TRACE, template.strokes.map { it.toStroke() }), template)
            assertEquals("Baseline: ${template.glyphId}", 1f, result.metrics.baseline!!, 0.0001f)
            assertEquals("Spacing: ${template.glyphId}", 1f, result.metrics.spacing!!, 0.0001f)
        }
    }
    @Test fun realRelatedLettersDoNotPassByDroppingOrAddingTheirDots() {
        val all = templates().associateBy { it.glyphId }
        for (script in listOf("kufic", "ruqah")) for ((from, target) in listOf("ha" to "jim", "jim" to "ha", "ta" to "tha", "tha" to "ta", "dal" to "dhal", "ra" to "zay")) {
            val source = all.getValue("$script.$from.isolated")
            val guide = all.getValue("$script.$target.isolated")
            for (mode in Mode.entries) {
                val result = score(Attempt(guide.glyphId, mode, source.strokes.map { it.toStroke() }), guide)
                assertTrue("$script $from -> $target $mode: ${result.total}", result.total < 0.35f)
            }
        }
    }
    @Test fun actualAsymmetricGuidesDetectScaleMirrorAndDirectionChanges() {
        val all = templates().associateBy { it.glyphId }
        for (id in listOf("kufic.kaf.isolated", "ruqah.ayn.isolated")) {
            val guide = all.getValue(id)
            val original = guide.strokes.map { it.toStroke() }
            fun modify(transform: (Pt) -> Pt) = original.map { Stroke(it.points.map(transform)) }
            val scaled = modify { it.copy(x = it.x * 0.5f + 20f, y = it.y * 0.5f + 30f) }
            assertEquals("Recall uniform alignment: $id", 1f, score(Attempt(id, Mode.RECALL, scaled), guide).total, 0.001f)
            assertTrue("Trace fixed mapping: $id", score(Attempt(id, Mode.TRACE, scaled), guide).total < 0.35f)
            val mirror = score(Attempt(id, Mode.FREE, modify { it.copy(x = guide.box.w - it.x) }), guide)
            assertTrue("Mirror shape: $id", mirror.metrics.shape < 0.95f)
            val reverse = score(Attempt(id, Mode.TRACE, original.map { Stroke(it.points.reversed()) }), guide)
            assertTrue("Reverse direction: $id", reverse.metrics.direction < 0.2f)
            assertTrue("Reverse total: $id", reverse.total < 0.86f)
        }
    }
    @Test fun similarShapesExposeTechniqueDifferencesWithoutPretendingToRecognizeText() {
        val all = templates().associateBy { it.glyphId }
        for ((from, target) in listOf("ra" to "dal", "dal" to "ra", "ha" to "ayn", "ayn" to "ha")) {
            val source = all.getValue("ruqah.$from.isolated")
            val guide = all.getValue("ruqah.$target.isolated")
            val wrong = score(Attempt(guide.glyphId, Mode.FREE, source.strokes.map { it.toStroke() }), guide)
            val exact = score(Attempt(guide.glyphId, Mode.FREE, guide.strokes.map { it.toStroke() }), guide)
            assertTrue("$from -> $target heading differences", wrong.metrics.angle < exact.metrics.angle)
            assertTrue("$from -> $target cannot equal the exact guide", wrong.total < exact.total - 0.05f)
        }
    }
}
