package com.example.midad.core

import kotlin.math.*

object Geometry {
    private const val EPS = 0.00001f
    fun distance(a: Pt, b: Pt): Float = hypot(a.x - b.x, a.y - b.y)
    fun length(points: List<Pt>): Float = points.zipWithNext().sumOf { (a, b) -> distance(a, b).toDouble() }.toFloat()
    /** Bound work before filtering; preserve endpoints while downsampling very dense input. */
    fun clean(points: List<Pt>, maximum: Int = 4096): List<Pt> {
        val result = ArrayList<Pt>()
        val limit = min(points.size, maximum.coerceIn(2, 4096))
        for (sample in 0 until limit) {
            val index = if (points.size <= limit) sample else ((points.lastIndex.toLong() * sample) / (limit - 1)).toInt()
            val raw = points[index]
            if (!raw.x.isFinite() || !raw.y.isFinite() || abs(raw.x) > 1e6f || abs(raw.y) > 1e6f) continue
            val p = raw.copy(pressure = if (raw.pressure.isFinite()) raw.pressure.coerceIn(0f, 2f) else 1f)
            if (result.isEmpty() || distance(result.last(), p) > EPS) result += p
        }
        return result
    }
    fun resample(points: List<Pt>, count: Int = 64): List<Pt> {
        require(count in 2..4096)
        val input = clean(points)
        if (input.isEmpty()) return emptyList()
        if (input.size == 1) return List(count) { input[0] }
        val cumulative = FloatArray(input.size)
        for (i in 1 until input.size) cumulative[i] = cumulative[i - 1] + distance(input[i - 1], input[i])
        val length = cumulative.last()
        if (length < EPS) return List(count) { input.first() }
        var segment = 1
        return List(count) { i ->
            val target = length * i / (count - 1)
            while (segment < input.lastIndex && cumulative[segment] < target) segment++
            val start = input[segment - 1]
            val end = input[segment]
            val f = ((target - cumulative[segment - 1]) / (cumulative[segment] - cumulative[segment - 1]).coerceAtLeast(EPS)).coerceIn(0f, 1f)
            Pt(start.x + f * (end.x - start.x), start.y + f * (end.y - start.y),
                start.tMs + ((end.tMs - start.tMs) * f).toLong(), start.pressure + f * (end.pressure - start.pressure))
        }
    }
    /** Three-point triangular filter applied identically to reference and attempt. */
    fun smooth(points: List<Pt>): List<Pt> {
        if (points.size < 3) return points
        return points.mapIndexed { index, p ->
            if (index == 0 || index == points.lastIndex) p else p.copy(
                x = (points[index - 1].x + 2f * p.x + points[index + 1].x) / 4f,
                y = (points[index - 1].y + 2f * p.y + points[index + 1].y) / 4f,
            )
        }
    }
    fun prepare(points: List<Pt>, count: Int = 64): List<Pt> = smooth(resample(points, count))
    data class Bounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width: Float get() = right - left
        val height: Float get() = bottom - top
        val centerX: Float get() = (left + right) / 2f
        val centerY: Float get() = (top + bottom) / 2f
    }
    fun bounds(points: List<Pt>): Bounds? {
        val clean = clean(points)
        if (clean.isEmpty()) return null
        return Bounds(clean.minOf { it.x }, clean.minOf { it.y }, clean.maxOf { it.x }, clean.maxOf { it.y })
    }
    fun tangent(a: Pt, b: Pt): Pair<Float, Float> {
        val length = distance(a, b)
        return if (length < EPS) 0f to 0f else (b.x - a.x) / length to (b.y - a.y) / length
    }
    fun angle(a: Pt, b: Pt): Float = Math.toDegrees(atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble())).toFloat()
    fun angularDistance(a: Float, b: Float, directed: Boolean = false): Float {
        val period = if (directed) 360f else 180f
        val difference = ((a - b) % period + period) % period
        return min(difference, period - difference)
    }
    fun directionSimilarity(a: List<Pt>, b: List<Pt>): Float {
        if (a.isEmpty() || b.isEmpty()) return 0f
        if (length(a) < EPS || length(b) < EPS) return if (length(a) < EPS && length(b) < EPS) 1f else 0f
        val scores = (0 until min(a.size, b.size) - 1).mapNotNull { i ->
            val (ax, ay) = tangent(a[i], a[i + 1])
            val (bx, by) = tangent(b[i], b[i + 1])
            if (ax == 0f && ay == 0f || bx == 0f && by == 0f) null else ((ax * bx + ay * by).coerceIn(-1f, 1f) + 1f) / 2f
        }
        return if (scores.isEmpty()) 1f else scores.average().toFloat()
    }
    fun roughness(points: List<Pt>): Float {
        if (points.size < 3) return 0f
        val curvatures = (1 until points.lastIndex).map { i ->
            val incoming = tangent(points[i - 1], points[i])
            val outgoing = tangent(points[i], points[i + 1])
            abs(incoming.first * outgoing.second - incoming.second * outgoing.first)
        }
        return curvatures.zipWithNext().map { (a, b) -> abs(a - b) }.average().takeIf { it.isFinite() }?.toFloat() ?: 0f
    }
    /** A bounded Sakoe-Chiba band prevents pathological DTW shortcuts. */
    fun dtwDistance(a: List<Pt>, b: List<Pt>, tolerance: Float): Float {
        if (a.isEmpty() || b.isEmpty()) return Float.POSITIVE_INFINITY
        var previous = FloatArray(b.size + 1) { Float.POSITIVE_INFINITY }
        previous[0] = 0f
        val band = max(8, abs(a.size - b.size))
        for (i in 1..a.size) {
            val current = FloatArray(b.size + 1) { Float.POSITIVE_INFINITY }
            for (j in max(1, i - band)..min(b.size, i + band)) {
                val cost = max(0f, distance(a[i - 1], b[j - 1]) - tolerance)
                current[j] = cost + min(previous[j], min(current[j - 1], previous[j - 1]))
            }
            previous = current
        }
        return previous[b.size] / max(a.size, b.size)
    }
}
