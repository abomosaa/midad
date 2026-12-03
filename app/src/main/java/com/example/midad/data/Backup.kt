package com.example.midad.data

import com.example.midad.core.Metrics
import com.example.midad.core.Mode
import com.example.midad.core.Stroke
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.*

internal val MidadJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
@Serializable data class BackupData(
    val schema: Int = 1, val settings: AppSettings = AppSettings(),
    val progress: List<GlyphProgressEntity> = emptyList(), val attempts: List<AttemptEntity> = emptyList(),
    val lawhas: List<LawhaEntity> = emptyList(), val practiceDays: List<PracticeDayEntity> = emptyList(),
)
/** All validation finishes before any durable data is changed. */
object BackupValidator {
    const val MAX_BACKUP_CHARS = 20_000_000
    const val MAX_BACKUP_BYTES = 20 * 1024 * 1024
    const val MAX_CANVAS_CHARS = 5_000_000
    fun decode(text: String): BackupData {
        require(text.length in 2..MAX_BACKUP_CHARS && text.toByteArray(Charsets.UTF_8).size <= MAX_BACKUP_BYTES)
        checkNesting(text)
        val b = MidadJson.decodeFromString<BackupData>(text)
        require(b.schema == 1)
        SettingsValidation.validate(b.settings)
        require(b.progress.size <= 10_000 && b.attempts.size <= 50_000 && b.lawhas.size <= 200 && b.practiceDays.size <= 40_000)
        require(b.progress.distinctBy { it.glyphId }.size == b.progress.size)
        require(b.attempts.distinctBy { it.id }.size == b.attempts.size && b.lawhas.distinctBy { it.id }.size == b.lawhas.size)
        b.progress.forEach { p ->
            id(p.glyphId); require(p.script in setOf("kufic", "ruqah"))
            require(p.bestTotal.isFinite() && p.bestTotal in 0f..1f && p.bestStars in 0..3 && p.box in 1..5 && p.attempts in 0..10_000_000)
            time(p.lastPracticedAt); time(p.nextDueAt)
            require(p.successfulFreeDaysJson.length <= 100_000)
            val days = MidadJson.decodeFromString<List<Long>>(p.successfulFreeDaysJson)
            require(days.size <= 10_000 && days.all { it in 0..100_000 } && (!p.learned || days.toSet().size >= 2))
        }
        var points = 0L
        b.attempts.forEach { a ->
            id(a.id); id(a.glyphId); time(a.createdAt)
            require(a.mode in Mode.entries.map { it.name } && a.total.isFinite() && a.total in 0f..1f)
            require(a.metricsJson.length <= 20_000 && a.strokesJson.length <= MAX_CANVAS_CHARS)
            val m = MidadJson.decodeFromString<Metrics>(a.metricsJson)
            listOfNotNull(m.order, m.direction, m.shape, m.proportion, m.angle, m.steadiness, m.baseline, m.spacing).forEach { require(it.isFinite() && it in 0f..1f) }
            val strokes = MidadJson.decodeFromString<List<Stroke>>(a.strokesJson)
            require(strokes.size <= 256)
            strokes.forEach { s ->
                require(s.points.size <= 100_000); points += s.points.size
                require(s.points.all { it.x.isFinite() && it.y.isFinite() && kotlin.math.abs(it.x) <= 1_000_000 && kotlin.math.abs(it.y) <= 1_000_000 && it.pressure.isFinite() && it.pressure in 0f..4f && it.tMs >= 0 })
            }
        }
        require(points <= 2_000_000)
        b.lawhas.forEach { l ->
            id(l.id); time(l.createdAt); time(l.updatedAt)
            require(l.title.length <= 200 && l.script.length <= 50 && l.thumbnailPath.isEmpty())
            validateCanvas(l.canvasJson)
        }
        require(b.practiceDays.all { it.epochDay in 0..100_000 })
        return b
    }
    /** Mirrors the StudioDocument decoder without depending on Android or UI classes. */
    fun validateCanvas(text: String) {
        require(text.length in 2..MAX_CANVAS_CHARS); checkNesting(text)
        val root = MidadJson.parseToJsonElement(text)
        require(root is JsonObject)
        fun JsonObject.number(key: String, fallback: Float): Float {
            val v = get(key) ?: return fallback
            require(v is JsonPrimitive && !v.isString)
            return v.floatOrNull?.takeIf { it.isFinite() } ?: throw IllegalArgumentException("Invalid canvas number")
        }
        fun JsonObject.integer(key: String, fallback: Int): Int {
            val v = get(key) ?: return fallback
            require(v is JsonPrimitive && !v.isString)
            return v.intOrNull ?: throw IllegalArgumentException("Invalid canvas integer")
        }
        fun JsonObject.color(key: String, fallback: Long): Long {
            val v = get(key) ?: return fallback
            require(v is JsonPrimitive && !v.isString)
            return v.longOrNull?.takeIf { it in 0L..0xFFFFFFFFL } ?: throw IllegalArgumentException("Invalid canvas color")
        }
        require(root.integer("schema", 1) == 1 && root.integer("guide", 1) in 0..3)
        val w = root.number("width", 1000f); val h = root.number("height", 1000f)
        require(w in 100f..5000f && h in 100f..5000f); root.color("paper", 0xFFFAF5E8L)
        root["hiddenLayers"]?.let { layers ->
            require(layers is JsonArray && layers.size <= 3)
            require(layers.all { it is JsonPrimitive && !it.isString && it.intOrNull?.let { n -> n in 0..2 } == true })
        }
        var count = 0L
        root["strokes"]?.let { strokes ->
            require(strokes is JsonArray && strokes.size <= 10_000)
            strokes.forEach { s ->
                require(s is JsonObject)
                require(s.number("width", 14f) in 1f..100f && s.number("angle", 45f) in 0f..90f)
                require(s.integer("layer", 0) in 0..2 && s.integer("symmetry", 1) in setOf(1, 2, 4, 8))
                s.color("ink", 0xFF173F3BL)
                s["mirror"]?.let { require(it is JsonPrimitive && !it.isString && it.booleanOrNull != null) }
                val p = s["points"] ?: throw IllegalArgumentException("Missing canvas points")
                require(p is JsonArray); count += p.size; require(count <= 90_000)
                p.forEach { point ->
                    require(point is JsonObject && "x" in point && "y" in point)
                    require(point.number("x", 0f) in 0f..w && point.number("y", 0f) in 0f..h && point.number("pressure", 1f) in 0f..1f)
                }
            }
        }
        var nodes = 0
        fun visit(e: JsonElement, depth: Int) {
            require(depth <= 48 && ++nodes <= 500_000)
            when (e) {
                is JsonObject -> e.forEach { (k, v) -> require(k.length <= 100); visit(v, depth + 1) }
                is JsonArray -> e.forEach { visit(it, depth + 1) }
                is JsonPrimitive -> if (e != JsonNull && !e.isString) e.doubleOrNull?.let { require(it.isFinite() && kotlin.math.abs(it) <= 1e15) } else require(e.content.length <= 10_000)
            }
        }
        visit(root, 0)
    }
    private fun id(value: String) { require(value.length in 1..180 && value.none(Char::isISOControl)) }
    private fun time(value: Long) { require(value in 0..4_102_444_800_000) }
    private fun checkNesting(text: String) {
        var depth = 0; var quoted = false; var escaped = false
        text.forEach { c ->
            if (quoted) { if (escaped) escaped = false else if (c == '\\') escaped = true else if (c == '"') quoted = false }
            else when (c) {
                '"' -> quoted = true
                '[', '{' -> { depth++; require(depth <= 64) }
                ']', '}' -> { depth--; require(depth >= 0) }
            }
        }
        require(depth == 0 && !quoted)
    }
}
