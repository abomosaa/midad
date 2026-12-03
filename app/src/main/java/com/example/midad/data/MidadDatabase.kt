package com.example.midad.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable @Entity(tableName = "glyph_progress")
data class GlyphProgressEntity(
    @PrimaryKey val glyphId: String, val script: String, val bestTotal: Float = 0f,
    val bestStars: Int = 0, val attempts: Int = 0, val learned: Boolean = false, val box: Int = 1,
    val lastPracticedAt: Long = 0L, val nextDueAt: Long = 0L, val successfulFreeDaysJson: String = "[]",
)
@Serializable @Entity(tableName = "attempts", indices = [Index("glyphId")])
data class AttemptEntity(
    @PrimaryKey val id: String, val glyphId: String, val mode: String, val total: Float,
    val metricsJson: String, val strokesJson: String, val createdAt: Long,
)
@Serializable @Entity(tableName = "lawhas")
data class LawhaEntity(
    @PrimaryKey val id: String, val title: String, val script: String, val canvasJson: String,
    val thumbnailPath: String = "", val createdAt: Long, val updatedAt: Long,
)
@Serializable @Entity(tableName = "practice_days")
data class PracticeDayEntity(@PrimaryKey val epochDay: Long)

/** Lightweight history row: never projects drawing or metric JSON into home/history flows. */
data class AttemptSummary(
    val id: String, val glyphId: String, val mode: String, val total: Float, val createdAt: Long,
)

@Dao interface MidadDao {
    @Query("SELECT * FROM glyph_progress ORDER BY glyphId") fun observeProgress(): Flow<List<GlyphProgressEntity>>
    @Query("SELECT * FROM glyph_progress") suspend fun allProgress(): List<GlyphProgressEntity>
    @Query("SELECT * FROM glyph_progress WHERE glyphId=:id") suspend fun progress(id: String): GlyphProgressEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveProgress(progress: GlyphProgressEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveAttempt(attempt: AttemptEntity)
    @Query("DELETE FROM attempts WHERE glyphId=:glyphId AND id NOT IN (SELECT id FROM attempts WHERE glyphId=:glyphId ORDER BY createdAt DESC, rowid DESC LIMIT 20)") suspend fun trimAttempts(glyphId: String)
    @Query("SELECT * FROM attempts WHERE glyphId=:glyphId ORDER BY createdAt DESC, rowid DESC LIMIT 20") suspend fun attempts(glyphId: String): List<AttemptEntity>
    @Query("SELECT * FROM attempts ORDER BY createdAt DESC, rowid DESC") suspend fun allAttempts(): List<AttemptEntity>
    @Query("SELECT id, glyphId, mode, total, createdAt FROM attempts ORDER BY createdAt DESC, rowid DESC LIMIT :limit")
    fun observeRecentAttemptSummaries(limit: Int = 200): Flow<List<AttemptSummary>>
    @Query("SELECT COUNT(*) FROM attempts WHERE createdAt >= :startInclusive AND createdAt < :endExclusive")
    fun observeAttemptCountBetween(startInclusive: Long, endExclusive: Long): Flow<Int>
    @Query("SELECT id, glyphId, mode, total, createdAt FROM attempts WHERE glyphId=:glyphId ORDER BY createdAt DESC, rowid DESC LIMIT 20")
    fun observeGlyphAttemptSummaries(glyphId: String): Flow<List<AttemptSummary>>
    @Query("SELECT * FROM lawhas ORDER BY updatedAt DESC") fun observeLawhas(): Flow<List<LawhaEntity>>
    @Query("SELECT * FROM lawhas ORDER BY updatedAt DESC") suspend fun allLawhas(): List<LawhaEntity>
    @Query("SELECT * FROM lawhas WHERE id=:id") suspend fun lawha(id: String): LawhaEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveLawha(lawha: LawhaEntity)
    @Query("DELETE FROM lawhas WHERE id=:id") suspend fun deleteLawha(id: String)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun savePracticeDay(day: PracticeDayEntity)
    @Query("SELECT * FROM practice_days ORDER BY epochDay") suspend fun allPracticeDays(): List<PracticeDayEntity>
    @Query("DELETE FROM attempts") suspend fun deleteAttempts()
    @Query("DELETE FROM glyph_progress") suspend fun deleteProgress()
    @Query("DELETE FROM lawhas") suspend fun deleteLawhas()
    @Query("DELETE FROM practice_days") suspend fun deletePracticeDays()
}
@Database(entities = [GlyphProgressEntity::class, AttemptEntity::class, LawhaEntity::class, PracticeDayEntity::class], version = 1, exportSchema = true)
abstract class MidadDatabase : RoomDatabase() { abstract fun dao(): MidadDao }
