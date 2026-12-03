package com.example.midad.ui.shell

import android.app.Application
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.midad.MidadViewModel
import com.example.midad.R
import com.example.midad.core.GlyphTemplate
import com.example.midad.data.AppSettings
import com.example.midad.data.MidadDatabase
import com.example.midad.data.SettingsStore
import com.example.midad.ui.theme.MidadTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.util.Locale

/** Content stays suspended; onboarding must not depend on its loading time. */
@RunWith(AndroidJUnit4::class)
class OnboardingLoadingRegressionTest {
    @get:Rule val compose = createEmptyComposeRule()
    @Test fun onboardingIsUsableWhileTheRealViewModelWaitsForItsContentLoader() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val app = context.applicationContext as Application
        val store: SettingsStore = GlobalContext.get().get()
        runBlocking { store.update(AppSettings(language = "ar", onboardingDone = false, motionEffects = false, hapticsEnabled = false)) }
        val db = Room.inMemoryDatabaseBuilder(context, MidadDatabase::class.java).build()
        val deferred = CompletableDeferred<List<GlyphTemplate>>()
        var activity: ActivityScenario<ComponentActivity>? = null
        lateinit var model: MidadViewModel
        val localized = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag("ar")) })
        try {
            activity = ActivityScenario.launch(ComponentActivity::class.java)
            activity.onActivity { host ->
                model = ViewModelProvider(host, object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T = MidadViewModel(app, db, store, contentLoader = { deferred.await() }) as T
                })[MidadViewModel::class.java]
                host.setContent {
                    CompositionLocalProvider(LocalContext provides localized, LocalConfiguration provides localized.resources.configuration,
                        LocalLayoutDirection provides LayoutDirection.Rtl) {
                        MidadTheme { MidadApp(model) }
                    }
                }
            }
            runBlocking { withTimeout(10_000) { model.settingsReady.first { it } } }
            compose.waitForIdle()
            assertFalse(deferred.isCompleted); assertTrue(model.content.value.loading)
            compose.onNodeWithText(localized.getString(R.string.shell_welcome)).assertIsDisplayed()
            compose.onNodeWithText(localized.getString(R.string.start_learning)).performScrollTo().performClick()
            compose.onNodeWithText(localized.getString(R.string.shell_choose_script)).assertIsDisplayed()
            assertTrue(model.content.value.loading); assertFalse(deferred.isCompleted)
        } finally {
            // Destroying the activity clears its ViewModelStore before closing the database.
            activity?.close(); deferred.cancel(); db.close()
        }
    }
}
