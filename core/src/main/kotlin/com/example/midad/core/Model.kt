package com.example.midad.core

import kotlinx.serialization.Serializable

@Serializable data class Pt(val x: Float, val y: Float, val tMs: Long = 0L, val pressure: Float = 1f)
@Serializable enum class InputTool { FINGER, STYLUS }
@Serializable data class Stroke(val points: List<Pt>, val tool: InputTool = InputTool.FINGER)
@Serializable enum class Mode { TRACE, RECALL, FREE }
@Serializable data class Affine(val a: Float = 1f, val b: Float = 0f, val c: Float = 0f, val d: Float = 1f, val tx: Float = 0f, val ty: Float = 0f) {
    fun map(point: Pt): Pt = point.copy(x = a * point.x + c * point.y + tx, y = b * point.x + d * point.y + ty)
}
@Serializable data class Attempt(val glyphId: String, val mode: Mode, val strokes: List<Stroke>, val canvasToTemplate: Affine = Affine())
@Serializable data class Box(val w: Float = 12f, val h: Float = 12f)
@Serializable data class TemplateStroke(
    val id: String, val order: Int, val points: List<List<Float>>, val dir: String = "rtl",
    val tolerance: Float = 0.35f, val snapAngles: List<Float> = emptyList(), val role: String = "body",
) {
    fun toStroke(): Stroke {
        val limit = minOf(points.size, 4096)
        val selected = if (points.size <= limit) points else List(limit) { index -> points[((points.lastIndex.toLong() * index) / (limit - 1)).toInt()] }
        return Stroke(selected.mapNotNull { p -> if (p.size >= 2 && p[0].isFinite() && p[1].isFinite()) Pt(p[0], p[1]) else null })
    }
}
@Serializable data class LetterAnchor(val strokeId: String, val fraction: Float = 1f)
@Serializable data class Dot(val x: Float, val y: Float, val r: Float = 0.5f)
@Serializable data class Ratio(val name: String, val target: Float, val tol: Float = 0.25f)
@Serializable data class Nib(val angleDeg: Float = 45f, val widthUnits: Float = 0.5f)
@Serializable data class LocalizedTips(val ar: List<String> = emptyList(), val en: List<String> = emptyList())
@Serializable data class Provenance(
    val author: String = "Midad original practice guides", val reviewedBy: String? = null,
    val license: String = "own", val date: String = "2026-11-16", val reviewStatus: String = "unreviewed",
)
@Serializable data class GlyphTemplate(
    val script: String, val glyphId: String, val letter: String, val strokes: List<TemplateStroke>,
    val schema: Int = 1, val form: String = "isolated", val unit: Float = 1f,
    val box: Box = Box(), val baselineY: Float = 8f,
    val dots: List<Dot> = emptyList(), val keypoints: Map<String, Float?> = emptyMap(),
    val ratios: List<Ratio> = emptyList(), val nib: Nib = Nib(),
    val tips: LocalizedTips = LocalizedTips(), val provenance: Provenance = Provenance(),
    val level: Int = 1, val family: Int = 0, val anchors: List<LetterAnchor> = emptyList(),
)
@Serializable data class Calibration(val noiseFactor: Float = 1f) {
    val boundedNoise: Float get() = if (noiseFactor.isFinite()) noiseFactor.coerceIn(0.8f, 1.4f) else 1f
}
@Serializable data class Metrics(
    val order: Float, val direction: Float, val shape: Float, val proportion: Float,
    val angle: Float, val steadiness: Float, val baseline: Float? = null, val spacing: Float? = null,
)
@Serializable enum class DeviationLevel { OK, WARN, BAD }
@Serializable data class SegmentFeedback(
    val strokeIndex: Int, val pointIndex: Int, val point: Pt, val reference: Pt,
    val deviation: Float, val severity: DeviationLevel,
)
@Serializable enum class TipKey {
    EMPTY, MISSING_STROKES, EXTRA_STROKES, STROKE_ORDER, WRONG_DIRECTION,
    SHAPE, PROPORTION, ANGLE, WOBBLE, BASELINE, SPACING, TILT,
}
@Serializable data class Feedback(
    val metrics: Metrics, val total: Float, val stars: Int,
    val segments: List<SegmentFeedback> = emptyList(), val tips: List<TipKey> = emptyList(), val deltaVsBest: Float? = null,
)
