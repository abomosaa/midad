package com.example.midad.core

import java.text.Normalizer
import java.util.Locale

/** Completed counts describe today's practice attempts, not artistic achievement. */
data class DailyGoalProgress(val target: Int, val completed: Int) {
    init {
        require(target in PracticeInsights.allowedDailyGoals)
        require(completed in 0..target)
    }
    val remaining: Int get() = target - completed
    val isComplete: Boolean get() = completed >= target
}

object PracticeInsights {
    private val whitespace = Regex("\\s+")
    val allowedDailyGoals: Set<Int> = setOf(5, 10, 20)

    /** Corrupt/older preferences normalize to the same five-attempt default as app settings. */
    fun dailyGoal(target: Int, completed: Int): DailyGoalProgress {
        val normalizedTarget = target.takeIf { it in allowedDailyGoals } ?: 5
        return DailyGoalProgress(normalizedTarget, completed.coerceIn(0, normalizedTarget))
    }

    /** Normalize shape variants and vocalization while preserving the letter's integral dots. */
    fun normalizeSearchText(text: String): String {
        val compatible = Normalizer.normalize(text, Normalizer.Form.NFKC)
        val normalized = buildString {
            for (character in compatible) {
                val type = Character.getType(character)
                if (character == '\u0640' || type == Character.NON_SPACING_MARK.toInt() ||
                    type == Character.COMBINING_SPACING_MARK.toInt() || type == Character.ENCLOSING_MARK.toInt() ||
                    type == Character.FORMAT.toInt()) continue
                append(when (character) { 'أ', 'إ', 'آ', 'ٱ' -> 'ا'; else -> character })
            }
        }
        return normalized.lowercase(Locale.ROOT).trim().replace(whitespace, " ")
    }

    /** IDs are implementation details: callers pass a template and display only its localized label. */
    fun matchesGlyph(template: GlyphTemplate, query: String): Boolean {
        val needle = normalizeSearchText(query)
        if (needle.isEmpty()) return true
        if (normalizeSearchText(template.letter).contains(needle)) return true
        val parts = template.glyphId.split('.')
        val name = if (parts.getOrNull(1) in setOf("word", "drill")) parts.getOrNull(2) else parts.getOrNull(1)
        if (name == null) return false
        val keys = name.split('_') + name
        // A single Arabic character must match the actual letter, never an incidental alif in its name.
        if (needle.any { it in '\u0600'..'\u06ff' }) {
            return needle.length >= 3 && keys.any { key -> arabicNames[key].orEmpty().any { normalizeSearchText(it).startsWith(needle) } }
        }
        val aliases = keys.flatMap { romanNames[it] ?: listOf(it.replace('_', ' ')) }.map(::normalizeSearchText)
        // Exact known names such as ta/tah and ha/kha must remain distinct while typing a prefix is useful.
        return if (needle in exactRomanNames) needle in aliases else aliases.any { it.startsWith(needle) }
    }

    private val romanNames = mapOf(
        "alif" to listOf("alif", "alef", "aleph"), "ba" to listOf("ba", "baa", "beh"),
        "ta" to listOf("ta", "taa", "teh"), "tha" to listOf("tha", "thaa", "theh"),
        "jim" to listOf("jim", "jeem"), "ha" to listOf("ha", "haa", "hah"),
        "kha" to listOf("kha", "khaa", "khah"), "dal" to listOf("dal", "daal"),
        "dhal" to listOf("dhal", "dhaal", "thal"), "ra" to listOf("ra", "raa", "reh"),
        "zay" to listOf("zay", "zai", "zain", "zayn", "zeh"), "sin" to listOf("sin", "seen"),
        "shin" to listOf("shin", "sheen"), "sad" to listOf("sad", "saad"), "dad" to listOf("dad", "daad"),
        "tah" to listOf("tah"), "zah" to listOf("zah"), "ayn" to listOf("ayn", "ain", "'ayn", "ʿayn"),
        "ghayn" to listOf("ghayn", "ghain"), "fa" to listOf("fa", "faa", "feh"),
        "qaf" to listOf("qaf", "qaaf"), "kaf" to listOf("kaf", "kaaf"), "lam" to listOf("lam", "laam"),
        "mim" to listOf("mim", "meem"), "nun" to listOf("nun", "noon"), "heh" to listOf("heh"),
        "waw" to listOf("waw", "wow"), "ya" to listOf("ya", "yaa", "yeh"),
        "lam_alif" to listOf("lam alif", "lam-alif", "lamalif", "laam alif"),
        "nur" to listOf("nur", "noor"), "salam" to listOf("salam", "salaam"),
    )
    private val exactRomanNames = romanNames.values.flatten().map(::normalizeSearchText).toSet()
    private val arabicNames = mapOf(
        "alif" to listOf("ألف", "الف"), "ba" to listOf("باء"), "ta" to listOf("تاء"),
        "tha" to listOf("ثاء"), "jim" to listOf("جيم"), "ha" to listOf("حاء"),
        "kha" to listOf("خاء"), "dal" to listOf("دال"), "dhal" to listOf("ذال"),
        "ra" to listOf("راء"), "zay" to listOf("زاي", "زين"), "sin" to listOf("سين"),
        "shin" to listOf("شين"), "sad" to listOf("صاد"), "dad" to listOf("ضاد"),
        "tah" to listOf("طاء"), "zah" to listOf("ظاء"), "ayn" to listOf("عين"),
        "ghayn" to listOf("غين"), "fa" to listOf("فاء"), "qaf" to listOf("قاف"),
        "kaf" to listOf("كاف"), "lam" to listOf("لام"), "mim" to listOf("ميم"),
        "nun" to listOf("نون"), "heh" to listOf("هاء"), "waw" to listOf("واو"),
        "ya" to listOf("ياء"), "lam_alif" to listOf("لام ألف", "لام الف"),
        "dot" to listOf("نقطة"), "horizontal" to listOf("أفقي"), "vertical" to listOf("عمودي"),
        "diagonal" to listOf("مائل"), "circle" to listOf("دائرة"), "corner" to listOf("زاوية"), "zigzag" to listOf("متعرج"),
    )
}
