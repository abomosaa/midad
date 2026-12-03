package com.example.midad.core

import kotlin.math.*

/** Geometric steadiness estimate, not a medical or artistic assessment. */
object CalibrationEstimator {
    fun fromSamples(line: Stroke, circle: Stroke, zigzag: Stroke): Calibration {
        val samples = listOf(line, circle, zigzag).map { Geometry.resample(it.points, 96) }
        if (samples.any { it.size < 3 || Geometry.length(it) < 0.001f }) return Calibration()
        val noise = (lineNoise(samples[0]) * 0.5f + circleNoise(samples[1]) * 0.3f +
            Geometry.roughness(Geometry.smooth(samples[2])).coerceIn(0f, 1f) * 0.2f).coerceAtLeast(0f)
        return Calibration((0.8f + noise * 5f).coerceIn(0.8f, 1.4f))
    }
    private fun lineNoise(points: List<Pt>): Float {
        val first = points.first()
        val last = points.last()
        val length = Geometry.distance(first, last)
        if (length < 0.001f) return 0.12f
        val dx = last.x - first.x
        val dy = last.y - first.y
        return sqrt(points.map { p ->
            val distance = abs(dy * p.x - dx * p.y + last.x * first.y - last.y * first.x) / length
            (distance / length).pow(2)
        }.average().toFloat()).coerceIn(0f, 1f)
    }
    private fun circleNoise(points: List<Pt>): Float {
        val center = Pt(points.map { it.x }.average().toFloat(), points.map { it.y }.average().toFloat())
        val radii = points.map { Geometry.distance(it, center) }
        val radius = radii.average().toFloat()
        if (radius < 0.001f) return 0.12f
        return sqrt(radii.map { ((it - radius) / radius).pow(2) }.average().toFloat()).coerceIn(0f, 1f)
    }
}
