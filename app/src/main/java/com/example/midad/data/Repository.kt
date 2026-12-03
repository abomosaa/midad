package com.example.midad.data

import android.content.Context
import androidx.room.withTransaction
import com.example.midad.core.*
import com.example.midad.reminders.ReminderScheduler
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*

class ContentRepository(private val context: Context) {
    suspend fun load(): List<GlyphTemplate> = withContext(Dispatchers.IO) {
        val result = mutableListOf<GlyphTemplate>()
        for (script in listOf("kufic", "ruqah")) {
            val base = "packs/$script"
            val manifest = MidadJson.parseToJsonElement(context.assets.open("$base/pack.json").bufferedReader().use { it.readText() }).jsonObject
            val files = manifest["templates"]?.jsonArray ?: error("Missing template index")
            require(files.size in 1..1000)
            files.forEach { entry ->
                val filename = entry.jsonPrimitive.content
                require(filename.matches(Regex("[A-Za-z0-9_.-]+\\.json")))
                val text = context.assets.open("$base/$filename").bufferedReader().use { it.readText() }
                require(text.length <= 500_000)
                val t = MidadJson.decodeFromString<GlyphTemplate>(text)
                require(t.schema == 1 && t.script == script && t.glyphId.isNotBlank())
                require(t.box.w.isFinite() && t.box.h.isFinite() && t.box.w > 0 && t.box.h > 0 && t.unit.isFinite() && t.unit > 0)
                require(t.strokes.size in 1..256)
                t.strokes.forEach { s -> require(s.points.size in 1..4096 && s.tolerance.isFinite() && s.tolerance > 0 && s.points.all { it.size == 2 && it.all(Float::isFinite) }) }
                result += t
            }
        }
        require(result.map { it.glyphId }.toSet().size == result.size)
        result.sortedWith(compareBy({ it.script }, { it.level }, { it.family }, { it.glyphId }))
    }
}
class MidadRepository(
    private val database: MidadDatabase, private val settingsStore: SettingsStore,
    private val reminderScheduler: ReminderScheduler = ReminderScheduler(settingsStore.applicationContext),
) {
    private val dao = database.dao()
    private val writes = Mutex()
    val observeProgress: Flow<List<GlyphProgressEntity>> = dao.observeProgress()
    val observeLawhas: Flow<List<LawhaEntity>> = dao.observeLawhas()
    fun observeRecentAttemptSummaries(limit: Int = 200): Flow<List<AttemptSummary>> {
        require(limit in 1..200)
        return dao.observeRecentAttemptSummaries(limit)
    }
    fun observeAttemptCountBetween(startInclusive: Long, endExclusive: Long): Flow<Int> {
        require(startInclusive <= endExclusive)
        return dao.observeAttemptCountBetween(startInclusive, endExclusive)
    }
    fun observeGlyphAttemptSummaries(glyphId: String): Flow<List<AttemptSummary>> {
        require(SettingsValidation.validGlyphId(glyphId))
        return dao.observeGlyphAttemptSummaries(glyphId)
    }
    suspend fun recordAttempt(attempt: Attempt, feedback: Feedback, script: String) = writes.withLock {
        require(script in setOf("kufic", "ruqah") && feedback.total.isFinite() && feedback.total in 0f..1f && feedback.stars in 0..3)
        require(attempt.glyphId.isNotBlank() && attempt.strokes.size <= 256 && attempt.strokes.sumOf { it.points.size.toLong() } <= 100_000)
        require(attempt.strokes.all { s -> s.points.all { it.x.isFinite() && it.y.isFinite() && it.pressure.isFinite() } })
        val now = System.currentTimeMillis(); val zone = ZoneId.systemDefault()
        val day = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay()
        database.withTransaction {
            val old = dao.progress(attempt.glyphId) ?: GlyphProgressEntity(attempt.glyphId, script)
            val state = ProgressState(
                old.glyphId, old.bestTotal, old.bestStars, old.attempts, old.learned, old.box,
                old.lastPracticedAt.takeIf { it > 0 }?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toEpochDay() },
                successfulFreeDays = MidadJson.decodeFromString<List<Long>>(old.successfulFreeDaysJson).toSet(),
            )
            val next = ReviewScheduler.record(state, feedback.total, feedback.stars, attempt.mode, day)
            dao.saveAttempt(AttemptEntity(UUID.randomUUID().toString(), attempt.glyphId, attempt.mode.name, feedback.total,
                MidadJson.encodeToString(feedback.metrics), MidadJson.encodeToString(attempt.strokes), now))
            dao.trimAttempts(attempt.glyphId); dao.savePracticeDay(PracticeDayEntity(day))
            dao.saveProgress(old.copy(script = script, bestTotal = next.bestTotal, bestStars = next.bestStars, attempts = next.attempts,
                learned = next.learned, box = next.box, lastPracticedAt = now,
                nextDueAt = LocalDate.ofEpochDay(next.nextDueDay ?: day + 1).atStartOfDay(zone).toInstant().toEpochMilli(),
                successfulFreeDaysJson = MidadJson.encodeToString(next.successfulFreeDays.sorted())))
        }
    }
    suspend fun saveLawha(existingId: String?, title: String, canvasJson: String): String = writes.withLock {
        require(title.length <= 200)
        withContext(Dispatchers.Default) { BackupValidator.validateCanvas(canvasJson) }
        val now = System.currentTimeMillis(); val old = existingId?.let { dao.lawha(it) }
        val id = old?.id ?: existingId ?: UUID.randomUUID().toString()
        dao.saveLawha(LawhaEntity(id, title.trim(), old?.script ?: "free", canvasJson, "", old?.createdAt ?: now, now)); id
    }
    suspend fun deleteLawha(id: String) = writes.withLock { dao.deleteLawha(id) }
    suspend fun clearAll() = writes.withLock {
        reminderScheduler.schedule(false)
        database.withTransaction { dao.deleteAttempts(); dao.deleteProgress(); dao.deleteLawhas(); dao.deletePracticeDays() }
        settingsStore.reset()
    }
    suspend fun exportBackup(): String = writes.withLock { withContext(Dispatchers.IO) {
        val settings = settingsStore.settings.first()
        database.withTransaction {
            val backup = BackupData(settings = settings, progress = dao.allProgress(), attempts = dao.allAttempts(), lawhas = dao.allLawhas(), practiceDays = dao.allPracticeDays())
            require(backup.lawhas.size <= 200 && backup.progress.size <= 10_000 && backup.attempts.size <= 50_000)
            val estimated = backup.attempts.sumOf { it.strokesJson.length.toLong() + it.metricsJson.length } + backup.lawhas.sumOf { it.canvasJson.length.toLong() }
            require(estimated <= BackupValidator.MAX_BACKUP_CHARS)
            val encoded = MidadJson.encodeToString(backup)
            require(encoded.length <= BackupValidator.MAX_BACKUP_CHARS && encoded.toByteArray(Charsets.UTF_8).size <= BackupValidator.MAX_BACKUP_BYTES)
            encoded
        }
    } }
    suspend fun restoreBackup(text: String) {
        val backup = withContext(Dispatchers.Default) { BackupValidator.decode(text) }
        writes.withLock {
            val oldSettings = settingsStore.settings.first()
            try {
                database.withTransaction {
                    dao.deleteAttempts(); dao.deleteProgress(); dao.deleteLawhas(); dao.deletePracticeDays()
                    backup.progress.forEach { dao.saveProgress(it) }
                    val retainedPerGlyph = mutableMapOf<String, Int>()
                    // Stable sorting retains the exported global order for equal timestamps.
                    // Insert oldest first so SQLite rowid DESC reproduces that order after restore.
                    backup.attempts.sortedByDescending { it.createdAt }.filter { attempt ->
                        val count = retainedPerGlyph[attempt.glyphId] ?: 0
                        if (count < 20) {
                            retainedPerGlyph[attempt.glyphId] = count + 1
                            true
                        } else false
                    }.asReversed().forEach { dao.saveAttempt(it) }
                    backup.lawhas.forEach { dao.saveLawha(it) }; backup.practiceDays.forEach { dao.savePracticeDay(it) }
                    settingsStore.update(backup.settings.copy(dailyReminder = false))
                }
            } catch (e: Exception) {
                withContext(NonCancellable) {
                    runCatching { settingsStore.update(oldSettings) }.onFailure(e::addSuppressed)
                }
                throw e
            }
            reminderScheduler.schedule(false)
        }
    }
    suspend fun currentStreak(today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Int =
        ReviewScheduler.streak(dao.allPracticeDays().map { it.epochDay }.toSet(), today.toEpochDay())
}
