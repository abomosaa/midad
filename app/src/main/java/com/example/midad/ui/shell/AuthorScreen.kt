package com.example.midad.ui.shell

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.midad.BuildConfig
import com.example.midad.R
import com.example.midad.core.*
import com.example.midad.ui.practice.InkCanvas
import kotlin.math.round
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val authorJson = Json {
    prettyPrint = true
    encodeDefaults = true
}

@Composable
fun AuthorScreen(onBack: () -> Unit) {
    if (!BuildConfig.DEBUG) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var letter by remember { mutableStateOf("") }
    var script by remember { mutableStateOf("kufic") }
    var strokes by remember { mutableStateOf(emptyList<Stroke>()) }
    var tolerance by remember { mutableFloatStateOf(.35f) }
    var width by remember { mutableFloatStateOf(.5f) }
    var angle by remember { mutableFloatStateOf(45f) }
    var snap by remember { mutableStateOf(true) }
    var result by remember { mutableStateOf<Int?>(null) }
    val template =
        GlyphTemplate(
            script = script,
            glyphId = "$script.author.custom",
            letter = letter,
            strokes =
                strokes.mapIndexed { i, s ->
                    TemplateStroke(
                        id = "s${i+1}",
                        order = i + 1,
                        points = s.points.map { listOf(it.x, it.y) },
                        tolerance = tolerance,
                    )
                },
            nib = Nib(angle, width),
            provenance = Provenance(author = "Midad local author", reviewedBy = null),
        )
    val json = remember(template) { authorJson.encodeToString(template) }
    val save =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json"),
        ) { uri ->
            uri?.let {
                scope.launch {
                    result =
                        runCatching {
                            withContext(Dispatchers.IO) {
                                val output =
                                    context.contentResolver.openOutputStream(it, "wt")
                                        ?: error("No output")
                                output.bufferedWriter().use { writer -> writer.write(json) }
                            }
                            R.string.shell_author_saved
                        }
                            .getOrElse { R.string.shell_operation_failed }
                }
            }
        }
    Column(
        Modifier.fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onBack) { Text(stringResource(R.string.shell_back)) }
        Text(stringResource(R.string.shell_author), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.shell_author_note), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(
            letter,
            { letter = it.take(30) },
            label = { Text(stringResource(R.string.shell_author_letter)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(
                script == "kufic",
                { script = "kufic" },
                label = { Text(stringResource(R.string.shell_kufic)) },
            )
            FilterChip(
                script == "ruqah",
                { script = "ruqah" },
                label = { Text(stringResource(R.string.shell_ruqah)) },
            )
        }
        Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
            Text(
                letter,
                color = MaterialTheme.colorScheme.primary.copy(alpha = .15f),
                fontFamily =
                    FontFamily(
                        Font(if (script == "ruqah") R.font.aref_ruqaa else R.font.reem_kufi),
                    ),
                fontSize = 180.sp,
            )
            InkCanvas(
                strokes,
                { stroke ->
                    strokes =
                        strokes +
                            if (snap)
                                Stroke(
                                    stroke.points.map {
                                        it.copy(x = round(it.x * 2) / 2, y = round(it.y * 2) / 2)
                                    },
                                )
                            else stroke
                },
                modifier = Modifier.fillMaxSize(),
                logicalWidth = 12f,
                logicalHeight = 12f,
                nibWidth = width,
                nibAngle = angle,
                paper = Color.Transparent,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.shell_author_snap), Modifier.weight(1f))
            Switch(snap, { snap = it })
        }
        Text(stringResource(R.string.shell_author_tolerance, tolerance))
        Slider(tolerance, { tolerance = it }, valueRange = .1f..1f)
        Text(stringResource(R.string.shell_author_nib, width, angle))
        Slider(width, { width = it }, valueRange = .1f..1.5f)
        Slider(angle, { angle = it }, valueRange = 0f..90f)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { strokes = strokes.dropLast(1) },
                enabled = strokes.isNotEmpty(),
            ) {
                Text(stringResource(R.string.shell_undo))
            }
            OutlinedButton(onClick = { strokes = emptyList() }) {
                Text(stringResource(R.string.shell_clear))
            }
        }
        Button(
            onClick = { save.launch("midad-template.json") },
            enabled = letter.isNotBlank() && strokes.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.shell_author_export))
        }
        result?.let { Text(stringResource(it)) }
    }
}
