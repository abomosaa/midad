package com.example.midad.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.example.midad.R

private val LightColors = lightColorScheme(
    primary = Color(0xFF205D51), onPrimary = Color.White,
    primaryContainer = Color(0xFFD5E9DA), onPrimaryContainer = Color(0xFF0D3028),
    secondary = Color(0xFF765525),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0DFB8),
    onSecondaryContainer = Color(0xFF3F2C0F),
    tertiary = Color(0xFF676540),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEEE8C4),
    onTertiaryContainer = Color(0xFF292B13), background = Color(0xFFFBF7EE), onBackground = Color(0xFF252C28),
    surface = Color(0xFFFBF7EE), onSurface = Color(0xFF252C28),
    surfaceVariant = Color(0xFFEAE5D9), onSurfaceVariant = Color(0xFF4D554E),
    surfaceTint = Color(0xFF205D51),
    surfaceDim = Color(0xFFE4DED2),
    surfaceBright = Color(0xFFFBF7EE),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F1E7),
    surfaceContainer = Color(0xFFF1ECE2),
    surfaceContainerHigh = Color(0xFFEBE5D9),
    surfaceContainerHighest = Color(0xFFE5DFD2),
    inverseSurface = Color(0xFF2B332C),
    inverseOnSurface = Color(0xFFF7F4EB),
    inversePrimary = Color(0xFF9DD4BC),
    outlineVariant = Color(0xFFC4CCBF),
    outline = Color(0xFF737B70), error = Color(0xFFB3261E),
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DD4BC), onPrimary = Color(0xFF00382B),
    primaryContainer = Color(0xFF1F5344), onPrimaryContainer = Color(0xFFC9EAD8),
    secondary = Color(0xFFE3C184),
    onSecondary = Color(0xFF3E2D10),
    secondaryContainer = Color(0xFF554322),
    onSecondaryContainer = Color(0xFFF3DFBA),
    tertiary = Color(0xFFB9C395),
    onTertiary = Color(0xFF273013),
    tertiaryContainer = Color(0xFF3D4727),
    onTertiaryContainer = Color(0xFFDEEABD), background = Color(0xFF171D19), onBackground = Color(0xFFE8E4DA),
    surface = Color(0xFF171D19), onSurface = Color(0xFFE8E4DA),
    surfaceVariant = Color(0xFF394139), onSurfaceVariant = Color(0xFFC6CCC0), surfaceTint = Color(0xFF9DD4BC),
    surfaceDim = Color(0xFF171D19),
    surfaceBright = Color(0xFF3C443D),
    surfaceContainerLowest = Color(0xFF101610),
    surfaceContainerLow = Color(0xFF1B221C),
    surfaceContainer = Color(0xFF202820),
    surfaceContainerHigh = Color(0xFF2B342C),
    surfaceContainerHighest = Color(0xFF364038),
    inverseSurface = Color(0xFFE8E4DA),
    inverseOnSurface = Color(0xFF252C28),
    inversePrimary = Color(0xFF205D51),
    outlineVariant = Color(0xFF444E43),
    outline = Color(0xFF929B8E),
)
private val BodyFont = FontFamily(Font(R.font.ibm_plex_arabic))
private val HeadingFont = FontFamily(Font(R.font.reem_kufi))
private val MidadTypography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.copy(fontFamily = HeadingFont),
        displayMedium = base.displayMedium.copy(fontFamily = HeadingFont),
        displaySmall = base.displaySmall.copy(fontFamily = HeadingFont),
        headlineLarge = base.headlineLarge.copy(fontFamily = HeadingFont),
        headlineMedium = base.headlineMedium.copy(fontFamily = HeadingFont),
        headlineSmall = base.headlineSmall.copy(fontFamily = HeadingFont),
        titleLarge = base.titleLarge.copy(fontFamily = BodyFont),
        titleMedium = base.titleMedium.copy(fontFamily = BodyFont),
        titleSmall = base.titleSmall.copy(fontFamily = BodyFont),
        bodyLarge = base.bodyLarge.copy(fontFamily = BodyFont),
        bodyMedium = base.bodyMedium.copy(fontFamily = BodyFont),
        bodySmall = base.bodySmall.copy(fontFamily = BodyFont),
        labelLarge = base.labelLarge.copy(fontFamily = BodyFont),
        labelMedium = base.labelMedium.copy(fontFamily = BodyFont),
        labelSmall = base.labelSmall.copy(fontFamily = BodyFont),
    )
}
@Composable
fun MidadTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, typography = MidadTypography, content = content)
}
