package com.example.midad.ui.studio

import android.graphics.Path
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.midad.R
import com.example.midad.data.LawhaEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.util.IdentityHashMap

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(initial: LawhaEntity?, onBack: () -> Unit, onSave: (title: String, canvasJson: String) -> Unit) {
    val defaultTitle = stringResource(R.string.studio_untitled)
    val parsed = remember(initial?.id) { initial?.let { runCatching { decodeStudioDocument(it.canvasJson) } } }
    var invalid by remember(initial?.id) { mutableStateOf(parsed?.isFailure == true) }
    var document by remember(initial?.id) { mutableStateOf(parsed?.getOrNull() ?: StudioDocument()) }
    var title by rememberSaveable(initial?.id) { mutableStateOf(initial?.title ?: defaultTitle) }
    var ink by rememberSaveable { mutableLongStateOf(0xFF173F3B) }
    var nib by rememberSaveable { mutableFloatStateOf(14f) }
    var angle by rememberSaveable { mutableFloatStateOf(45f) }
    var layer by rememberSaveable { mutableIntStateOf(0) }
    var symmetry by rememberSaveable { mutableIntStateOf(1) }
    var mirror by rememberSaveable { mutableStateOf(false) }
    var snap by rememberSaveable { mutableStateOf(false) }
    var stylusOnly by rememberSaveable { mutableStateOf(false) }
    var resetView by remember { mutableIntStateOf(0) }
    var undo by remember { mutableStateOf<List<StudioDocument>>(emptyList()) }
    var redo by remember { mutableStateOf<List<StudioDocument>>(emptyList()) }
    var exportMenu by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var status by remember { mutableIntStateOf(0) }
    var exporting by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<StudioDocument?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentSave by rememberUpdatedState(onSave)
    val latestDocument by rememberUpdatedState(document)
    val latestTitle by rememberUpdatedState(title)
    val latestInvalid by rememberUpdatedState(invalid)
    val serialized = remember(document) { studioJson.encodeToString(document) }
    fun update(next: StudioDocument) { undo = (undo + document).takeLast(35); redo = emptyList(); document = next; status = 0 }
    fun save() { if (!invalid) currentSave(title.trim().ifBlank { defaultTitle }, serialized) }
    fun leave() { save(); onBack() }
    BackHandler { leave() }
    LaunchedEffect(serialized, title, invalid) {
        if (!invalid) { delay(450); currentSave(title.trim().ifBlank { defaultTitle }, serialized) }
    }
    DisposableEffect(Unit) { onDispose {
        if (!latestInvalid) currentSave(latestTitle.trim().ifBlank { defaultTitle }, studioJson.encodeToString(latestDocument))
    } }
    val savePng = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val snapshot = pendingExport
        if (uri == null) pendingExport = null
        if (uri != null && snapshot != null) scope.launch {
            exporting = true
            status = try {
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use { exportStudio(snapshot, it, false) } ?: error("No stream") }
                R.string.studio_export_success
            } catch (_: Exception) { R.string.studio_export_error }
            exporting = false; pendingExport = null
        }
    }
    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val snapshot = pendingExport
        if (uri == null) pendingExport = null
        if (uri != null && snapshot != null) scope.launch {
            exporting = true
            status = try {
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use { exportStudio(snapshot, it, true) } ?: error("No stream") }
                R.string.studio_export_success
            } catch (_: Exception) { R.string.studio_export_error }
            exporting = false; pendingExport = null
        }
    }
    val shareTitle = stringResource(R.string.studio_share)
    Scaffold(topBar = {
        TopAppBar(title = { Text(stringResource(R.string.studio_title)) }, navigationIcon = {
            TextButton(onClick = { leave() }) { Text(stringResource(R.string.studio_back)) }
        }, actions = {
            Box {
                TextButton(onClick = { exportMenu = true }, enabled = !invalid && !exporting) { Text(stringResource(R.string.studio_export)) }
                DropdownMenu(exportMenu, { exportMenu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.studio_png)) }, onClick = {
                        exportMenu = false; pendingExport = document; savePng.launch("midad.png")
                    })
                    DropdownMenuItem(text = { Text(stringResource(R.string.studio_pdf)) }, onClick = {
                        exportMenu = false; pendingExport = document; savePdf.launch("midad.pdf")
                    })
                    DropdownMenuItem(text = { Text(shareTitle) }, onClick = {
                        exportMenu = false
                        val snapshot = document
                        scope.launch {
                            exporting = true
                            status = try { withContext(Dispatchers.IO) { shareStudio(context, snapshot, shareTitle) }; 0 }
                            catch (_: Exception) { R.string.studio_export_error }
                            exporting = false
                        }
                    })
                }
            }
        })
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(title, { title = it.take(80) }, label = { Text(stringResource(R.string.studio_name)) }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("studio_title"))
            if (invalid) {
                Text(stringResource(R.string.studio_corrupt), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                Button(onClick = { invalid = false; document = StudioDocument() }, modifier = Modifier.padding(horizontal = 16.dp)) { Text(stringResource(R.string.studio_start_blank)) }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { if (undo.isNotEmpty()) { redo = redo + document; document = undo.last(); undo = undo.dropLast(1) } }, enabled = undo.isNotEmpty()) { Text(stringResource(R.string.studio_undo)) }
                TextButton(onClick = { if (redo.isNotEmpty()) { undo = undo + document; document = redo.last(); redo = redo.dropLast(1) } }, enabled = redo.isNotEmpty()) { Text(stringResource(R.string.studio_redo)) }
                TextButton(onClick = { resetView++ }) { Text(stringResource(R.string.studio_reset_view)) }
                TextButton(onClick = { confirmClear = true }, enabled = document.strokes.isNotEmpty()) { Text(stringResource(R.string.studio_clear)) }
                TextButton(onClick = { save(); status = R.string.studio_saved }) { Text(stringResource(R.string.studio_save)) }
            }
            if (exporting) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (status != 0) Text(stringResource(status), modifier = Modifier.padding(horizontal = 16.dp), color = if (status == R.string.studio_export_error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            val canvasDescription = stringResource(R.string.studio_canvas_description)
            StudioCanvas(document, ink, nib, angle, layer, symmetry, mirror, snap, stylusOnly, resetView, !invalid,
                onStroke = {
                    if (document.strokes.size < 10_000 && document.strokes.sumOf { s -> s.points.size } + it.points.size <= 90_000) {
                        val next = document.copy(strokes = document.strokes + it)
                        if (studioJson.encodeToString(next).length <= 5_000_000) update(next) else status = R.string.studio_full
                    } else status = R.string.studio_full
                }, modifier = Modifier.weight(1f).fillMaxWidth().padding(10.dp).testTag("studio_canvas").semantics { contentDescription = canvasDescription })
            Surface(tonalElevation = 2.dp) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val inks = listOf(0xFF173F3B, 0xFF242421, 0xFF254F80, 0xFF93631B)
                        StudioChoice(stringResource(R.string.studio_ink), listOf(stringResource(R.string.studio_ink_green), stringResource(R.string.studio_ink_black), stringResource(R.string.studio_ink_blue), stringResource(R.string.studio_ink_gold)), inks.indexOf(ink).coerceAtLeast(0)) { ink = inks[it] }
                        val papers = listOf(0xFFFAF5E8, 0xFFFFFFFF, 0xFFE9D8BA)
                        StudioChoice(stringResource(R.string.studio_paper), listOf(stringResource(R.string.studio_paper_ivory), stringResource(R.string.studio_paper_white), stringResource(R.string.studio_paper_tan)), papers.indexOf(document.paper).coerceAtLeast(0)) { update(document.copy(paper = papers[it])) }
                        StudioChoice(stringResource(R.string.studio_guides), listOf(stringResource(R.string.studio_none), stringResource(R.string.studio_grid), stringResource(R.string.studio_circle), stringResource(R.string.studio_golden)), document.guide) { update(document.copy(guide = it)) }
                        StudioChoice(stringResource(R.string.studio_format), listOf(stringResource(R.string.studio_square), stringResource(R.string.studio_wallpaper)), if (document.height > document.width) 1 else 0) {
                            val nextHeight = if (it == 0) 1000f else 1778f
                            // Keep document coordinates valid when changing from portrait to square.
                            val ratio = nextHeight / document.height
                            val strokes = document.strokes.map { s -> s.copy(points = s.points.map { p -> p.copy(y = p.y * ratio) }) }
                            update(document.copy(height = nextHeight, strokes = strokes)); resetView++
                        }
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudioChoice(stringResource(R.string.studio_symmetry), listOf(stringResource(R.string.studio_none), stringResource(R.string.studio_symmetry_two), stringResource(R.string.studio_symmetry_four), stringResource(R.string.studio_symmetry_eight)), listOf(1, 2, 4, 8).indexOf(symmetry)) { symmetry = listOf(1, 2, 4, 8)[it] }
                        FilterChip(mirror, { mirror = !mirror }, label = { Text(stringResource(R.string.studio_mirror)) })
                        FilterChip(snap, { snap = !snap }, label = { Text(stringResource(R.string.studio_snap)) })
                        FilterChip(stylusOnly, { stylusOnly = !stylusOnly }, label = { Text(stringResource(R.string.studio_stylus)) })
                        StudioChoice(stringResource(R.string.studio_layer), (1..3).map { stringResource(R.string.studio_layer_number, it) }, layer) { layer = it }
                        FilterChip(layer !in document.hiddenLayers, { update(document.copy(hiddenLayers = if (layer in document.hiddenLayers) document.hiddenLayers - layer else document.hiddenLayers + layer)) }, label = { Text(stringResource(R.string.studio_layer_visible)) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.studio_width, nib.toInt()), style = MaterialTheme.typography.labelMedium)
                            Slider(nib, { nib = it }, valueRange = 3f..50f, modifier = Modifier.heightIn(min = 48.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.studio_angle, angle.toInt()), style = MaterialTheme.typography.labelMedium)
                            Slider(angle, { angle = it }, valueRange = 0f..90f, modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                }
            }
        }
    }
    if (confirmClear) AlertDialog(onDismissRequest = { confirmClear = false }, title = { Text(stringResource(R.string.studio_clear)) },
        text = { Text(stringResource(R.string.studio_clear_confirm)) }, confirmButton = {
            TextButton(onClick = { update(document.copy(strokes = emptyList())); confirmClear = false }) { Text(stringResource(R.string.studio_clear)) }
        }, dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.studio_cancel)) } })
}

