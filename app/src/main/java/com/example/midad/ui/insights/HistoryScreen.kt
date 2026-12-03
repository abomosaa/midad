package com.example.midad.ui.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.midad.R
import com.example.midad.core.GlyphTemplate
import com.example.midad.core.ScoringEngine
import com.example.midad.data.AttemptSummary
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(templates: List<GlyphTemplate>, attempts: List<AttemptSummary>, glyphId: String? = null,
    loading: Boolean = false, onBack: () -> Unit, onPractice: (String) -> Unit,
    error: Boolean = false, onRetry: (() -> Unit)? = null, language: String? = null) {
    val snapshot = remember(attempts, glyphId) { historySnapshot(attempts, glyphId) }
    val guides = remember(templates) { templates.associateBy { it.glyphId } }
    val ownerLocale = LocalLocale.current.platformLocale
    val locale = remember(language, ownerLocale) { language?.let(Locale::forLanguageTag) ?: ownerLocale }
    val percentages = remember(locale) { NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 0 } }
    val decimals = remember(locale) { NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 } }
    val dates = remember(locale) { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale) }
    val unknown = stringResource(R.string.insights_unavailable)
    fun percentage(value: Float?): String = value?.let { percentages.format(it) } ?: unknown
    Scaffold(topBar = {
        TopAppBar(title = { Text(stringResource(R.string.insights_history_title)) }, navigationIcon = {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp).testTag("history_back")) { Text(stringResource(R.string.insights_back)) }
        })
    }) { padding ->
        when {
            loading -> Column(Modifier.fillMaxSize().padding(padding).testTag("history_loading"), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(); Spacer(Modifier.height(16.dp)); Text(stringResource(R.string.insights_loading))
            }
            error -> Column(Modifier.fillMaxSize().padding(padding).padding(24.dp).testTag("history_error"), verticalArrangement = Arrangement.Center) {
                Text(stringResource(R.string.insights_error_title), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(12.dp)); Text(stringResource(R.string.insights_error_body))
                if (onRetry != null) Button(onClick = onRetry, modifier = Modifier.padding(top = 20.dp).heightIn(min = 48.dp).testTag("history_retry")) {
                    Text(stringResource(R.string.insights_retry))
                }
            }
            snapshot.rows.isEmpty() -> Column(Modifier.fillMaxSize().padding(padding).padding(24.dp).testTag("history_empty"), verticalArrangement = Arrangement.Center) {
                Text(stringResource(R.string.insights_empty_title), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(12.dp)); Text(stringResource(R.string.insights_empty_body))
                val guide = glyphId?.let(guides::get)
                if (guide != null) Button(onClick = { onPractice(guide.glyphId) }, modifier = Modifier.padding(top = 20.dp).heightIn(min = 48.dp)) { Text(stringResource(R.string.insights_practice)) }
            }
            else -> LazyColumn(Modifier.fillMaxSize().padding(padding).testTag("history_list"), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Text(stringResource(R.string.insights_history_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (glyphId != null) {
                    item {
                        val guide = guides[glyphId]
                        if (guide != null) GuideHeading(guide) else Text(stringResource(R.string.insights_missing_guide), style = MaterialTheme.typography.titleLarge)
                    }
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SummaryValue(R.string.insights_best_saved, percentage(snapshot.best), "history_summary_best")
                                SummaryValue(R.string.insights_latest, percentage(snapshot.latest), "history_summary_latest")
                                val delta = snapshot.delta?.let {
                                    val number = decimals.format(it * 100)
                                    val signed = if (it > 0f) stringResource(R.string.insights_positive, number) else number
                                    stringResource(R.string.insights_percentage_points, signed)
                                } ?: stringResource(R.string.insights_no_comparison)
                                SummaryValue(R.string.insights_delta_previous, delta, "history_summary_delta")
                            }
                        }
                    }
                    item { HistoryTrend(snapshot.rows.asReversed().map { it.score }, percentages) }
                }
                items(snapshot.rows, key = { it.attempt.id }) { row ->
                    val guide = guides[row.attempt.glyphId]
                    Card(Modifier.fillMaxWidth().testTag("history_row_${row.attempt.id}")) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (guide != null) GuideHeading(guide) else Text(stringResource(R.string.insights_missing_guide), style = MaterialTheme.typography.titleMedium)
                            val date = row.attempt.createdAt.takeIf { it in 0..253402300799999L }?.let { dates.format(Date(it)) } ?: stringResource(R.string.insights_date_unavailable)
                            Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(stringResource(R.string.insights_mode_format, stringResource(modeLabel(row.attempt.mode))), style = MaterialTheme.typography.labelLarge)
                            Text(stringResource(R.string.insights_match, percentage(row.score)), style = MaterialTheme.typography.titleMedium)
                            if (row.score != null) Text(stringResource(R.string.insights_stars, ScoringEngine.stars(row.score)), style = MaterialTheme.typography.bodySmall)
                            if (glyphId != null && row.deltaFromPrevious != null) {
                                val value = decimals.format(row.deltaFromPrevious * 100)
                                val signed = if (row.deltaFromPrevious > 0f) stringResource(R.string.insights_positive, value) else value
                                Text(stringResource(R.string.insights_row_delta, signed), style = MaterialTheme.typography.bodySmall)
                            }
                            OutlinedButton(onClick = { onPractice(row.attempt.glyphId) }, enabled = guide != null, modifier = Modifier.heightIn(min = 48.dp).testTag("history_practice_${row.attempt.id}")) {
                                Text(stringResource(R.string.insights_practice))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryValue(label: Int, value: String, tag: String) {
    Column(Modifier.fillMaxWidth().testTag(tag), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.bodySmall)
        Text(value, style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("${tag}_value"))
    }
}

@Composable
private fun GuideHeading(guide: GlyphTemplate) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(guide.letter, style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.insights_guide_description, stringResource(scriptLabel(guide.script)), stringResource(formLabel(guide.form))),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HistoryTrend(scores: List<Float?>, percentages: NumberFormat) {
    val ink = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val description = stringResource(R.string.insights_chart_description)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.insights_trend_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.insights_trend_note), style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth().height(160.dp)) {
                Column(Modifier.fillMaxHeight().widthIn(min = 40.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    listOf(1, .5, 0).forEach { Text(percentages.format(it), style = MaterialTheme.typography.labelSmall) }
                }
                Canvas(Modifier.weight(1f).fillMaxHeight().padding(8.dp).testTag("history_chart").semantics { contentDescription = description }) {
                    val inset = 6.dp.toPx(); val w = (size.width - inset * 2).coerceAtLeast(0f); val h = (size.height - inset * 2).coerceAtLeast(0f)
                    listOf(0f, .5f, 1f).forEach { y -> drawLine(grid, Offset(inset, inset + y * h), Offset(inset + w, inset + y * h), 1.dp.toPx()) }
                    fun point(index: Int, score: Float): Offset {
                        val fraction = if (scores.size <= 1) .5f else index.toFloat() / (scores.size - 1)
                        return Offset(inset + (if (rtl) 1f - fraction else fraction) * w, inset + (1f - score) * h)
                    }
                    scores.forEachIndexed { i, score -> if (score != null) {
                        val p = point(i, score)
                        if (i > 0) scores[i - 1]?.let { drawLine(ink, point(i - 1, it), p, 2.dp.toPx()) }
                        drawCircle(ink, 4.dp.toPx(), p)
                    } }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.insights_oldest), style = MaterialTheme.typography.labelSmall)
                Text(stringResource(R.string.insights_newest), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End)
            }
        }
    }
}

private fun modeLabel(mode: String) = when (mode.uppercase(Locale.ROOT)) {
    "TRACE" -> R.string.insights_trace; "RECALL" -> R.string.insights_recall; "FREE" -> R.string.insights_free; else -> R.string.insights_unknown_mode
}
private fun scriptLabel(script: String) = when (script) {
    "kufic" -> R.string.insights_kufic; "ruqah" -> R.string.insights_ruqah; else -> R.string.insights_unknown_script
}
private fun formLabel(form: String) = when (form) {
    "isolated" -> R.string.insights_isolated; "initial" -> R.string.insights_initial; "medial" -> R.string.insights_medial
    "final" -> R.string.insights_final; "word" -> R.string.insights_word; "drill" -> R.string.insights_drill; "ligature" -> R.string.insights_ligature
    else -> R.string.insights_other_form
}
