package com.example.midad.data

import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsCompatibilityTest {
    @Test fun legacyBackupDefaultsProfilesToItsOwnNoiseAndKeepsSchemaOne() {
        val backup = BackupValidator.decode("""{"schema":1,"settings":{"language":"en","noiseFactor":1.2}}""")
        assertEquals(1, backup.schema)
        assertEquals(1.2f, backup.settings.noiseFactor, 0f)
        assertEquals(1.2f, backup.settings.fingerNoiseFactor, 0f)
        assertEquals(1.2f, backup.settings.stylusNoiseFactor, 0f)
        assertEquals(5, backup.settings.dailyGoal)
        assertEquals(.24f, backup.settings.guideOpacity, 0f)
        assertTrue(backup.settings.lessonGridEnabled)
        assertTrue(backup.settings.favoriteGlyphIds.isEmpty())
    }
    @Test fun newSettingsRoundTripAllPersonalizationAndIndependentProfiles() {
        val settings = AppSettings(dailyGoal = 20, favoriteGlyphIds = setOf("kufic.alif.isolated", "ruqah.ba.final"),
            guideOpacity = .6f, lessonGridEnabled = false, fingerNoiseFactor = 1.3f, stylusNoiseFactor = .8f)
        val restored = BackupValidator.decode(MidadJson.encodeToString(BackupData(settings = settings))).settings
        assertEquals(settings, restored)
        assertFalse(restored.lessonGridEnabled)
    }
    @Test fun invalidNewFieldsAreRejectedBeforeRestore() {
        listOf("\"dailyGoal\":0", "\"dailyGoal\":6", "\"dailyGoal\":21", "\"guideOpacity\":0.09", "\"guideOpacity\":0.61",
            "\"fingerNoiseFactor\":0.79", "\"stylusNoiseFactor\":1.41", "\"favoriteGlyphIds\":[\"../private\"]",
            "\"favoriteGlyphIds\":[\"\"]", "\"favoriteGlyphIds\":[\"bad id\"]").forEach { field ->
            expectInvalid { BackupValidator.decode("{\"schema\":1,\"settings\":{$field}}") }
        }
        expectInvalid { SettingsValidation.validate(AppSettings(guideOpacity = Float.NaN)) }
        expectInvalid { SettingsValidation.validate(AppSettings(fingerNoiseFactor = Float.POSITIVE_INFINITY)) }
        expectInvalid { SettingsValidation.validate(AppSettings(stylusNoiseFactor = Float.NaN)) }
        expectInvalid { SettingsValidation.validate(AppSettings(favoriteGlyphIds = setOf("a".repeat(181)))) }
        expectInvalid { SettingsValidation.validate(AppSettings(favoriteGlyphIds = (0..SettingsValidation.MAX_FAVORITES).map { "kufic.test.$it" }.toSet())) }
    }
    @Test fun optionalNewProfileDefaultsIndependentlyToLegacyNoise() {
        val settings = BackupValidator.decode("""{"settings":{"noiseFactor":1.2,"fingerNoiseFactor":1.4}}""").settings
        assertEquals(1.4f, settings.fingerNoiseFactor, 0f)
        assertEquals(1.2f, settings.stylusNoiseFactor, 0f)
        listOf(5, 10, 20).forEach { SettingsValidation.validate(AppSettings(dailyGoal = it)) }
        SettingsValidation.validate(AppSettings(guideOpacity = .1f, fingerNoiseFactor = .8f, stylusNoiseFactor = 1.4f))
    }
    private fun expectInvalid(block: () -> Unit) {
        var rejected = false
        try { block() } catch (_: IllegalArgumentException) { rejected = true }
        assertTrue("Invalid settings must be rejected", rejected)
    }
}
