package com.example.midad.ui.practice

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import com.example.midad.R
import com.example.midad.core.Feedback
import com.example.midad.core.GlyphTemplate
import com.example.midad.core.InputTool
import com.example.midad.core.Pt
import com.example.midad.core.Stroke
import kotlin.math.*

/** Points remain document-local coordinates. RTL changes the UI, never the physical canvas. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun InkCanvas(
    strokes: List<Stroke>, onStrokeComplete: (Stroke) -> Unit,
    modifier: Modifier = Modifier,
    logicalWidth: Float = 1000f, logicalHeight: Float = 1000f,
    nibWidth: Float = 12f, nibAngle: Float = 45f,
    ink: Color = Color(0xFF253B34), paper: Color = Color(0xFFFFFCF4),
    stylusOnly: Boolean = false, enabled: Boolean = true, showGrid: Boolean = true,
    template: GlyphTemplate? = null, showGuide: Boolean = false,
    ghostProgress: Float? = null, feedback: Feedback? = null,
    symmetry: Int = 1, mirror: Boolean = false, allowPanZoom: Boolean = false,
    strokeColors: List<Color> = emptyList(), correctionProgress: Float = 0f,
    onInputToolChange: (InputTool) -> Unit = {}, guideOpacity: Float = .24f,
) {
    val width = logicalWidth.coerceAtLeast(1f); val height = logicalHeight.coerceAtLeast(1f)
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember(width, height) { mutableFloatStateOf(1f) }
    var pan by remember(width, height) { mutableStateOf(Offset.Zero) }
    val current = remember(width, height) { mutableStateListOf<Pt>() }
    val complete by rememberUpdatedState(onStrokeComplete)
    val toolChanged by rememberUpdatedState(onInputToolChange)
    val guideAlpha = if (guideOpacity.isFinite()) guideOpacity.coerceIn(.1f, .6f) else .24f
    val cachedPaths = remember(strokes, nibWidth, nibAngle) { strokes.map { nibPath(it.points, nibWidth, nibAngle) } }
    val guideSamples = remember(template) { template?.strokes?.map { s -> replaySamples(s.points.mapNotNull { if (it.size >= 2) Pt(it[0], it[1]) else null }) }.orEmpty() }
    val guidePaths = remember(template, guideSamples) { template?.let { t -> guideSamples.map { nibPath(it, t.nib.widthUnits * t.unit, t.nib.angleDeg) } }.orEmpty() }
    val description = stringResource(if (stylusOnly) R.string.practice_stylus_canvas else R.string.practice_canvas)
    val unit = template?.unit ?: width / 20f
    val padding = min(width, height) * .09f
    fun baseScale() = min(canvasSize.width / (width + 2f * padding), canvasSize.height / (height + 2f * padding)).coerceAtLeast(.0001f)
    fun toLogical(position: Offset): Pt {
        val base = baseScale()
        val origin = Offset((canvasSize.width - width * base) / 2f, (canvasSize.height - height * base) / 2f) + pan
        return Pt((position.x - origin.x) / (base * zoom), (position.y - origin.y) / (base * zoom))
    }
    Canvas(modifier.testTag("ink_canvas").semantics { contentDescription = description }.onSizeChanged { canvasSize = it }
        .pointerInput(enabled, stylusOnly, allowPanZoom, width, height) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                current.clear()
                if (stylusOnly && down.type != PointerType.Stylus && down.type != PointerType.Eraser) {
                    do { val ignored = awaitPointerEvent() } while (ignored.changes.any { it.pressed })
                    return@awaitEachGesture
                }
                val inputTool = if (down.type == PointerType.Stylus || down.type == PointerType.Eraser) InputTool.STYLUS else InputTool.FINGER
                toolChanged(inputTool)
                var navigating = false
                current.add(toLogical(down.position).copy(tMs = down.uptimeMillis, pressure = down.pressure.coerceIn(.1f, 2f)))
                down.consume()
                try {
                    do {
                        val event = awaitPointerEvent()
                        if (allowPanZoom && event.changes.count { it.pressed } >= 2) {
                            navigating = true; current.clear()
                            zoom = (zoom * event.calculateZoom()).coerceIn(.5f, 5f)
                            pan += event.calculatePan()
                            event.changes.forEach { it.consume() }
                        } else if (!navigating) {
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change != null) {
                                change.historical.forEach { h ->
                                    if (current.size < 12000) current.add(toLogical(h.position).copy(tMs = h.uptimeMillis, pressure = change.pressure.coerceIn(.1f, 2f)))
                                }
                                if (current.size < 12000) current.add(toLogical(change.position).copy(tMs = change.uptimeMillis, pressure = change.pressure.coerceIn(.1f, 2f)))
                                change.consume()
                                if (!change.pressed) break
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    if (!navigating && current.isNotEmpty()) {
                        val points = current.toList()
                        if (points.all { it.x.isFinite() && it.y.isFinite() }) complete(Stroke(points, inputTool))
                    }
                } finally { current.clear() }
            }
        }) {
        drawRect(paper)
        val base = baseScale()
        val origin = Offset((size.width - width * base) / 2f, (size.height - height * base) / 2f) + pan
        clipRect {
            withTransform({ translate(origin.x, origin.y); scale(base * zoom, base * zoom, Offset.Zero) }) {
                if (showGrid) {
                    val step = unit.coerceAtLeast(width / 100f)
                    var x = 0f; while (x <= width) { drawLine(Color(0x16205D51), Offset(x, 0f), Offset(x, height), .7f / base); x += step }
                    var y = 0f; while (y <= height) { drawLine(Color(0x16205D51), Offset(0f, y), Offset(width, y), .7f / base); y += step }
                    template?.let { drawLine(Color(0x665F7458), Offset(0f, it.baselineY), Offset(width, it.baselineY), 1.2f / base, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f / base, 4f / base))) }
                }
                if (showGuide || ghostProgress != null) template?.let { guide ->
                    val nib = guide.nib.widthUnits * guide.unit
                    guide.strokes.forEachIndexed { index, _ ->
                        val pts = guideSamples.getOrElse(index) { emptyList() }
                        if (showGuide) guidePaths.getOrNull(index)?.let { drawPath(it, Color(0xFF3D6C60).copy(alpha = guideAlpha)) }
                        if (pts.isNotEmpty()) {
                            val first = pts.first()
                            drawCircle(Color(0xFFB47830), nib * .28f, Offset(first.x, first.y))
                            drawContext.canvas.nativeCanvas.drawText((index + 1).toString(), first.x + nib * .35f, first.y - nib * .3f,
                                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color(0xFF624716).toArgb(); textSize = max(nib * .65f, 12f / base) })
                        }
                        ghostProgress?.let { progress ->
                            val local = (progress * guide.strokes.size - index).coerceIn(0f, 1f)
                            if (local > 0f && pts.isNotEmpty()) {
                                val count = max(1, (local * (pts.size - 1)).toInt() + 1).coerceAtMost(pts.size)
                                drawPath(nibPath(pts.take(count), nib, guide.nib.angleDeg), Color(0xFFB47830))
                                val pen = pts[count - 1]
                                drawCircle(Color(0xFF205D51), nib * .45f, Offset(pen.x, pen.y), style = DrawStroke(1.5f / base))
                            }
                        }
                    }
                }
                val copies = symmetry.coerceIn(1, 8)
                repeat(copies) { copy ->
                    rotate(360f * copy / copies, Offset(width / 2f, height / 2f)) {
                        fun DrawScope.drawInk() {
                            cachedPaths.forEachIndexed { index, path ->
                                val c = strokeColors.getOrNull(index) ?: ink
                                drawPath(path, c.copy(alpha = c.alpha * if (correctionProgress > 0f) .25f else 1f))
                            }
                            if (correctionProgress > 0f) feedback?.segments?.groupBy { it.strokeIndex }?.forEach { (_, segments) ->
                                val corrected = segments.sortedBy { it.pointIndex }.map { s -> s.point.copy(x = s.point.x + (s.reference.x - s.point.x) * correctionProgress, y = s.point.y + (s.reference.y - s.point.y) * correctionProgress) }
                                drawPath(nibPath(corrected, nibWidth, nibAngle), ink)
                            }
                            if (current.isNotEmpty()) drawPath(nibPath(current, nibWidth, nibAngle), ink)
                        }
                        drawInk()
                        if (mirror) scale(-1f, 1f, Offset(width / 2f, height / 2f)) { drawInk() }
                    }
                }
                feedback?.segments?.forEach { s ->
                    val c = when (s.severity.name) { "OK" -> Color(0xFF267251); "WARN" -> Color(0xFFA66C1C); else -> Color(0xFFB63238) }
                    val a = Offset(s.point.x, s.point.y); val b = Offset(s.reference.x, s.reference.y)
                    if (s.severity.name != "OK") drawLine(c, a, b, 1.3f / base, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f / base, 3f / base)))
                    drawCircle(c, 2.1f / base, a)
                }
            }
        }
    }
}

/** Sweep a flat pressure-sensitive nib. The thin spine keeps nib-parallel movements visible. */
fun nibPath(points: List<Pt>, width: Float, angle: Float): Path {
    val path = Path(); if (points.isEmpty()) return path
    val rads = Math.toRadians(angle.toDouble()); val ax = cos(rads).toFloat(); val ay = sin(rads).toFloat()
    fun radius(p: Pt) = width.coerceAtLeast(.02f) * (.8f + .2f * p.pressure.coerceIn(0f, 2f)) / 2f
    points.forEach { p ->
        val r = radius(p); val thin = max(width * .1f, .01f)
        path.moveTo(p.x + ax * r - ay * thin, p.y + ay * r + ax * thin)
        path.lineTo(p.x - ax * r - ay * thin, p.y - ay * r + ax * thin)
        path.lineTo(p.x - ax * r + ay * thin, p.y - ay * r - ax * thin)
        path.lineTo(p.x + ax * r + ay * thin, p.y + ay * r - ax * thin); path.close()
    }
    for (i in 1 until points.size) {
        val a = points[i - 1]; val b = points[i]; val ar = radius(a); val br = radius(b)
        path.moveTo(a.x + ax * ar, a.y + ay * ar); path.lineTo(b.x + ax * br, b.y + ay * br)
        path.lineTo(b.x - ax * br, b.y - ay * br); path.lineTo(a.x - ax * ar, a.y - ay * ar); path.close()
    }
    return path
}

/** Uniform arc-length samples make even a two-point straight stroke replay continuously. */
private fun replaySamples(points: List<Pt>, count: Int = 80): List<Pt> {
    if (points.size < 2) return points
    val lengths = FloatArray(points.size)
    for (i in 1 until points.size) lengths[i] = lengths[i - 1] + hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
    val total = lengths.last(); if (total <= .00001f) return points.take(1)
    var segment = 1
    return List(count) { i ->
        val target = total * i / (count - 1)
        while (segment < points.lastIndex && lengths[segment] < target) segment++
        val a = points[segment - 1]; val b = points[segment]
        val f = ((target - lengths[segment - 1]) / (lengths[segment] - lengths[segment - 1]).coerceAtLeast(.00001f)).coerceIn(0f, 1f)
        Pt(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)
    }
}
