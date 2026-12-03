package com.example.midad.data

import com.example.midad.core.Metrics
import com.example.midad.core.Pt
import com.example.midad.core.Stroke
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupValidatorTest {
    private val metrics = Metrics(1f, 1f, 1f, 1f, 1f, 1f)
    private fun attempt() = AttemptEntity("attempt-1", "kufic.alif.isolated", "FREE", .9f,
        MidadJson.encodeToString(metrics), MidadJson.encodeToString(listOf(Stroke(listOf(Pt(1f, 2f, 1))))), 1_790_000_000_000)
    @Test fun validBackupRoundTripsAllUserData() {
        val b = BackupData(settings = AppSettings(language = "en", noiseFactor = 1.2f),
            progress = listOf(GlyphProgressEntity("kufic.alif.isolated", "kufic", .9f, 3, 2, true, 2,
                1_790_000_000_000, 1_790_086_400_000, "[20000,20001]")), attempts = listOf(attempt()),
            lawhas = listOf(LawhaEntity("lawha-1", "My paper", "free", "{\"strokes\":[]}", "", 0, 0)),
            practiceDays = listOf(PracticeDayEntity(20000)))
        assertEquals(b, BackupValidator.decode(MidadJson.encodeToString(b)))
    }
    @Test fun rejectsFutureSchemaBeforeMutation() { invalid { BackupValidator.decode("{\"schema\":2}") } }
    @Test fun rejectsDuplicateIdsInsteadOfOverwritingData() {
        invalid { BackupValidator.decode(MidadJson.encodeToString(BackupData(attempts = listOf(attempt(), attempt())))) }
    }
    @Test fun rejectsUntrustedThumbnailPaths() {
        val l = LawhaEntity("id", "title", "free", "{}", "/data/user/0/private", 0, 0)
        invalid { BackupValidator.decode(MidadJson.encodeToString(BackupData(lawhas = listOf(l)))) }
    }
    @Test fun rejectsBadScoreAndGeometryAndInvalidSettings() {
        invalid { BackupValidator.decode(MidadJson.encodeToString(BackupData(attempts = listOf(attempt().copy(total = 1.2f))))) }
        val bad = MidadJson.encodeToString(listOf(Stroke(listOf(Pt(2_000_000f, 2f)))))
        invalid { BackupValidator.decode(MidadJson.encodeToString(BackupData(attempts = listOf(attempt().copy(strokesJson = bad))))) }
        invalid { BackupValidator.decode(MidadJson.encodeToString(BackupData(settings = AppSettings(language = "other")))) }
    }
    @Test fun rejectsDeepJsonButAllowsBracesInsideStrings() {
        invalid { BackupValidator.validateCanvas("{\"x\":" + "[".repeat(100) + "0" + "]".repeat(100) + "}") }
        BackupValidator.validateCanvas("{\"title\":\"[[{quote\\\"}]]\",\"strokes\":[]}")
    }
    @Test fun rejectsScoresWithOutOfRangeMetrics() {
        val a = attempt().copy(metricsJson = MidadJson.encodeToString(metrics.copy(direction = -.1f)))
        invalid { BackupValidator.decode(MidadJson.encodeToString(BackupData(attempts = listOf(a)))) }
    }
    @Test fun rejectsCanvasValuesThatStudioCannotOpen() {
        listOf("\"angle\":-1", "\"angle\":91", "\"angle\":3600", "\"ink\":-1", "\"ink\":4294967296", "\"ink\":1.5",
            "\"layer\":1.0", "\"layer\":3", "\"symmetry\":3", "\"mirror\":1", "\"mirror\":\"true\"").forEach { field ->
            invalid { BackupValidator.validateCanvas("{\"strokes\":[{$field,\"points\":[]}]}") }
        }
        listOf("\"x\":-1,\"y\":0", "\"x\":1001,\"y\":0", "\"x\":0,\"y\":1001", "\"x\":0,\"y\":-1",
            "\"x\":0,\"y\":0,\"pressure\":1.1", "\"x\":0,\"y\":0,\"pressure\":-0.1", "\"x\":\"1\",\"y\":0").forEach { fields ->
            invalid { BackupValidator.validateCanvas("{\"strokes\":[{\"points\":[{$fields}]}]}") }
        }
        listOf("\"paper\":-1", "\"paper\":4294967296", "\"paper\":0.1", "\"schema\":1.0", "\"guide\":1.0", "\"width\":99", "\"height\":5001").forEach { field ->
            invalid { BackupValidator.validateCanvas("{$field,\"strokes\":[]}") }
        }
    }
    @Test fun rejectsCorruptCanvasThroughWholeBackupImport() {
        val l = LawhaEntity("id", "title", "free", "{\"strokes\":[{\"points\":[{\"x\":0,\"y\":0,\"pressure\":4}]}]}", "", 0, 0)
        invalid { BackupValidator.decode(MidadJson.encodeToString(BackupData(lawhas = listOf(l)))) }
    }
    @Test fun acceptsStudioBoundaryValuesAndEmptyStrokes() {
        BackupValidator.validateCanvas("{\"width\":100,\"height\":5000,\"paper\":4294967295,\"guide\":3," +
            "\"hiddenLayers\":[0,1,2],\"strokes\":[{\"ink\":0,\"width\":1,\"angle\":0,\"layer\":2," +
            "\"symmetry\":8,\"mirror\":true,\"points\":[{\"x\":100,\"y\":5000,\"pressure\":0}]}]}")
        BackupValidator.validateCanvas("{\"strokes\":[{\"width\":100,\"angle\":90,\"points\":[]}]}")
    }
    private fun invalid(block: () -> Unit) {
        var failed = false
        try { block() } catch (_: IllegalArgumentException) { failed = true }
        assertTrue("Invalid backup must be rejected", failed)
    }
}
