package com.biofield.investplanner.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.biofield.investplanner.data.prefs.Settings
import com.biofield.investplanner.data.prefs.ThemeMode

// Restrained two-hue palette: one brand hue (deep green) and one accent reserved for positive progress (teal).
private val Brand = Color(0xFF1F5E4A)
private val BrandDark = Color(0xFF8FD3B8)
private val Accent = Color(0xFF006A6A)
private val AccentDark = Color(0xFF4FD8D8)

private val LightScheme: ColorScheme = lightColorScheme(
    primary = Brand, onPrimary = Color.White,
    primaryContainer = Color(0xFFB4EFD3), onPrimaryContainer = Color(0xFF002114),
    secondary = Accent, onSecondary = Color.White,
    secondaryContainer = Color(0xFF9CF1F0), onSecondaryContainer = Color(0xFF002020),
    tertiary = Color(0xFF5C5F7A), tertiaryContainer = Color(0xFFE1E0FF),
    background = Color(0xFFF7FAF7), onBackground = Color(0xFF181D1A),
    surface = Color(0xFFF7FAF7), onSurface = Color(0xFF181D1A),
    surfaceVariant = Color(0xFFDCE5DE), onSurfaceVariant = Color(0xFF404944),
    outline = Color(0xFF707974),
    error = Color(0xFF8C1D18),
)

private val DarkScheme: ColorScheme = darkColorScheme(
    primary = BrandDark, onPrimary = Color(0xFF003825),
    primaryContainer = Color(0xFF005138), onPrimaryContainer = Color(0xFFB4EFD3),
    secondary = AccentDark, onSecondary = Color(0xFF003737),
    secondaryContainer = Color(0xFF004F4F), onSecondaryContainer = Color(0xFF9CF1F0),
    tertiary = Color(0xFFC4C3E6), tertiaryContainer = Color(0xFF444761),
    background = Color(0xFF101412), onBackground = Color(0xFFDFE4DF),
    surface = Color(0xFF101412), onSurface = Color(0xFFDFE4DF),
    surfaceVariant = Color(0xFF404944), onSurfaceVariant = Color(0xFFBFC9C2),
    outline = Color(0xFF8A938D),
)

/** Noto-friendly type scale: ≥15sp body and ≥1.5 line height so Devanagari renders comfortably at 200% scaling. */
val AppTypography = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, lineHeight = 42.sp, fontWeight = FontWeight.SemiBold),
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 17.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 24.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
)

/** App-wide formatting/state the whole tree needs without prop drilling. */
data class LocalFormatPrefs(val indianGrouping: Boolean = true, val hideBalances: Boolean = false, val language: String = "en")
val LocalFormat = staticCompositionLocalOf { LocalFormatPrefs() }

@Composable
fun NiveshTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val scheme = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        dark -> DarkScheme
        else -> LightScheme
    }
    CompositionLocalProvider(LocalFormat provides LocalFormatPrefs(settings.indianGrouping, settings.hideBalances, settings.language)) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
    }
}
