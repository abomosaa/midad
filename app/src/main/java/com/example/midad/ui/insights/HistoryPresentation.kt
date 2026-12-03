package com.example.midad.ui.insights

import com.example.midad.data.AttemptSummary

internal data class HistoryRow(val attempt: AttemptSummary, val score: Float?, val deltaFromPrevious: Float?)
internal data class HistorySnapshot(val rows: List<HistoryRow>, val best: Float?, val latest: Float?, val delta: Float?)

/** Stable ties preserve Room's rowid ordering; a mixed-guide list has no aggregate skill score. */
internal fun historySnapshot(attempts: List<AttemptSummary>, glyphId: String?): HistorySnapshot {
    val sorted = attempts.withIndex().filter { glyphId == null || it.value.glyphId == glyphId }
        .sortedWith(compareByDescending<IndexedValue<AttemptSummary>> { it.value.createdAt }.thenBy { it.index })
        .take(200).map { it.value }
    val scores = sorted.map { it.total.takeIf(Float::isFinite)?.coerceIn(0f, 1f) }
    val rows = sorted.mapIndexed { index, attempt ->
        val prior = (index + 1 until sorted.size).firstOrNull { sorted[it].glyphId == attempt.glyphId }
        val delta = prior?.let { previous -> scores[index]?.let { score -> scores[previous]?.let { score - it } } }
        HistoryRow(attempt, scores[index], delta)
    }
    if (glyphId == null) return HistorySnapshot(rows, null, null, null)
    return HistorySnapshot(rows, scores.filterNotNull().maxOrNull(), scores.firstOrNull(), rows.firstOrNull()?.deltaFromPrevious)
}
