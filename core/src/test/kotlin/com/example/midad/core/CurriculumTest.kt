package com.example.midad.core

import org.junit.Assert.*
import org.junit.Test

class CurriculumTest {
    @Test fun masteryRequiresTwoDifferentDaysInFreeMode() {
        var p = ProgressState("alif")
        p = ReviewScheduler.record(p, 0.9f, 3, Mode.TRACE, 100)
        p = ReviewScheduler.record(p, 0.9f, 3, Mode.RECALL, 101)
        assertFalse(p.learned)
        p = ReviewScheduler.record(p, 0.8f, 2, Mode.FREE, 101)
        p = ReviewScheduler.record(p, 0.9f, 3, Mode.FREE, 101)
        assertFalse(p.learned)
        p = ReviewScheduler.record(p, 0.8f, 2, Mode.FREE, 102)
        assertTrue(p.learned); assertEquals(setOf(101L, 102L), p.successfulFreeDays)
        assertEquals(0.9f, p.bestTotal, 0f); assertEquals(3, p.bestStars); assertEquals(5, p.attempts)
    }
    @Test fun thirtyDaySimulationUsesLeitnerIntervalsAndDoesNotPromoteTwicePerDay() {
        var p = ProgressState("alif")
        val days = mutableListOf<Long>()
        for (day in 0L..30L) if (p.nextDueDay == null || p.nextDueDay!! <= day) {
            p = ReviewScheduler.record(p, 0.9f, 3, Mode.FREE, day)
            val box = p.box; val due = p.nextDueDay
            p = ReviewScheduler.record(p, 0.9f, 3, Mode.FREE, day)
            assertEquals(box, p.box); assertEquals(due, p.nextDueDay); days += day
        }
        assertEquals(listOf(0L, 1L, 3L, 7L, 15L), days)
        assertEquals(5, p.box); assertEquals(31L, p.nextDueDay); assertTrue(p.learned)
        p = ReviewScheduler.record(p, 0.4f, 0, Mode.TRACE, 30)
        assertEquals(4, p.box); assertEquals(38L, p.nextDueDay); assertTrue(p.learned)
    }
    @Test fun dueQueueIsStableAndNeverIncludesUnpracticedGlyphs() {
        val p = listOf(ProgressState("new"), ProgressState("b", attempts = 2, nextDueDay = 10, bestTotal = 0.5f),
            ProgressState("a", attempts = 3, nextDueDay = 10, bestTotal = 0.4f), ProgressState("future", attempts = 1, nextDueDay = 11))
        assertEquals(listOf("a", "b"), ReviewScheduler.due(p, 10).map { it.glyphId })
    }
    @Test fun seventyPercentUnlockThresholdRoundsUpAndCannotSkipEarlierFamilies() {
        val families = listOf((1..10).map { "a$it" }, listOf("b"), listOf("c"))
        var progress = (1..6).associate { "a$it" to ProgressState("a$it", learned = true) }
        assertTrue(ReviewScheduler.familyUnlocked(0, families, progress)); assertFalse(ReviewScheduler.familyUnlocked(1, families, progress))
        progress = progress + ("a7" to ProgressState("a7", learned = true))
        assertTrue(ReviewScheduler.familyUnlocked(1, families, progress)); assertFalse(ReviewScheduler.familyUnlocked(2, families, progress))
        assertFalse(ReviewScheduler.familyUnlocked(-1, families, progress)); assertFalse(ReviewScheduler.familyUnlocked(3, families, progress))
    }
    @Test fun streakHandlesTodayYesterdayAndBreaks() {
        assertEquals(0, ReviewScheduler.streak(emptySet(), 100)); assertEquals(3, ReviewScheduler.streak(setOf(98L, 99L, 100L), 100))
        assertEquals(2, ReviewScheduler.streak(setOf(98L, 99L), 100)); assertEquals(0, ReviewScheduler.streak(setOf(97L, 98L), 100))
        assertEquals(1, ReviewScheduler.streak(setOf(98L, 100L), 100))
    }
    @Test fun retainsTwentyAttemptsAndChecksInvalidStarsAndScore() {
        assertEquals((30 downTo 11).toList(), ReviewScheduler.retainAttempts((30 downTo 1).toList()))
        try { ReviewScheduler.record(ProgressState("a"), Float.NaN, 3, Mode.FREE, 1); fail() } catch (_: IllegalArgumentException) { }
        try { ReviewScheduler.record(ProgressState("a"), 0.9f, 4, Mode.FREE, 1); fail() } catch (_: IllegalArgumentException) { }
    }
}
