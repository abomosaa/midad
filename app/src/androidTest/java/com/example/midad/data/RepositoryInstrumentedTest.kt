package com.example.midad.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.midad.core.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RepositoryInstrumentedTest {
    private lateinit var db: MidadDatabase
    private lateinit var repository: MidadRepository
    @Before fun before() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, MidadDatabase::class.java).build()
        repository = MidadRepository(db, SettingsStore(context))
    }
    @After fun after() { db.close() }
    @Test fun retainsTwentyAttemptsAndSameDayDoesNotMaster() = runBlocking {
        val attempt = Attempt("kufic.alif.isolated", Mode.FREE, listOf(Stroke(listOf(Pt(1f, 1f, 10), Pt(1f, 3f, 20)))))
        val feedback = Feedback(Metrics(1f, 1f, 1f, 1f, 1f, 1f), 1f, 3)
        repeat(25) { repository.recordAttempt(attempt, feedback, "kufic") }
        assertEquals(20, db.dao().attempts(attempt.glyphId).size)
        val progress = db.dao().progress(attempt.glyphId)!!
        assertEquals(25, progress.attempts); assertFalse(progress.learned)
        assertEquals(1, progress.box); assertEquals(1, db.dao().allPracticeDays().size); assertEquals(1, repository.currentStreak())
    }
    @Test fun invalidImportPreservesExistingDataAndValidImportRestoresIt() = runBlocking {
        val id = repository.saveLawha(null, "Ink study", "{\"strokes\":[]}")
        val backup = repository.exportBackup()
        var rejected = false
        try { repository.restoreBackup("{\"schema\":99}") } catch (_: IllegalArgumentException) { rejected = true }
        assertTrue(rejected); assertEquals("Ink study", db.dao().lawha(id)!!.title)
        repository.deleteLawha(id); repository.restoreBackup(backup)
        assertEquals("Ink study", db.dao().lawha(id)!!.title)
    }
    @Test fun historyProjectionIsBoundedOrderedAndDoesNotReadDrawingJson() = runBlocking {
        repeat(25) { index -> db.dao().saveAttempt(AttemptEntity("id-$index", "kufic.alif.isolated", "FREE", .8f,
            "intentionally unreadable metrics", "intentionally unreadable drawing", 100L + index)) }
        db.dao().trimAttempts("kufic.alif.isolated")
        db.dao().saveAttempt(AttemptEntity("other", "ruqah.ba.final", "TRACE", .3f, "", "", 1000L))
        val glyph = repository.observeGlyphAttemptSummaries("kufic.alif.isolated").first()
        assertEquals(20, glyph.size); assertEquals("id-24", glyph.first().id); assertEquals("id-5", glyph.last().id)
        val recent = repository.observeRecentAttemptSummaries(3).first()
        assertEquals(listOf("other", "id-24", "id-23"), recent.map { it.id })
        assertEquals(21, repository.observeAttemptCountBetween(0, 1001).first())
        assertEquals(0, repository.observeAttemptCountBetween(100, 100).first())
    }
    @Test fun goalCountUsesHalfOpenLocalDayBoundariesIncludingDst() = runBlocking {
        val day = LocalDate.of(2026, 3, 8)
        val zone = ZoneId.of("America/New_York")
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(23L * 60 * 60 * 1000, end - start)
        listOf(start - 1, start, start + 1, end - 1, end).forEachIndexed { index, time ->
            db.dao().saveAttempt(AttemptEntity("boundary-$index", "kufic.alif.isolated", "FREE", .8f, "", "", time))
        }
        assertEquals(3, repository.observeAttemptCountBetween(start, end).first())
        assertEquals(1, repository.observeAttemptCountBetween(end, end + 1).first())
        assertEquals(1, repository.observeAttemptCountBetween(start - 1, start).first())
    }
    @Test fun retentionStillAllowsEverySupportedDailyGoalToBeCompleted() = runBlocking {
        repeat(35) { index -> db.dao().saveAttempt(AttemptEntity("goal-$index", "kufic.alif.isolated", "TRACE", .5f, "", "", 100L + index)) }
        db.dao().trimAttempts("kufic.alif.isolated")
        val retained = repository.observeAttemptCountBetween(100, 200).first()
        assertEquals(20, retained)
        listOf(5, 10, 20).forEach { goal -> assertEquals(goal, retained.coerceAtMost(goal)) }
    }
    @Test fun legacySchemaOneBackupRestoresProfilesAndPersonalizationDefaults() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val settings = SettingsStore(context)
        val original = settings.settings.first()
        try {
            repository.restoreBackup("""{"schema":1,"settings":{"noiseFactor":1.2,"language":"en"}}""")
            val restored = settings.settings.first()
            assertEquals(1.2f, restored.fingerNoiseFactor, 0f)
            assertEquals(1.2f, restored.stylusNoiseFactor, 0f)
            assertEquals(5, restored.dailyGoal); assertTrue(restored.favoriteGlyphIds.isEmpty())
            assertEquals(.24f, restored.guideOpacity, 0f); assertTrue(restored.lessonGridEnabled)
        } finally { settings.update(original) }
    }
    @Test fun backupRoundTripPreservesTieOrderAndDistinctDrawingsAcrossGlyphs() = runBlocking {
        val settings = SettingsStore(InstrumentationRegistry.getInstrumentation().targetContext)
        val originalSettings = settings.settings.first()
        try {
            val glyphs = listOf("kufic.alif.isolated", "ruqah.ba.final")
            val timestamp = 1_790_000_000_000L
            val metrics = MidadJson.encodeToString(Metrics(1f, 1f, 1f, 1f, 1f, 1f))
            repeat(46) { index ->
                val strokes = MidadJson.encodeToString(listOf(Stroke(listOf(Pt(index.toFloat(), 2f, index.toLong())))))
                db.dao().saveAttempt(AttemptEntity("tie-$index", glyphs[index % 2], "FREE", .8f, metrics, strokes, timestamp))
            }
            glyphs.forEach { db.dao().trimAttempts(it) }
            val before = db.dao().allAttempts()
            assertEquals(40, before.size)
            val globalOrder = repository.observeRecentAttemptSummaries().first().map { it.id }
            val glyphOrders = glyphs.associateWith { repository.observeGlyphAttemptSummaries(it).first().map { row -> row.id } }
            val backup = repository.exportBackup()
            repository.restoreBackup(backup)
            assertEquals(before, db.dao().allAttempts())
            assertEquals(globalOrder, repository.observeRecentAttemptSummaries().first().map { it.id })
            glyphs.forEach { glyph -> assertEquals(glyphOrders[glyph], repository.observeGlyphAttemptSummaries(glyph).first().map { it.id }) }
        } finally { settings.update(originalSettings) }
    }
}
