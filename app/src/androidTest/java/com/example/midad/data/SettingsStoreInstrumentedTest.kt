package com.example.midad.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsStoreInstrumentedTest {
    @Test fun concurrentTransformsKeepEveryFavoriteAndUnrelatedPreference() = runBlocking {
        val store = SettingsStore(InstrumentationRegistry.getInstrumentation().targetContext)
        val original = store.settings.first()
        try {
            store.update(AppSettings())
            coroutineScope {
                repeat(80) { index -> launch(Dispatchers.Default) {
                    store.transform { current -> current.copy(favoriteGlyphIds = current.favoriteGlyphIds + "kufic.test.$index") }
                } }
                launch(Dispatchers.Default) { store.transform { it.copy(language = "en", dailyGoal = 20) } }
                launch(Dispatchers.Default) { store.transform { it.copy(guideOpacity = .5f, lessonGridEnabled = false) } }
                launch(Dispatchers.Default) { store.transform { it.copy(fingerNoiseFactor = 1.3f, stylusNoiseFactor = .9f) } }
            }
            val settings = store.settings.first()
            assertEquals((0 until 80).map { "kufic.test.$it" }.toSet(), settings.favoriteGlyphIds)
            assertEquals("en", settings.language); assertEquals(20, settings.dailyGoal)
            assertEquals(.5f, settings.guideOpacity, 0f); assertFalse(settings.lessonGridEnabled)
            assertEquals(1.3f, settings.fingerNoiseFactor, 0f); assertEquals(.9f, settings.stylusNoiseFactor, 0f)
        } finally { store.update(original) }
    }
    @Test fun rejectedTransformDoesNotPartiallyCommitOtherChanges() = runBlocking {
        val store = SettingsStore(InstrumentationRegistry.getInstrumentation().targetContext)
        val original = store.settings.first()
        try {
            store.update(AppSettings(language = "en", favoriteGlyphIds = setOf("kufic.alif.isolated")))
            val before = store.settings.first()
            var rejected = false
            try { store.transform { it.copy(language = "ar", favoriteGlyphIds = emptySet(), dailyGoal = 19) } }
            catch (_: IllegalArgumentException) { rejected = true }
            assertTrue(rejected); assertEquals(before, store.settings.first())
        } finally { store.update(original) }
    }
}