@Composable
private fun StudioChoice(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.studio_choice_format, label, options[selected.coerceIn(options.indices)])) }
        DropdownMenu(expanded, { expanded = false }) { options.forEachIndexed { index, option -> DropdownMenuItem(text = { Text(option) }, onClick = { expanded = false; onSelect(index) }) } }
    }
}

@Composable
private fun StudioCanvas(d: StudioDocument, ink: Long, width: Float, angle: Float, layer: Int, symmetry: Int,
    mirror: Boolean, snap: Boolean, stylusOnly: Boolean, resetView: Int, enabled: Boolean, onStroke: (StudioStroke) -> Unit, modifier: Modifier = Modifier) {
    var zoom by remember(resetView) { mutableFloatStateOf(1f) }
    var pan by remember(resetView) { mutableStateOf(Offset.Zero) }
    val current = remember { mutableStateListOf<StudioPoint>() }
    val callback by rememberUpdatedState(onStroke)
    val cache = remember { IdentityHashMap<StudioStroke, Path>() }
    remember(d.strokes) {
        val retained = java.util.Collections.newSetFromMap(IdentityHashMap<StudioStroke, Boolean>())
        retained.addAll(d.strokes); cache.keys.retainAll(retained)
        d.strokes.forEach { if (!cache.containsKey(it)) cache[it] = strokePath(it) }; true
    }
    val layers = remember(d.strokes) { d.strokes.groupBy { it.layer } }
    DisposableEffect(ink, width, angle, layer, symmetry, mirror, snap, stylusOnly, enabled, d.width, d.height, d.hiddenLayers) { onDispose { current.clear() } }
    Canvas(modifier.background(Color(0xFFE4E8E2)).pointerInput(ink, width, angle, layer, symmetry, mirror, snap, stylusOnly, enabled, d.width, d.height, d.hiddenLayers) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var transformed = false
            fun point(position: Offset, pressure: Float): StudioPoint {
                val scale = minOf(size.width / d.width, size.height / d.height)
                val origin = Offset((size.width - d.width * scale) / 2f, (size.height - d.height * scale) / 2f) + pan
                var x = (position.x - origin.x) / (scale * zoom); var y = (position.y - origin.y) / (scale * zoom)
                if (snap) { x = kotlin.math.round(x / 25f) * 25f; y = kotlin.math.round(y / 25f) * 25f }
                return StudioPoint(x.coerceIn(0f, d.width), y.coerceIn(0f, d.height), pressure.coerceIn(0f, 1f))
            }
            val accepted = !stylusOnly || down.type == PointerType.Stylus || down.type == PointerType.Eraser
            current.clear(); if (accepted && layer !in d.hiddenLayers) current.add(point(down.position, down.pressure))
            do {
                val event = awaitPointerEvent()
                val pressed = event.changes.count { it.pressed }
                val hasStylus = event.changes.any { it.pressed && (it.type == PointerType.Stylus || it.type == PointerType.Eraser) }
                if (pressed >= 2 && !hasStylus) {
                    transformed = true; current.clear()
                    val old = zoom; val next = (zoom * event.calculateZoom()).coerceIn(.5f, 5f)
                    val centroid = event.calculateCentroid(useCurrent = true)
                    val scale = minOf(size.width / d.width, size.height / d.height)
                    val base = Offset((size.width - d.width * scale) / 2f, (size.height - d.height * scale) / 2f)
                    if (centroid != Offset.Unspecified) pan = (centroid - base) - (centroid - base - pan) * (next / old) + event.calculatePan()
                    zoom = next; event.changes.forEach { it.consume() }
                } else if (!transformed && accepted && current.isNotEmpty()) {
                    event.changes.firstOrNull { it.id == down.id }?.let { change ->
                        val additions = change.historical.map { point(it.position, change.pressure) } + point(change.position, change.pressure)
                        current.addAll(additions.take((30_000 - current.size).coerceAtLeast(0))); change.consume()
                    }
                }
            } while (event.changes.any { it.pressed })
            if (!transformed && current.isNotEmpty()) callback(StudioStroke(current.toList(), ink, width, angle, layer, symmetry, mirror))
            current.clear()
        }
    }) {
        val scale = minOf(size.width / d.width, size.height / d.height)
        val native = drawContext.canvas.nativeCanvas
        native.save(); native.translate((size.width - d.width * scale) / 2f + pan.x, (size.height - d.height * scale) / 2f + pan.y)
        native.scale(scale * zoom, scale * zoom); native.clipRect(0f, 0f, d.width, d.height); native.drawColor(d.paper.toInt())
        drawStudioGuides(native, d)
        for (l in 0..2) if (l !in d.hiddenLayers) {
            layers[l].orEmpty().forEach { drawStudioStroke(native, d, it, cache[it] ?: Path()) }
            if (layer == l && current.isNotEmpty()) drawStudioStroke(native, d, StudioStroke(current, ink, width, angle, layer, symmetry, mirror))
        }
        native.restore()
    }
}
