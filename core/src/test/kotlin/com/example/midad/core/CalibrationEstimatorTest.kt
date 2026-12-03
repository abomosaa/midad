package com.example.midad.core

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*
import kotlin.random.Random

class CalibrationEstimatorTest {
    private val line = Stroke((0..96).map { Pt(it.toFloat(), 0f) })
    private val circle = Stroke((0..96).map { val a = it * 2 * PI / 96; Pt((40 * cos(a)).toFloat(), (40 * sin(a)).toFloat()) })
    private val zigzag = Stroke(listOf(Pt(0f, 0f), Pt(20f, 20f), Pt(40f, 0f), Pt(60f, 20f), Pt(80f, 0f)))
    @Test fun completeCalibrationIsBoundedDeterministicAndScaleIndependent() {
        val result = CalibrationEstimator.fromSamples(line, circle, zigzag)
        assertTrue(result.noiseFactor in 0.8f..1.4f); assertEquals(result, CalibrationEstimator.fromSamples(line, circle, zigzag))
        fun scale(s: Stroke) = Stroke(s.points.map { it.copy(x = it.x * 4 + 200, y = it.y * 4 + 200) })
        assertEquals(result.noiseFactor, CalibrationEstimator.fromSamples(scale(line), scale(circle), scale(zigzag)).noiseFactor, 0.0001f)
    }
    @Test fun noisyCalibrationWidensTolerance() {
        val rng = Random(2)
        fun noisy(s: Stroke) = Stroke(Geometry.resample(s.points, 120).map { it.copy(x = it.x + rng.nextFloat() * 10 - 5, y = it.y + rng.nextFloat() * 10 - 5) })
        val steady = CalibrationEstimator.fromSamples(line, circle, zigzag)
        val unsteady = CalibrationEstimator.fromSamples(noisy(line), noisy(circle), noisy(zigzag))
        assertTrue("steady=$steady unsteady=$unsteady", unsteady.noiseFactor > steady.noiseFactor)
    }
    @Test fun incompleteSamplesUseNeutralCalibration() {
        assertEquals(Calibration(), CalibrationEstimator.fromSamples(Stroke(emptyList()), circle, zigzag))
    }
}
