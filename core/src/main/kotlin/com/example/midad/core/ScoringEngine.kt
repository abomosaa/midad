package com.example.midad.core

import kotlin.math.*

/** Deterministic guide matching; never artistic judgement or text recognition. */
object ScoringEngine {
    private const val MAX_STROKES = 64
    private const val N = 64
    private const val EPS = 0.00001f
    private data class Reference(val index: Int, val stroke: TemplateStroke, val points: List<Pt>)
    private data class Pairing(val reference: Reference, val observedIndex: Int, val points: List<Pt>, val reversed: Boolean, val geometric: Float)

    fun score(attempt: Attempt, template: GlyphTemplate, profile: Calibration = Calibration(), previousBest: Float? = null): Feedback {
        if (attempt.glyphId != template.glyphId) return emptyFeedback(TipKey.SHAPE, previousBest)
        if (template.strokes.size > MAX_STROKES || template.dots.size > MAX_STROKES - template.strokes.size) return emptyFeedback(TipKey.SHAPE, previousBest)
        val nonemptyCount = attempt.strokes.take(MAX_STROKES).count { it.points.isNotEmpty() }.toLong() + (attempt.strokes.size - MAX_STROKES).coerceAtLeast(0)
        val unit = template.unit.takeIf { it.isFinite() && it > EPS } ?: 1f
        val references = template.strokes.take(MAX_STROKES).sortedBy { it.order }.mapIndexedNotNull { index, s ->
            Geometry.prepare(s.toStroke().points, N).takeIf { it.isNotEmpty() }?.let { Reference(index, s, it) }
        }.toMutableList()
        template.dots.take((MAX_STROKES - references.size).coerceAtLeast(0)).forEachIndexed { i, dot ->
            if (dot.x.isFinite() && dot.y.isFinite() && abs(dot.x) <= 1e6f && abs(dot.y) <= 1e6f) {
                val s = TemplateStroke("dot${i + 1}", references.size + 1, listOf(listOf(dot.x, dot.y)), tolerance = max(0.2f, dot.r), role = "dot")
                references += Reference(references.size, s, Geometry.prepare(s.toStroke().points, N))
            }
        }
        if (references.isEmpty()) return emptyFeedback(TipKey.SHAPE, previousBest)
        var observed = attempt.strokes.take(MAX_STROKES).mapNotNull { stroke ->
            Geometry.prepare(Geometry.clean(stroke.points).map(attempt.canvasToTemplate::map), N).takeIf { it.isNotEmpty() }
        }
        if (observed.isEmpty()) return emptyFeedback(TipKey.EMPTY, previousBest)
        if (attempt.mode != Mode.TRACE) observed = align(observed, references.map { it.points })
        val available = observed.indices.toMutableSet()
        val pairings = mutableListOf<Pairing>()
        for (reference in references) {
            if (available.isEmpty()) break
            val candidate = available.minBy { roughDistance(observed[it], reference.points) }
            available.remove(candidate)
            val a = observed[candidate]
            val tolerance = reference.stroke.tolerance.takeIf { it.isFinite() && it >= 0f }?.coerceAtMost(unit * 4) ?: 0.35f * unit
            val tol = tolerance * profile.boundedNoise
            val direct = pointDistance(a, reference.points, tol)
            val backwards = pointDistance(a, reference.points.asReversed(), tol)
            val reversed = backwards + 0.0001f < direct
            val b = if (reversed) reference.points.asReversed() else reference.points
            val mean = min(if (reversed) backwards else direct, Geometry.dtwDistance(a, b, tol))
            val distance = max(mean, localDeviation(a, b, tol) * 0.7f)
            pairings += Pairing(reference, candidate, a, reversed, distance)
        }
        val count = max(references.size.toLong(), nonemptyCount).coerceAtLeast(1L).toFloat()
        val coverage = pairings.size.toFloat() / count
        val order = pairings.count { it.observedIndex == it.reference.index }.toFloat() / count
        val shape = bounded(1f - pairings.map { it.geometric }.average().toFloat() / unit / 1.5f) * coverage
        val direction = average(pairings.map { pair ->
            val ref = if (pair.reversed) pair.reference.points.asReversed() else pair.reference.points
            val ordinary = Geometry.directionSimilarity(pair.points, ref)
            val similarity = if (Geometry.length(ref) > unit * 1.5f) ordinary * 0.6f + endpointDirection(pair.points, ref) * 0.4f else ordinary
            if (pair.reversed) 1f - similarity else similarity
        }) * coverage
        val proportion = proportion(observed.flatten(), references.flatMap { it.points }, template, unit) * coverage
        val angle = average(pairings.map { angleSimilarity(it, unit) }) * coverage
        val steadiness = average(pairings.map { pair ->
            val excess = max(0f, Geometry.roughness(pair.points) - Geometry.roughness(pair.reference.points))
            bounded(1f - excess / (0.16f * profile.boundedNoise))
        }) * coverage
        val word = wordMetrics(pairings, template.anchors, unit)
        val metrics = Metrics(bounded(order), bounded(direction), bounded(shape), bounded(proportion), bounded(angle), bounded(steadiness), word.first, word.second)
        val weights = when (template.level) {
            0 -> floatArrayOf(0.08f, 0.08f, 0.32f, 0.08f, 0.20f, 0.24f)
            1 -> floatArrayOf(0.10f, 0.18f, 0.40f, 0.14f, 0.10f, 0.08f)
            else -> floatArrayOf(0.10f, 0.14f, 0.36f, 0.22f, 0.10f, 0.08f)
        }.toMutableList()
        val values = mutableListOf(metrics.order, metrics.direction, metrics.shape, metrics.proportion, metrics.angle, metrics.steadiness)
        val metricTips = mutableListOf(TipKey.STROKE_ORDER, TipKey.WRONG_DIRECTION, TipKey.SHAPE, TipKey.PROPORTION, TipKey.ANGLE, TipKey.WOBBLE)
        metrics.baseline?.let { values += it; weights += 0.1f; metricTips += TipKey.BASELINE }
        metrics.spacing?.let { values += it; weights += 0.1f; metricTips += TipKey.SPACING }
        val weighted = values.indices.sumOf { (values[it] * weights[it]).toDouble() }.toFloat() / weights.sum()
        val geometricTotal = bounded(weighted * metrics.shape.pow(0.65f))
        val countMismatch = observed.size != references.size || nonemptyCount != references.size.toLong()
        val dotMismatch = references.filter { it.stroke.role == "dot" }.any { reference ->
            val pair = pairings.find { it.reference.index == reference.index }
            pair == null || !dotLike(pair.points, unit) || centroidDistance(pair.points, reference.points) > max(unit * 0.8f, reference.stroke.tolerance * profile.boundedNoise * 2f)
        }
        val extraDot = available.any { dotLike(observed[it], unit) }
        val total = when {
            dotMismatch || extraDot -> min(geometricTotal, 0.34f)
            countMismatch -> min(geometricTotal, 0.71f)
            else -> geometricTotal
        }
        val segments = pairings.flatMap { pair ->
            val reference = if (pair.reversed) pair.reference.points.asReversed() else pair.reference.points
            val tolerance = max(0.01f, pair.reference.stroke.tolerance) * profile.boundedNoise
            pair.points.mapIndexed { i, p ->
                val target = reference[i]
                val deviation = Geometry.distance(p, target)
                SegmentFeedback(pair.observedIndex, i, p, target, deviation, when {
                    deviation <= tolerance -> DeviationLevel.OK
                    deviation <= tolerance * 2f -> DeviationLevel.WARN
                    else -> DeviationLevel.BAD
                })
            }
        }
        val tips = mutableListOf<TipKey>()
        if (observed.size < references.size) tips += TipKey.MISSING_STROKES
        if (nonemptyCount > references.size.toLong()) tips += TipKey.EXTRA_STROKES
        if (order < 0.85f && observed.size == references.size) tips += TipKey.STROKE_ORDER
        if (pairings.any { tilt(it) in 8f..45f }) tips += TipKey.TILT
        values.indices.sortedBy { values[it] }.filter { values[it] < 0.9f }.forEach { tips += metricTips[it] }
        if (dotMismatch && tips.isEmpty()) tips += TipKey.SHAPE
        return Feedback(metrics, total, stars(total), segments, tips.distinct().take(3), previousBest?.takeIf { it.isFinite() }?.let { total - it.coerceIn(0f, 1f) })
    }
    fun stars(total: Float): Int = when {
        !total.isFinite() -> 0
        total >= 0.86f -> 3
        total >= 0.72f -> 2
        total >= 0.55f -> 1
        else -> 0
    }
    private fun align(observed: List<List<Pt>>, reference: List<List<Pt>>): List<List<Pt>> {
        val a = Geometry.bounds(observed.flatten()) ?: return observed
        val b = Geometry.bounds(reference.flatten()) ?: return observed
        val scale = if (max(a.width, a.height) > EPS) max(b.width, b.height) / max(a.width, a.height) else 1f
        return observed.map { points -> points.map { p -> p.copy(x = (p.x - a.centerX) * scale + b.centerX, y = (p.y - a.centerY) * scale + b.centerY) } }
    }
    private fun roughDistance(a: List<Pt>, b: List<Pt>): Float {
        val samples = (0 until N step 8).toList() + (N - 1)
        val forward = samples.sumOf { Geometry.distance(a[it], b[it]).toDouble() }
        val reverse = samples.sumOf { Geometry.distance(a[it], b[N - 1 - it]).toDouble() }
        return min(forward, reverse).toFloat() / samples.size
    }
    private fun localDeviation(a: List<Pt>, b: List<Pt>, tolerance: Float): Float {
        fun nearest(p: Pt, points: List<Pt>): Float {
            var best = Float.POSITIVE_INFINITY
            for (q in points) {
                val dx = p.x - q.x
                val dy = p.y - q.y
                val squared = dx * dx + dy * dy
                if (squared < best) best = squared
            }
            return max(0f, sqrt(best) - tolerance)
        }
        val distances = a.map { nearest(it, b) } + b.map { nearest(it, a) }
        return distances.sorted()[(distances.size * 0.9f).toInt().coerceAtMost(distances.lastIndex)]
    }
    private fun endpointDirection(a: List<Pt>, b: List<Pt>): Float {
        fun similarity(a1: Pt, a2: Pt, b1: Pt, b2: Pt): Float {
            val x = Geometry.tangent(a1, a2)
            val y = Geometry.tangent(b1, b2)
            return ((x.first * y.first + x.second * y.second).coerceIn(-1f, 1f) + 1f) / 2f
        }
        return min(similarity(a[0], a[8], b[0], b[8]), similarity(a[N - 9], a.last(), b[N - 9], b.last()))
    }
    private fun dotLike(points: List<Pt>, unit: Float): Boolean {
        val bounds = Geometry.bounds(points) ?: return false
        return Geometry.length(points) <= unit * 2.5f && max(bounds.width, bounds.height) <= unit * 2f
    }
    private fun centroidDistance(a: List<Pt>, b: List<Pt>): Float = Geometry.distance(
        Pt(a.map { it.x }.average().toFloat(), a.map { it.y }.average().toFloat()),
        Pt(b.map { it.x }.average().toFloat(), b.map { it.y }.average().toFloat()),
    )
    private fun pointDistance(a: List<Pt>, b: List<Pt>, tolerance: Float): Float =
        a.indices.sumOf { max(0f, Geometry.distance(a[it], b[it]) - tolerance).toDouble() }.toFloat() / a.size
    private fun proportion(a: List<Pt>, b: List<Pt>, template: GlyphTemplate, unit: Float): Float {
        val x = Geometry.bounds(a) ?: return 0f
        val y = Geometry.bounds(b) ?: return 0f
        fun compare(actual: Float, expected: Float, tolerance: Float): Float = bounded(1f - abs(actual - expected) / max(0.01f, tolerance))
        val measurements = mutableListOf(compare(x.width, y.width, max(unit, y.width * 0.4f)), compare(x.height, y.height, max(unit, y.height * 0.4f)))
        template.ratios.take(64).forEach { ratio ->
            val measured = when (ratio.name) {
                "width/height" -> x.width / max(x.height, 0.001f)
                "width" -> x.width / unit
                "height", "alifHeight" -> x.height / unit
                else -> null
            }
            if (measured != null && ratio.target.isFinite() && ratio.tol.isFinite() && ratio.tol > 0f) measurements += compare(measured, ratio.target, ratio.tol)
        }
        return average(measurements)
    }
    private fun angleSimilarity(pair: Pairing, unit: Float): Float {
        val a = pair.points
        val b = if (pair.reversed) pair.reference.points.asReversed() else pair.reference.points
        if (Geometry.length(b) < unit * 0.1f) return 1f
        val errors = (0 until N - 1).mapNotNull { i ->
            if (Geometry.distance(a[i], a[i + 1]) < EPS || Geometry.distance(b[i], b[i + 1]) < EPS) null
            else Geometry.angularDistance(Geometry.angle(a[i], a[i + 1]), Geometry.angle(b[i], b[i + 1]))
        }
        if (errors.isEmpty()) return 0f
        val startError = Geometry.angularDistance(Geometry.angle(a[0], a[8]), Geometry.angle(b[0], b[8]))
        val endError = Geometry.angularDistance(Geometry.angle(a[N - 9], a.last()), Geometry.angle(b[N - 9], b.last()))
        return bounded(1f - (errors.average().toFloat() * 0.65f + max(startError, endError) * 0.35f) / 45f)
    }
    private fun tilt(pair: Pairing): Float {
        val a = pair.points
        val b = pair.reference.points
        if (Geometry.distance(a.first(), a.last()) < 0.1f || Geometry.distance(b.first(), b.last()) < 0.1f) return 0f
        return Geometry.angularDistance(Geometry.angle(a.first(), a.last()), Geometry.angle(b.first(), b.last()))
    }
    /** Explicit authored per-letter anchors; never assume every pen-up denotes a letter. */
    private fun wordMetrics(pairings: List<Pairing>, anchors: List<LetterAnchor>, unit: Float): Pair<Float?, Float?> {
        if (anchors.size < 2) return null to null
        fun point(points: List<Pt>, fraction: Float): Pt {
            val index = fraction.coerceIn(0f, 1f) * (points.size - 1)
            val lower = index.toInt()
            val upper = min(points.lastIndex, lower + 1)
            val f = index - lower
            return Pt(points[lower].x + f * (points[upper].x - points[lower].x), points[lower].y + f * (points[upper].y - points[lower].y))
        }
        val contacts = anchors.take(64).mapNotNull { anchor ->
            if (!anchor.fraction.isFinite()) return@mapNotNull null
            val pair = pairings.find { it.reference.stroke.id == anchor.strokeId } ?: return@mapNotNull null
            point(pair.reference.points, anchor.fraction) to point(pair.points, if (pair.reversed) 1f - anchor.fraction else anchor.fraction)
        }
        if (contacts.size < 2) return null to null
        fun slope(points: List<Pt>): Float? {
            val x = points.map { it.x }.average().toFloat()
            val y = points.map { it.y }.average().toFloat()
            val variance = points.sumOf { ((it.x - x) * (it.x - x)).toDouble() }.toFloat()
            if (variance < EPS) return null
            return points.sumOf { ((it.x - x) * (it.y - y)).toDouble() }.toFloat() / variance
        }
        val refSlope = slope(contacts.map { it.first })
        val userSlope = slope(contacts.map { it.second })
        val baseline = if (refSlope == null || userSlope == null) null else {
            val angle = abs(atan(userSlope) - atan(refSlope)) * 180f / PI.toFloat()
            val vertical = contacts.map { abs(it.second.y - it.first.y) }.average().toFloat() / unit
            bounded(1f - max(angle / 12f, vertical / 1.2f))
        }
        val spacing = average(contacts.zipWithNext().map { (a, b) ->
            val expected = b.first.x - a.first.x
            val actual = b.second.x - a.second.x
            bounded(1f - abs(actual - expected) / max(unit * 0.75f, abs(expected) * 0.35f))
        })
        return baseline to spacing
    }
    private fun emptyFeedback(tip: TipKey, previousBest: Float?): Feedback = Feedback(Metrics(0f, 0f, 0f, 0f, 0f, 0f), 0f, 0, tips = listOf(tip),
        deltaVsBest = previousBest?.takeIf { it.isFinite() }?.let { -it.coerceIn(0f, 1f) })
    private fun bounded(number: Float): Float = if (number.isFinite()) number.coerceIn(0f, 1f) else 0f
    private fun average(numbers: List<Float>): Float = if (numbers.isEmpty()) 0f else numbers.average().toFloat()
}
fun score(attempt: Attempt, template: GlyphTemplate, profile: Calibration = Calibration(), previousBest: Float? = null): Feedback =
    ScoringEngine.score(attempt, template, profile, previousBest)
