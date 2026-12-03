package com.example.midad.core

import org.junit.Assert.*
import org.junit.Test

class PracticeInsightsTest {
    private fun glyph(id: String, letter: String, form: String = "isolated") =
        GlyphTemplate("kufic", "kufic.$id.$form", letter, emptyList(), form = form)

    @Test fun allowedDailyGoalsHaveCappedCompletionAndConsistentRemaining() {
        for (target in listOf(5, 10, 20)) for (completed in listOf(Int.MIN_VALUE, -1, 0, 1, target - 1, target, target + 1, Int.MAX_VALUE)) {
            val result = PracticeInsights.dailyGoal(target, completed)
            assertEquals(target, result.target)
            assertEquals(completed.coerceIn(0, target), result.completed)
            assertEquals(target, result.completed + result.remaining)
            assertEquals(completed >= target, result.isComplete)
        }
    }
    @Test fun corruptDailyGoalPreferencesNormalizeToFive() {
        for (invalid in listOf(Int.MIN_VALUE, -1, 0, 1, 7, 15, 21, Int.MAX_VALUE)) {
            assertEquals(DailyGoalProgress(5, 0), PracticeInsights.dailyGoal(invalid, -20))
            assertEquals(DailyGoalProgress(5, 5), PracticeInsights.dailyGoal(invalid, 100))
        }
    }
    @Test fun dailyGoalValueCannotRepresentContradictoryState() {
        try { DailyGoalProgress(7, 2); fail("Invalid target accepted") } catch (_: IllegalArgumentException) { }
        try { DailyGoalProgress(5, 6); fail("Overfull completion accepted") } catch (_: IllegalArgumentException) { }
        try { DailyGoalProgress(5, -1); fail("Negative completion accepted") } catch (_: IllegalArgumentException) { }
    }
    @Test fun normalizationRemovesVocalizationTatweelAndDirectionalControls() {
        assertEquals("بسم الله", PracticeInsights.normalizeSearchText("  بِسْـمِ\u200f  اللَّهِ  "))
        assertEquals("ا ا ا ا", PracticeInsights.normalizeSearchText("أ إ آ ٱ"))
        assertEquals("im", PracticeInsights.normalizeSearchText("IM"))
    }
    @Test fun presentationFormsNormalizeToActualLettersAndLigatures() {
        assertEquals("ب", PracticeInsights.normalizeSearchText("ﺑ"))
        assertEquals("لا", PracticeInsights.normalizeSearchText("ﻻ"))
        assertTrue(PracticeInsights.matchesGlyph(glyph("ba", "ب"), "ﺑَـ"))
        assertTrue(PracticeInsights.matchesGlyph(glyph("lam_alif", "لا", "ligature"), "ﻻ"))
    }
    @Test fun alifVariantsFindAlifWithoutMatchingAlifInsideAnotherLettersName() {
        for (query in listOf("أ", "إ", "آ", "ٱ", "ا", "أَلِف", "alif", "ALeF", "ali")) {
            assertTrue(query, PracticeInsights.matchesGlyph(glyph("alif", "ا"), query))
        }
        assertFalse(PracticeInsights.matchesGlyph(glyph("ba", "ب"), "أ"))
    }
    @Test fun integralLetterDotsAndOtherLetterIdentitiesRemainDistinct() {
        val identities = listOf("ba" to "ب", "ta" to "ت", "tha" to "ث", "nun" to "ن", "ya" to "ي",
            "ha" to "ح", "kha" to "خ", "jim" to "ج", "fa" to "ف", "qaf" to "ق", "dal" to "د", "dhal" to "ذ")
        for ((id, letter) in identities) for ((otherId, query) in identities) {
            assertEquals("$id queried with $otherId", id == otherId, PracticeInsights.matchesGlyph(glyph(id, letter), query + "َ"))
        }
        assertEquals("ه ة ى ي", PracticeInsights.normalizeSearchText("ه ة ى ي"))
    }
    @Test fun englishAliasesAndPartialNamesDoNotConfuseKnownLetterNames() {
        assertTrue(PracticeInsights.matchesGlyph(glyph("ba", "ب"), "beh"))
        assertTrue(PracticeInsights.matchesGlyph(glyph("jim", "ج"), "JEEM"))
        assertTrue(PracticeInsights.matchesGlyph(glyph("ghayn", "غ"), "gh"))
        assertTrue(PracticeInsights.matchesGlyph(glyph("ta", "ت"), "ta"))
        assertFalse(PracticeInsights.matchesGlyph(glyph("tah", "ط"), "ta"))
        assertFalse(PracticeInsights.matchesGlyph(glyph("kha", "خ"), "ha"))
        assertFalse(PracticeInsights.matchesGlyph(glyph("heh", "ه"), "ha"))
        assertTrue(PracticeInsights.matchesGlyph(glyph("lam_alif", "لا", "ligature"), "  LAM   ALIF "))
    }
    @Test fun arabicNamesWordsAndEmptyQueriesWorkWithoutExposingIdentifiers() {
        assertTrue(PracticeInsights.matchesGlyph(glyph("ba", "ب", "medial"), "بَـاء"))
        assertTrue(PracticeInsights.matchesGlyph(glyph("heh", "ه"), "هاء"))
        assertTrue(PracticeInsights.matchesGlyph(GlyphTemplate("kufic", "kufic.word.qalam", "قلم", emptyList(), form = "word"), "قَلم"))
        assertTrue(PracticeInsights.matchesGlyph(GlyphTemplate("kufic", "kufic.word.qalam", "قلم", emptyList(), form = "word"), "qalam"))
        for (query in listOf("", "  ", "ـَـ")) assertTrue(PracticeInsights.matchesGlyph(glyph("ba", "ب"), query))
        assertFalse(PracticeInsights.matchesGlyph(glyph("ba", "ب"), "kufic.ba.isolated"))
        assertFalse(PracticeInsights.matchesGlyph(glyph("ba", "ب"), "isolated"))
        assertFalse(PracticeInsights.matchesGlyph(glyph("ba", "ب"), "missing"))
    }
    @Test fun retentionCannotExceedTwentyEvenWithOversizedRequest() {
        val newest = (50 downTo 1).toList()
        assertEquals((50 downTo 31).toList(), ReviewScheduler.retainAttempts(newest, Int.MAX_VALUE))
        assertEquals(emptyList<Int>(), ReviewScheduler.retainAttempts(newest, Int.MIN_VALUE))
        assertEquals((50 downTo 46).toList(), ReviewScheduler.retainAttempts(newest, 5))
    }
}
