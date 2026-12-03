package com.example.midad.ui.practice

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.midad.R
import com.example.midad.core.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun LessonScreen(
    template: GlyphTemplate, calibration: Calibration, stylusOnly: Boolean,
    motionEnabled: Boolean, previousBest: Float?, onBack: () -> Unit,
    onComplete: (Attempt, Feedback) -> Unit, onNext: () -> Unit,
    hapticsEnabled: Boolean = true,
    guideOpacity: Float = .24f, onGuideOpacityChange: (Float) -> Unit = {},
    showGrid: Boolean = true, onGridChange: (Boolean) -> Unit = {},
    fingerCalibration: Calibration? = null, stylusCalibration: Calibration? = null,
    onHistory: (() -> Unit)? = null,
) {
    var strokes by remember(template.glyphId) { mutableStateOf<List<Stroke>>(emptyList()) }
    var redo by remember(template.glyphId) { mutableStateOf<List<Stroke>>(emptyList()) }
    var mode by remember(template.glyphId) { mutableStateOf(Mode.TRACE) }
    var feedback by remember(template.glyphId) { mutableStateOf<Feedback?>(null) }
    var working by remember(template.glyphId) { mutableStateOf(false) }
    var error by remember(template.glyphId) { mutableStateOf(false) }
    var peek by remember(template.glyphId) { mutableStateOf(false) }
    var replay by remember(template.glyphId) { mutableIntStateOf(0) }
    var ghostActive by remember(template.glyphId) { mutableStateOf(false) }
    val ghost = remember(template.glyphId) { Animatable(0f) }
    val correction = remember(template.glyphId) { Animatable(0f) }
    var opacity by remember(template.glyphId) { mutableFloatStateOf(if (guideOpacity.isFinite()) guideOpacity.coerceIn(.1f, .6f) else .24f) }
    var gridEnabled by remember(template.glyphId) { mutableStateOf(showGrid) }
    LaunchedEffect(guideOpacity) { opacity = if (guideOpacity.isFinite()) guideOpacity.coerceIn(.1f, .6f) else .24f }
    LaunchedEffect(showGrid) { gridEnabled = showGrid }
    val scope = rememberCoroutineScope(); val haptics = LocalHapticFeedback.current
    val language = LocalConfiguration.current.locales[0].language
    val font = remember(template.script) { FontFamily(Font(if (template.script == "ruqah" || template.script == "ruqaa") R.font.aref_ruqaa else R.font.reem_kufi)) }
    LaunchedEffect(feedback, motionEnabled) {
        correction.snapTo(0f)
        if (feedback != null) {
            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            if (motionEnabled) { correction.animateTo(1f, tween(350)); delay(300); correction.animateTo(0f, tween(350)) }
        }
    }
    LaunchedEffect(replay, template.glyphId, motionEnabled) {
        if (replay > 0) {
            ghostActive = true; ghost.snapTo(0f)
            if (motionEnabled) ghost.animateTo(1f, tween((template.strokes.size * 1100).coerceIn(1400, 11000), easing = LinearEasing)) else ghost.snapTo(1f)
            ghostActive = false
        } else ghostActive = false
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.practice_back)) }
            Text(stringResource(R.string.practice_lesson), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.practice_step, template.level), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(template.letter, fontFamily = font, fontSize = 52.sp)
                Text(stringResource(R.string.practice_form, localizedForm(template.form)), style = MaterialTheme.typography.bodySmall)
            }
            Column(Modifier.weight(1f).padding(top = 12.dp)) {
                Text(stringResource(R.string.practice_guide_match_only), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.practice_reference_notice), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Mode.entries.forEach { candidate ->
                FilterChip(selected = mode == candidate, onClick = {
                    if (!working) { mode = candidate; feedback = null; strokes = emptyList(); redo = emptyList(); peek = false; error = false; replay = 0 }
                }, label = { Text(stringResource(when (candidate) { Mode.TRACE -> R.string.practice_trace; Mode.RECALL -> R.string.practice_recall; Mode.FREE -> R.string.practice_free })) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("mode_${candidate.name}"))
            }
        }
        Text(stringResource(when (mode) { Mode.TRACE -> R.string.practice_trace_help; Mode.RECALL -> R.string.practice_recall_help; Mode.FREE -> R.string.practice_free_help }), style = MaterialTheme.typography.bodySmall)
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.practice_guide_opacity), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.practice_percentage, (opacity * 100).roundToInt()), style = MaterialTheme.typography.labelLarge)
                }
                val opacityDescription = stringResource(R.string.practice_guide_opacity)
                Slider(value = opacity, onValueChange = { value -> opacity = value.coerceIn(.1f, .6f) }, onValueChangeFinished = { onGuideOpacityChange(opacity) }, valueRange = .1f.. .6f,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("guide_opacity").semantics { contentDescription = opacityDescription })
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(stringResource(R.string.practice_grid), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    val gridDescription = stringResource(R.string.practice_grid)
                    Switch(checked = gridEnabled, onCheckedChange = { value -> gridEnabled = value; onGridChange(value) },
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("lesson_grid_toggle").semantics { contentDescription = gridDescription })
                }
                if (onHistory != null) TextButton(onClick = onHistory, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("lesson_history")) {
                    Text(stringResource(R.string.practice_history))
                }
            }
        }
        InkCanvas(strokes = strokes, onStrokeComplete = { if (!working && feedback == null) { strokes = strokes + it; redo = emptyList(); error = false; if (!motionEnabled) replay = 0 } },
            modifier = Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(22.dp)),
            logicalWidth = template.box.w, logicalHeight = template.box.h, nibWidth = template.nib.widthUnits * template.unit, nibAngle = template.nib.angleDeg,
            stylusOnly = stylusOnly, enabled = !working && feedback == null && !ghostActive, template = template,
            showGuide = mode == Mode.TRACE || peek || feedback != null,
            ghostProgress = if (ghostActive || (!motionEnabled && replay > 0 && feedback == null)) ghost.value else null,
            feedback = feedback, correctionProgress = correction.value, guideOpacity = opacity, showGrid = gridEnabled)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { replay++ }, enabled = !working, modifier = Modifier.heightIn(min = 48.dp).testTag("ghost_replay")) { Text(stringResource(R.string.practice_replay)) }
            if (mode == Mode.RECALL && feedback == null) TextButton(onClick = { peek = !peek }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(if (peek) R.string.practice_hide else R.string.practice_peek)) }
        }
        if (strokes.map { it.tool }.distinct().size > 1) Text(stringResource(R.string.practice_mixed_tools), style = MaterialTheme.typography.bodySmall)
        if (feedback == null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { redo = redo + strokes.last(); strokes = strokes.dropLast(1) }, enabled = strokes.isNotEmpty() && !working, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("lesson_undo")) { Text(stringResource(R.string.practice_undo)) }
                TextButton(onClick = { strokes = strokes + redo.last(); redo = redo.dropLast(1) }, enabled = redo.isNotEmpty() && !working, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(stringResource(R.string.practice_redo)) }
                TextButton(onClick = { strokes = emptyList(); redo = emptyList() }, enabled = strokes.isNotEmpty() && !working, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(stringResource(R.string.practice_clear)) }
            }
            if (error) Text(stringResource(R.string.practice_score_error), color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Button(enabled = strokes.isNotEmpty() && !working && !ghostActive, onClick = {
                working = true; error = false
                val attempt = Attempt(template.glyphId, mode, strokes)
                // A mixed-tool attempt uses the larger bounded tolerance, avoiding a stricter profile halfway through a drawing.
                val profile = Calibration(attempt.strokes.maxOfOrNull { stroke ->
                    (when (stroke.tool) { InputTool.STYLUS -> stylusCalibration; InputTool.FINGER -> fingerCalibration } ?: calibration).boundedNoise
                } ?: calibration.boundedNoise)
                scope.launch {
                    try {
                        val result = withContext(Dispatchers.Default) { ScoringEngine.score(attempt, template, profile, previousBest) }
                        feedback = result; onComplete(attempt, result)
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { error = true }
                    finally { working = false }
                }
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("lesson_submit")) {
                if (working) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary) else Text(stringResource(R.string.practice_submit))
            }
            if (strokes.isEmpty()) Text(stringResource(R.string.practice_empty_hint), style = MaterialTheme.typography.bodySmall)
        } else feedback?.let { result ->
            FeedbackCard(result)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { strokes = emptyList(); redo = emptyList(); feedback = null; peek = false; replay = 0 }, modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("lesson_retry")) { Text(stringResource(R.string.practice_retry)) }
                Button(onClick = onNext, modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("lesson_next")) { Text(stringResource(R.string.practice_next)) }
            }
        }
        val contentTips = if (language == "ar") template.tips.ar else template.tips.en
        if (contentTips.isNotEmpty()) { HorizontalDivider(); Text(stringResource(R.string.practice_observe), style = MaterialTheme.typography.titleSmall); contentTips.take(3).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) } }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable private fun localizedForm(form: String): String = stringResource(when (form) {
    "initial" -> R.string.practice_initial; "medial" -> R.string.practice_medial; "final" -> R.string.practice_final
    "word" -> R.string.practice_word; "drill" -> R.string.practice_drill; "ligature" -> R.string.practice_ligature; else -> R.string.practice_isolated
})

