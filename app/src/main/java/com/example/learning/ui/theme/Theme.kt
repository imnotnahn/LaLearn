package com.example.learning.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.learning.R

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF28664A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB5EBD0),
    onPrimaryContainer = Color(0xFF042114),
    secondary = Color(0xFF4C6356),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCFE9D8),
    onSecondaryContainer = Color(0xFF0A2016),
    tertiary = Color(0xFF3E6373),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC2E8FA),
    onTertiaryContainer = Color(0xFF001F29),
    background = Color(0xFFF6F8F4),
    onBackground = Color(0xFF171D19),
    surface = Color(0xFFF6F8F4),
    onSurface = Color(0xFF171D19),
    surfaceVariant = Color(0xFFDCE5DD),
    onSurfaceVariant = Color(0xFF414943),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F3EE),
    surfaceContainer = Color(0xFFEAEFE8),
    surfaceContainerHigh = Color(0xFFE4EAE2),
    surfaceContainerHighest = Color(0xFFDEE5DC),
    outline = Color(0xFF717972),
    outlineVariant = Color(0xFFC0C9C1),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF93D5B4),
    onPrimary = Color(0xFF003823),
    primaryContainer = Color(0xFF0A4F35),
    onPrimaryContainer = Color(0xFFB5EBD0),
    secondary = Color(0xFFB3CCBC),
    onSecondary = Color(0xFF1F352A),
    secondaryContainer = Color(0xFF354B3F),
    onSecondaryContainer = Color(0xFFCFE9D8),
    tertiary = Color(0xFFA6CCE0),
    onTertiary = Color(0xFF093543),
    tertiaryContainer = Color(0xFF254B5B),
    onTertiaryContainer = Color(0xFFC2E8FA),
    background = Color(0xFF101511),
    onBackground = Color(0xFFE0E5DF),
    surface = Color(0xFF101511),
    onSurface = Color(0xFFE0E5DF),
    surfaceVariant = Color(0xFF414943),
    onSurfaceVariant = Color(0xFFC0C9C1),
    surfaceContainerLowest = Color(0xFF0B100C),
    surfaceContainerLow = Color(0xFF181D19),
    surfaceContainer = Color(0xFF1C211D),
    surfaceContainerHigh = Color(0xFF262C27),
    surfaceContainerHighest = Color(0xFF313732),
    outline = Color(0xFF8A938C),
    outlineVariant = Color(0xFF414943),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

@Immutable
data class ExtendedColors(
    val seal: Color,
    val sealContainer: Color,
    val langEn: Color,
    val langZh: Color,
    val langJa: Color,
    val correct: Color,
    val correctContainer: Color,
    val freeze: Color,
    val heatmapEmpty: Color,
    val heatmap1: Color,
    val heatmap2: Color,
    val heatmap3: Color,
    val heatmap4: Color,
)

private val LightExtendedColors = ExtendedColors(
    seal = Color(0xFFB23A2B),
    sealContainer = Color(0xFFFBEAE7),
    langEn = Color(0xFF355986),
    langZh = Color(0xFF9F3B2E),
    langJa = Color(0xFF28664A),
    correct = Color(0xFF1F6A42),
    correctContainer = Color(0xFFD5F2E1),
    freeze = Color(0xFF3E6373),
    heatmapEmpty = Color(0xFFE4EAE2),
    heatmap1 = Color(0xFFC3E4CF),
    heatmap2 = Color(0xFF89C9A5),
    heatmap3 = Color(0xFF4BA076),
    heatmap4 = Color(0xFF236446),
)

private val DarkExtendedColors = ExtendedColors(
    seal = Color(0xFFE88274),
    sealContainer = Color(0xFF471E19),
    langEn = Color(0xFFA2C2EC),
    langZh = Color(0xFFEDA195),
    langJa = Color(0xFF93D5B4),
    correct = Color(0xFF8AD8A8),
    correctContainer = Color(0xFF103F27),
    freeze = Color(0xFFA6CCE0),
    heatmapEmpty = Color(0xFF262C27),
    heatmap1 = Color(0xFF163A28),
    heatmap2 = Color(0xFF1F5B3D),
    heatmap3 = Color(0xFF33855C),
    heatmap4 = Color(0xFF6EC498),
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

val HeadwordFontFamily = FontFamily(
    Font(R.font.noto_serif, FontWeight.Normal),
    Font(R.font.noto_serif, FontWeight.Medium),
    Font(R.font.noto_serif, FontWeight.SemiBold),
)

private val AppTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = HeadwordFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 48.sp,
        lineHeight = 56.sp,
    ),
    displayMedium = TextStyle(
        fontFamily = HeadwordFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 38.sp,
        lineHeight = 46.sp,
    ),
    displaySmall = TextStyle(
        fontFamily = HeadwordFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 30.sp,
        lineHeight = 38.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = HeadwordFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 28.sp,
        lineHeight = 36.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 24.sp,
        lineHeight = 32.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
    ),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Composable
fun LearningTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (dark) DarkColorScheme else LightColorScheme
    val extended = if (dark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalExtendedColors provides extended) {
        MaterialTheme(
            colorScheme = colors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
