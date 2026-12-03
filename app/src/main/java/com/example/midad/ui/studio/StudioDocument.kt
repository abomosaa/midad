package com.example.midad.ui.studio

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlin.math.cos
import kotlin.math.sin

@Serializable data class StudioPoint(val x: Float, val y: Float, val pressure: Float = 1f)
@Serializable data class StudioStroke(
    val points: List<StudioPoint>, val ink: Long = 0xFF173F3B, val width: Float = 14f,
    val angle: Float = 45f, val layer: Int = 0, val symmetry: Int = 1, val mirror: Boolean = false,
)
@Serializable data class StudioDocument(
    val schema: Int = 1, val width: Float = 1000f, val height: Float = 1000f,
    val paper: Long = 0xFFFAF5E8, val strokes: List<StudioStroke> = emptyList(),
    val hiddenLayers: Set<Int> = emptySet(), val guide: Int = 1,
)
internal val studioJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

fun decodeStudioDocument(json: String): StudioDocument {
    require(json.length <= 5_000_000)
    val d = studioJson.decodeFromString<StudioDocument>(json)
    require(d.schema == 1 && d.width.isFinite() && d.height.isFinite())
    require(d.width in 100f..5000f && d.height in 100f..5000f)
    require(d.paper in 0L..0xFFFFFFFF && d.guide in 0..3)
    require(d.strokes.size <= 10_000 && d.strokes.sumOf { it.points.size } <= 90_000)
    require(d.hiddenLayers.all { it in 0..2 })
    d.strokes.forEach { s ->
        require(s.width.isFinite() && s.width in 1f..100f && s.angle.isFinite() && s.angle in 0f..90f)
        require(s.ink in 0L..0xFFFFFFFF && s.layer in 0..2 && s.symmetry in setOf(1, 2, 4, 8))
        require(s.points.all { it.x.isFinite() && it.y.isFinite() && it.pressure.isFinite() && it.x in 0f..d.width && it.y in 0f..d.height && it.pressure in 0f..1f })
    }
    return d
}

internal fun strokePath(stroke: StudioStroke): Path {
    val path = Path()
    val theta = Math.toRadians(stroke.angle.toDouble())
    fun edge(p: StudioPoint): Pair<Float, Float> {
        val r = stroke.width * .5f * (1f + (p.pressure.coerceIn(0f, 1f) - .5f) * .4f)
        return Pair((cos(theta) * r).toFloat(), (sin(theta) * r).toFloat())
    }
    stroke.points.forEachIndexed { i, p ->
        val (dx, dy) = edge(p)
        if (i == 0) path.addCircle(p.x, p.y, stroke.width * .24f, Path.Direction.CW)
        else {
            val q = stroke.points[i - 1]
            val (qx, qy) = edge(q)
            path.moveTo(q.x - qx, q.y - qy); path.lineTo(q.x + qx, q.y + qy)
            path.lineTo(p.x + dx, p.y + dy); path.lineTo(p.x - dx, p.y - dy); path.close()
            path.addCircle(p.x, p.y, stroke.width * .09f, Path.Direction.CW)
        }
    }
    return path
}

internal fun drawStudioStroke(canvas: Canvas, d: StudioDocument, s: StudioStroke, path: Path = strokePath(s)) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = s.ink.toInt(); style = Paint.Style.FILL }
    repeat(s.symmetry) { i ->
        canvas.save(); canvas.rotate(i * 360f / s.symmetry, d.width / 2f, d.height / 2f)
        canvas.drawPath(path, p)
        if (s.mirror) { canvas.scale(-1f, 1f, d.width / 2f, d.height / 2f); canvas.drawPath(path, p) }
        canvas.restore()
    }
}

internal fun drawStudioGuides(canvas: Canvas, d: StudioDocument) {
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x333D655D; strokeWidth = 1f; style = Paint.Style.STROKE }
    when (d.guide) {
        1 -> {
            var x = 0f; while (x <= d.width) { canvas.drawLine(x, 0f, x, d.height, p); x += 50f }
            var y = 0f; while (y <= d.height) { canvas.drawLine(0f, y, d.width, y, p); y += 50f }
        }
        2 -> {
            val r = minOf(d.width, d.height) * .4f
            canvas.drawCircle(d.width / 2f, d.height / 2f, r, p); canvas.drawCircle(d.width / 2f, d.height / 2f, r / 2f, p)
            canvas.drawLine(d.width / 2f, 0f, d.width / 2f, d.height, p); canvas.drawLine(0f, d.height / 2f, d.width, d.height / 2f, p)
        }
        3 -> listOf(.382f, .618f).forEach {
            canvas.drawLine(d.width * it, 0f, d.width * it, d.height, p)
            canvas.drawLine(0f, d.height * it, d.width, d.height * it, p)
        }
    }
}

/** One renderer for editor, gallery, PNG and PDF. Export excludes editing guides. */
internal fun renderStudioDocument(canvas: Canvas, d: StudioDocument, width: Float, height: Float, guides: Boolean = false) {
    canvas.save(); canvas.scale(width / d.width, height / d.height)
    canvas.clipRect(0f, 0f, d.width, d.height); canvas.drawColor(d.paper.toInt())
    if (guides) drawStudioGuides(canvas, d)
    for (layer in 0..2) if (layer !in d.hiddenLayers) d.strokes.filter { it.layer == layer }.forEach { drawStudioStroke(canvas, d, it) }
    canvas.restore()
}
