package com.example.midad

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.midad.data.*
import com.example.midad.ui.shell.MidadApp
import com.example.midad.ui.theme.MidadTheme
import java.util.Locale
import org.koin.android.ext.android.get

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val db = get<MidadDatabase>()
        val store = get<SettingsStore>()
        setContent {
            val vm: MidadViewModel =
                viewModel(
                    factory =
                        object : ViewModelProvider.Factory {
                            @Suppress("UNCHECKED_CAST")
                            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                MidadViewModel(application, db, store) as T
                        },
                )
            val settings by vm.settings.collectAsStateWithLifecycle()
            val base = LocalContext.current
            val config = LocalConfiguration.current
            val localized =
                remember(base, config, settings.language) {
                    base.createConfigurationContext(
                        Configuration(config).apply {
                            setLocale(Locale.forLanguageTag(settings.language))
                        },
                    )
                }
            val dark =
                when (settings.theme) {
                    "dark" -> true
                    "light" -> false
                    else -> isSystemInDarkTheme()
                }
            SideEffect {
                WindowInsetsControllerCompat(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides this@MainActivity,
                LocalOnBackPressedDispatcherOwner provides this@MainActivity,
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration,
                LocalLayoutDirection provides
                    if (settings.language == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                MidadTheme(darkTheme = dark) { MidadApp(vm) }
            }
        }
    }
}