@Composable fun FeedbackCard(result: Feedback) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("lesson_feedback")) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.practice_result, (result.total * 100).roundToInt()), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.practice_stars, result.stars), style = MaterialTheme.typography.titleMedium)
            result.deltaVsBest?.let { Text(stringResource(R.string.practice_delta, (it * 100).roundToInt()), style = MaterialTheme.typography.bodySmall) }
            val m = result.metrics
            MetricRow(R.string.practice_shape, m.shape); MetricRow(R.string.practice_direction, m.direction); MetricRow(R.string.practice_order, m.order)
            MetricRow(R.string.practice_proportion, m.proportion); MetricRow(R.string.practice_angle, m.angle); MetricRow(R.string.practice_steadiness, m.steadiness)
            m.baseline?.let { MetricRow(R.string.practice_baseline, it) }; m.spacing?.let { MetricRow(R.string.practice_spacing, it) }
            result.tips.take(3).forEach { tip -> Text(stringResource(when (tip) {
                TipKey.EMPTY -> R.string.practice_tip_empty; TipKey.MISSING_STROKES -> R.string.practice_tip_missing; TipKey.EXTRA_STROKES -> R.string.practice_tip_extra
                TipKey.STROKE_ORDER -> R.string.practice_tip_order; TipKey.WRONG_DIRECTION -> R.string.practice_tip_direction; TipKey.SHAPE -> R.string.practice_tip_shape
                TipKey.PROPORTION -> R.string.practice_tip_proportion; TipKey.ANGLE -> R.string.practice_tip_angle; TipKey.WOBBLE -> R.string.practice_tip_wobble
                TipKey.BASELINE -> R.string.practice_tip_baseline; TipKey.SPACING -> R.string.practice_tip_spacing; TipKey.TILT -> R.string.practice_tip_tilt
            }), style = MaterialTheme.typography.bodyMedium) }
            Text(stringResource(R.string.practice_overlay_key), style = MaterialTheme.typography.bodySmall)
        }
    }
}
@Composable private fun MetricRow(label: Int, value: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(stringResource(label), style = MaterialTheme.typography.labelLarge); Text(stringResource(R.string.practice_percentage, (value * 100).roundToInt()), style = MaterialTheme.typography.labelLarge) }
        LinearProgressIndicator(progress = { value.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surface.copy(alpha = .7f))
    }
}
