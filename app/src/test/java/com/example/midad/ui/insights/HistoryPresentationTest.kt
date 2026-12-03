package com.example.midad.ui.insights

import com.example.midad.data.AttemptSummary
import org.junit.Assert.*
import org.junit.Test

class HistoryPresentationTest {
    private fun attempt(id: String, glyph: String, score: Float, time: Long) = AttemptSummary(id, glyph, "FREE", score, time)

    @Test fun sameGuideSummariesUseChronologyInsteadOfInputOrderOrOtherGuides() {
        val input = listOf(attempt("old", "alif", .4f, 100), attempt("other", "ba", 1f, 500), attempt("best", "alif", .9f, 200), attempt("latest", "alif", .7f, 300))
        val snapshot = historySnapshot(input, "alif")
        assertEquals(listOf("latest", "best", "old"), snapshot.rows.map { it.attempt.id })
        assertEquals(.9f, snapshot.best!!, .0001f)
        assertEquals(.7f, snapshot.latest!!, .0001f)
        assertEquals(-.2f, snapshot.delta!!, .0001f)
    }

    @Test fun mixedGuidesNeverGetAnAggregateImprovementOrBestScore() {
        val snapshot = historySnapshot(listOf(attempt("a1", "a", .8f, 300), attempt("b", "b", 1f, 200), attempt("a0", "a", .6f, 100)), null)
        assertNull(snapshot.best); assertNull(snapshot.latest); assertNull(snapshot.delta)
        assertEquals(.2f, snapshot.rows.first().deltaFromPrevious!!, .0001f)
        assertNull(snapshot.rows[1].deltaFromPrevious)
    }

    @Test fun invalidScoresDoNotBecomeZeroOrSkipThePreviousAttemptForComparison() {
        val snapshot = historySnapshot(listOf(attempt("new", "a", .9f, 3), attempt("bad", "a", Float.NaN, 2), attempt("old", "a", .5f, 1)), "a")
        assertNull(snapshot.rows[1].score); assertNull(snapshot.delta)
        assertEquals(.9f, snapshot.best!!, 0f)
        val invalidLatest = historySnapshot(listOf(attempt("bad", "a", Float.POSITIVE_INFINITY, 3), attempt("old", "a", .5f, 1)), "a")
        assertNull(invalidLatest.latest); assertNull(invalidLatest.delta)
    }

    @Test fun scoresAreBoundedAndIdenticalTimestampsPreserveDatabaseOrder() {
        // UUID lexical order is deliberately opposite the newest-first order supplied by Room.
        val newerId = "88888888-8888-8888-8888-888888888888"
        val olderId = "00000000-0000-0000-0000-000000000000"
        val oldestId = "ffffffff-ffff-ffff-ffff-ffffffffffff"
        val snapshot = historySnapshot(listOf(attempt(newerId, "a", 4f, 100), attempt(olderId, "a", -2f, 100), attempt(oldestId, "a", .7f, 100)), "a")
        assertEquals(listOf(newerId, olderId, oldestId), snapshot.rows.map { it.attempt.id })
        assertEquals(1f, snapshot.rows.first().score!!, 0f); assertEquals(0f, snapshot.rows[1].score!!, 0f)
        assertEquals(1f, snapshot.delta!!, 0f)
    }

    @Test fun absentGuideAndUnpracticedHistoryStayEmpty() {
        assertTrue(historySnapshot(emptyList(), null).rows.isEmpty())
        assertTrue(historySnapshot(listOf(attempt("one", "a", .9f, 1)), "b").rows.isEmpty())
        assertNull(historySnapshot(emptyList(), "a").best)
    }
}
