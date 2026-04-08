package life.league.challenge.kotlin.presentation.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// ── Brand colours ─────────────────────────────────────────────────────────────
private val LeaguePurple = Color(0xFF6200EE)
private val LeaguePurpleLight = Color(0xFFBB86FC)
private val LeagueTeal = Color(0xFF03DAC6)

val LeagueTypography = Typography(
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
    ),
)

private val LightColorScheme = lightColorScheme(
    primary = LeaguePurple,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEEDCFF),
    onPrimaryContainer = Color(0xFF21005D),
    secondary = LeagueTeal,
    onSecondary = Color.Black,
    background = Color(0xFFFFFBFE),
    surface = Color(0xFFFFFBFE),
    onBackground = Color(0xFF1C1B1F),
    onSurface = Color(0xFF1C1B1F),
)

private val DarkColorScheme = darkColorScheme(
    primary = LeaguePurpleLight,
    onPrimary = Color(0xFF380094),
    primaryContainer = Color(0xFF4B00BB),
    onPrimaryContainer = Color(0xFFEEDCFF),
    secondary = LeagueTeal,
    onSecondary = Color(0xFF003733),
    background = Color(0xFF1C1B1F),
    surface = Color(0xFF1C1B1F),
    onBackground = Color(0xFFE6E1E5),
    onSurface = Color(0xFFE6E1E5),
)

/**
 * LeagueTheme — follows system dark/light setting by default.
 * Pass [forceDarkMode] true/false to override (e.g. from a user toggle).
 * Dynamic colour (Android 12+) is applied when available.
 */
@Composable
fun LeagueTheme(
    forceDarkMode: Boolean? = null,
    dynamicColor: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = forceDarkMode ?: systemDark

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) {
                dynamicDarkColorScheme(LocalContext.current)
            } else {
                dynamicLightColorScheme(LocalContext.current)
            }
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = LeagueTypography,
        content = content,
    )
}
