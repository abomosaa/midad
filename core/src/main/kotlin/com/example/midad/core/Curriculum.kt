package com.example.midad.core

import kotlinx.serialization.Serializable
import kotlin.math.ceil

/** Local epoch-days supplied by the caller keep scheduling independent of Android/time zones. */
@Serializable data class ProgressState(
    val glyphId: String, val bestTotal: Float = 0f, val bestStars: Int = 0, val attempts: Int = 0,
    val learned: Boolean = false, val box: Int = 1, val lastPracticedDay: Long? = null,
    val nextDueDay: Long? = null, val successfulFreeDays: Set<Long> = emptySet(),
)
object ReviewScheduler {
    val intervals: List<Int> = listOf(1, 2, 4, 8, 16)
    fun record(previous: ProgressState, total: Float, stars: Int, mode: Mode, epochDay: Long): ProgressState {
        require(stars in 0..3)
        require(total.isFinite() && total in 0f..1f)
        val successful = previous.successfulFreeDays + if (mode == Mode.FREE && stars >= 2) setOf(epochDay) else emptySet()
        val oldBox = previous.box.coerceIn(1, 5)
        val box = when {
            stars < 2 -> (oldBox - 1).coerceAtLeast(1)
            previous.lastPracticedDay == epochDay -> oldBox
            previous.attempts == 0 -> 1
            else -> (oldBox + 1).coerceAtMost(5)
        }
        return previous.copy(
            bestTotal = maxOf(previous.bestTotal, total), bestStars = maxOf(previous.bestStars, stars),
            attempts = (previous.attempts.toLong() + 1).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            learned = previous.learned || successful.size >= 2, box = box,
            lastPracticedDay = epochDay, nextDueDay = epochDay + intervals[box - 1],
            successfulFreeDays = successful.sortedDescending().take(32).toSet(),
        )
    }
    fun due(progress: Collection<ProgressState>, epochDay: Long): List<ProgressState> = progress
        .filter { it.attempts > 0 && (it.nextDueDay ?: Long.MAX_VALUE) <= epochDay }
        .sortedWith(compareBy<ProgressState> { it.nextDueDay }.thenBy { it.bestTotal }.thenBy { it.glyphId })
    fun familyUnlocked(familyIndex: Int, families: List<List<String>>, progress: Map<String, ProgressState>): Boolean {
        if (familyIndex !in families.indices) return false
        if (familyIndex == 0) return true
        return (0 until familyIndex).all { index ->
            val ids = families[index]
            ids.isNotEmpty() && ids.count { progress[it]?.learned == true } >= ceil(ids.size * 0.7).toInt()
        }
    }
    fun streak(practicedDays: Set<Long>, today: Long): Int {
        var day = if (today in practicedDays) today else today - 1
        var count = 0
        while (day in practicedDays) { count++; day-- }
        return count
    }
    fun <T> retainAttempts(attemptsNewestFirst: List<T>, maximum: Int = 20): List<T> = attemptsNewestFirst.take(maximum.coerceIn(0, 20))
}
