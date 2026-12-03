package com.example.midad.core

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

class ScoringEngineTest {
    private fun reference(vararg points: Pt) = GlyphTemplate("kufic", "test", "ا", listOf(
        TemplateStroke("s1", 1, points.map { listOf(it.x, it.y) }, tolerance = 0.25f)))
    private val vertical = reference(Pt(4f, 1f), Pt(4f, 9f))
    private val asymmetric = reference(Pt(8f, 1f), Pt(8f, 8f), Pt(2f, 8f), Pt(2f, 6f))
    private fun exact(template: GlyphTemplate, mode: Mode = Mode.TRACE) = Attempt(template.glyphId, mode, template.strokes.map { it.toStroke() })
    private fun transformed(attempt: Attempt, transform: (Pt) -> Pt) = attempt.copy(strokes = attempt.strokes.map { Stroke(it.points.map(transform)) })
    @Test fun referenceMatchesItselfExactlyIncludingComplexPath() {
        listOf(vertical, asymmetric).forEach { template ->
            val result = score(exact(template), template)
            assertEquals(1f, result.total, 0.00001f); assertEquals(3, result.stars)
            assertTrue(result.tips.isEmpty()); assertTrue(result.segments.all { it.severity == DeviationLevel.OK })
        }
    }
    @Test fun emptyInvalidAndWrongIdNeverScore() {
        assertEquals(0f, score(Attempt("test", Mode.TRACE, emptyList()), vertical).total, 0f)
        assertEquals(0f, score(Attempt("test", Mode.TRACE, listOf(Stroke(listOf(Pt(Float.NaN, Float.POSITIVE_INFINITY))))), vertical).total, 0f)
        assertEquals(0f, score(exact(vertical).copy(glyphId = "other"), vertical).total, 0f)
        assertEquals(0f, score(exact(vertical).copy(strokes = listOf(Stroke(listOf(Pt(4f, 1f))))), vertical).total, 0.1f)
    }
    @Test fun tracePositionMattersAndFixedTransformIsApplied() {
        val shifted = transformed(exact(asymmetric)) { it.copy(x = it.x + 10, y = it.y + 20) }
        assertTrue(score(shifted, asymmetric).total < 0.35f)
        assertEquals(1f, score(shifted.copy(canvasToTemplate = Affine(tx = -10f, ty = -20f)), asymmetric).total, 0.0001f)
    }
    @Test fun recallAllowsUniformScaleAndTranslationButNotMirrorOrRotation() {
        val shifted = transformed(exact(asymmetric, Mode.RECALL)) { it.copy(x = it.x * 0.5f + 30, y = it.y * 0.5f + 90) }
        assertEquals(1f, score(shifted, asymmetric).total, 0.001f)
        val mirrored = transformed(exact(asymmetric, Mode.RECALL)) { it.copy(x = 10f - it.x) }
        assertTrue(score(mirrored, asymmetric).metrics.shape < 0.85f)
        val feedback = score(rotate(exact(asymmetric, Mode.RECALL), 15f), asymmetric)
        assertTrue(feedback.metrics.angle < 0.95f); assertTrue(feedback.total < 0.95f)
        assertTrue(TipKey.TILT in feedback.tips || TipKey.ANGLE in feedback.tips)
    }
    @Test fun traceScaleChangesProportion() {
        val half = transformed(exact(asymmetric)) { it.copy(x = it.x * 0.5f, y = it.y * 0.5f) }
        assertTrue(score(half, asymmetric).metrics.proportion < 0.8f)
    }
    @Test fun reverseDirectionPenalizesDirectionWhilePreservingShapeOverlay() {
        val reversed = exact(asymmetric).copy(strokes = listOf(Stroke(asymmetric.strokes.first().toStroke().points.reversed())))
        val result = score(reversed, asymmetric)
        assertEquals(1f, result.metrics.shape, 0.001f); assertTrue(result.metrics.direction < 0.1f)
        assertTrue(TipKey.WRONG_DIRECTION in result.tips); assertTrue(result.total < 0.9f)
    }
    @Test fun strokeAssignmentForgivesGeometryButReportsSwappedOrder() {
        val two = vertical.copy(strokes = vertical.strokes + TemplateStroke("s2", 2, listOf(listOf(8f, 7f), listOf(9f, 7f))))
        val result = score(exact(two).copy(strokes = exact(two).strokes.reversed()), two)
        assertEquals(1f, result.metrics.shape, 0.001f); assertEquals(0f, result.metrics.order, 0.001f)
        assertTrue(TipKey.STROKE_ORDER in result.tips)
    }
    @Test fun missingAndExtraStrokesReduceScore() {
        val two = vertical.copy(strokes = vertical.strokes + TemplateStroke("s2", 2, listOf(listOf(8f, 7f), listOf(9f, 7f))))
        val result = score(exact(two).copy(strokes = exact(two).strokes.take(1)), two)
        assertTrue(result.total < 0.72f); assertTrue(TipKey.MISSING_STROKES in result.tips)
        val extra = exact(vertical).copy(strokes = exact(vertical).strokes + Stroke(listOf(Pt(0f, 0f), Pt(9f, 9f))))
        assertTrue(score(extra, vertical).total < 0.72f); assertTrue(TipKey.EXTRA_STROKES in score(extra, vertical).tips)
    }
    @Test fun unrelatedHorizontalStrokeIsBelowPassingRange() {
        val wrong = Attempt("test", Mode.TRACE, listOf(Stroke(listOf(Pt(0f, 5f), Pt(9f, 5f)))))
        assertTrue(score(wrong, vertical).total < 0.35f)
        assertTrue(score(wrong.copy(mode = Mode.FREE), vertical).total < 0.35f)
    }
    @Test fun smallNoiseIsForgivenAndLargerNoiseLowersMatch() {
        val path = Geometry.resample(asymmetric.strokes[0].toStroke().points, 128)
        val rng = Random(17)
        val noise = path.map { rng.nextFloat() * 2 - 1 to rng.nextFloat() * 2 - 1 }
        fun noisy(amount: Float) = Attempt("test", Mode.TRACE, listOf(Stroke(path.mapIndexed { i, p -> p.copy(x = p.x + noise[i].first * amount, y = p.y + noise[i].second * amount) })))
        val small = score(noisy(0.03f), asymmetric); val large = score(noisy(0.9f), asymmetric)
        assertTrue("small noise ${small.total}", small.total >= 0.85f)
        assertTrue("large ${large.total}, small ${small.total}", large.total < small.total)
    }
    @Test fun resamplingIsDensityInvariant() {
        val dense = exact(vertical).copy(strokes = exact(vertical).strokes.map { Stroke(Geometry.resample(it.points, 1024)) })
        assertEquals(score(exact(vertical), vertical).total, score(dense, vertical).total, 0.0001f)
        val points = Geometry.resample(listOf(Pt(0f, 0f), Pt(0f, 2f), Pt(2f, 2f)), 5)
        assertEquals(listOf(Pt(0f, 0f), Pt(0f, 1f), Pt(0f, 2f), Pt(1f, 2f), Pt(2f, 2f)), points)
    }
    @Test fun scoresAreBoundedAndDeterministicForAdversarialInput() {
        val rng = Random(902)
        repeat(120) {
            val strokes = List(rng.nextInt(0, 7)) { Stroke(List(rng.nextInt(0, 50)) { Pt(rng.nextFloat() * 100 - 50, rng.nextFloat() * 100 - 50) }) }
            val attempt = Attempt("test", Mode.entries[rng.nextInt(3)], strokes)
            val a = score(attempt, asymmetric, Calibration(if (it % 5 == 0) Float.NaN else rng.nextFloat() * 20))
            val b = score(attempt, asymmetric, Calibration(if (it % 5 == 0) Float.NaN else 1f))
            assertTrue(a.total.isFinite() && a.total in 0f..1f); assertTrue(a.stars in 0..3)
            assertEquals(b, score(attempt, asymmetric, Calibration(if (it % 5 == 0) Float.NaN else 1f)))
            assertTrue(a.segments.all { it.deviation.isFinite() })
        }
    }
    @Test fun calibrationBoundariesAndPreviousBestAreSafe() {
        assertEquals(0.8f, Calibration(-100f).boundedNoise, 0f); assertEquals(1.4f, Calibration(100f).boundedNoise, 0f)
        assertEquals(1f, Calibration(Float.POSITIVE_INFINITY).boundedNoise, 0f)
        assertEquals(0.2f, score(exact(vertical), vertical, previousBest = 0.8f).deltaVsBest!!, 0.0001f)
        assertNull(score(exact(vertical), vertical, previousBest = Float.NaN).deltaVsBest)
    }
    @Test fun separateDotMetadataIsScoredAsRequiredStroke() {
        val template = vertical.copy(dots = listOf(Dot(5f, 10f)))
        val withDot = exact(template).copy(strokes = exact(template).strokes + Stroke(listOf(Pt(5f, 10f))))
        assertTrue(score(exact(template), template).total < 0.72f)
        assertEquals(1f, score(withDot, template).total, 0.0001f)
    }
    @Test fun serializationRoundTripPreservesEngineInputsAndResult() {
        val json = Json { encodeDefaults = true }
        val template = json.decodeFromString<GlyphTemplate>(json.encodeToString(GlyphTemplate.serializer(), asymmetric))
        assertEquals(asymmetric, template)
        val result = score(exact(template), template)
        assertEquals(result, json.decodeFromString<Feedback>(json.encodeToString(Feedback.serializer(), result)))
    }
    @Test fun starThresholdsAreExplicit() {
        assertEquals(0, ScoringEngine.stars(0.549f)); assertEquals(1, ScoringEngine.stars(0.55f))
        assertEquals(2, ScoringEngine.stars(0.72f)); assertEquals(3, ScoringEngine.stars(0.86f))
    }
    @Test fun wordAnchorsMeasureBaselineAndSpacingAndRejectMissingAnchors() {
        val template = GlyphTemplate("kufic", "word", "نور", listOf(
            TemplateStroke("a", 1, listOf(listOf(10f, 1f), listOf(10f, 8f))),
            TemplateStroke("b", 2, listOf(listOf(6f, 2f), listOf(6f, 8f))),
            TemplateStroke("c", 3, listOf(listOf(2f, 3f), listOf(2f, 8f))),
        ), level = 3, form = "word", anchors = listOf(LetterAnchor("a"), LetterAnchor("b"), LetterAnchor("c")))
        val perfect = score(exact(template), template)
        assertEquals(1f, perfect.metrics.baseline!!, 0.0001f); assertEquals(1f, perfect.metrics.spacing!!, 0.0001f)
        assertEquals(1f, perfect.total, 0.0001f)
        val tilted = transformed(exact(template)) { it.copy(y = it.y + (it.x - 6f) * 0.2f) }
        assertTrue(score(tilted, template).metrics.baseline!! < 0.8f)
        val uneven = exact(template).copy(strokes = exact(template).strokes.mapIndexed { index, stroke ->
            if (index == 1) Stroke(stroke.points.map { it.copy(x = it.x + 1f) }) else stroke
        })
        assertTrue(score(uneven, template).metrics.spacing!! < 0.8f)
        assertNull(score(exact(template.copy(anchors = emptyList())), template.copy(anchors = emptyList())).metrics.baseline)
    }
    @Test fun malformedTemplatesAndTransformsReturnBoundedResultsWithoutCrashing() {
        val invalid = vertical.copy(dots = listOf(Dot(Float.MAX_VALUE, Float.MAX_VALUE)), unit = Float.NaN)
        assertTrue(score(exact(invalid), invalid).total.isFinite())
        assertEquals(0f, score(exact(vertical).copy(canvasToTemplate = Affine(a = Float.POSITIVE_INFINITY)), vertical).total, 0f)
        val noRef = vertical.copy(strokes = listOf(TemplateStroke("bad", 1, listOf(listOf(Float.NaN, 4f)))))
        assertEquals(0f, score(exact(vertical), noRef).total, 0f)
    }
    @Test fun missingDotCannotBeDilutedByManyCorrectBodyStrokes() {
        val bodies = (0 until 16).map { index -> TemplateStroke("body$index", index + 1, listOf(listOf(index * 3f, 1f), listOf(index * 3f, 8f))) }
        val dot = TemplateStroke("dot", 17, listOf(listOf(2f, 10f), listOf(2.4f, 10.4f)), role = "dot")
        val template = vertical.copy(strokes = bodies + dot, form = "word", level = 3)
        assertEquals(1f, score(exact(template), template).total, 0.0001f)
        assertTrue(score(exact(template).copy(strokes = bodies.map { it.toStroke() }), template).total < 0.35f)
        val extra = exact(template).copy(strokes = exact(template).strokes + Stroke(listOf(Pt(100f, 0f), Pt(100f, 8f))))
        assertTrue(score(extra, template).stars < 2)
    }
    @Test fun extraOrMisplacedDotsAreStructuralDifferences() {
        val dot = TemplateStroke("dot", 2, listOf(listOf(5f, 10f), listOf(5.4f, 10.4f)), role = "dot")
        val template = vertical.copy(strokes = vertical.strokes + dot)
        fun shifted(amount: Float) = exact(template).copy(strokes = exact(template).strokes.mapIndexed { index, stroke ->
            if (index == 1) Stroke(stroke.points.map { it.copy(y = it.y + amount) }) else stroke
        })
        assertTrue(score(shifted(-6f), template).total < 0.35f)
        assertTrue(score(exact(vertical).copy(strokes = exact(vertical).strokes + dot.toStroke()), vertical).total < 0.35f)
        assertTrue(score(shifted(-0.1f), template).total > 0.85f)
    }
    @Test fun hugeVirtualInputIsReadThroughBoundedSampling() {
        var reads = 0
        val points = object : AbstractList<Pt>() {
            override val size = 100_000_000
            override fun get(index: Int): Pt { reads++; return Pt(4f, 1f + index.toFloat() / (size - 1) * 8f) }
        }
        assertEquals(1f, score(Attempt("test", Mode.TRACE, listOf(Stroke(points))), vertical).total, 0.0001f)
        assertTrue("Raw points read $reads times", reads <= 4096)
        var strokeReads = 0
        val strokes = object : AbstractList<Stroke>() {
            override val size = 100_000_000
            override fun get(index: Int): Stroke { strokeReads++; return vertical.strokes.first().toStroke() }
        }
        assertTrue(score(Attempt("test", Mode.TRACE, strokes), vertical).total < 0.35f)
        assertTrue("Stroke list read $strokeReads times", strokeReads <= 128)
    }
    @Test fun curvedPathWithHighlyUnevenInputSpeedHasSameGuideMatch() {
        val vertices = asymmetric.strokes.first().toStroke().points
        val counts = listOf(200, 5, 100)
        val uneven = vertices.zipWithNext().flatMapIndexed { index, (a, b) ->
            List(counts[index]) { sample ->
                val f = sample.toFloat() / counts[index]
                Pt(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f, (sample * sample).toLong())
            }
        } + vertices.last()
        assertEquals(1f, score(Attempt("test", Mode.TRACE, listOf(Stroke(uneven))), asymmetric).total, 0.001f)
    }
    private fun rotate(attempt: Attempt, degrees: Float): Attempt {
        val r = degrees * PI.toFloat() / 180
        return transformed(attempt) { it.copy(x = it.x * cos(r) - it.y * sin(r), y = it.x * sin(r) + it.y * cos(r)) }
    }
}
