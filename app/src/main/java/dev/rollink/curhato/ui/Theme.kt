package dev.rollink.curhato.ui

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

@Immutable
data class CurhatoPalette(
    val obsidian: Color,
    val obsidian2: Color,
    val obsidian3: Color,
    val mist: Color,
    val mistDim: Color,
    val mistFaint: Color,
    val glass: Color,
    val glassStrong: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val teal: Color,
    val violet: Color,
    val rose: Color,
    val amber: Color,
    val blue: Color,
    val green: Color,
    val onAccent: Color,
    val isDark: Boolean,
)

val DarkPalette = CurhatoPalette(
    obsidian = Color(0xFF0E1422),
    obsidian2 = Color(0xFF151D2E),
    obsidian3 = Color(0xFF1B2538),
    mist = Color(0xFFF0F4FC),
    mistDim = Color(0xFFC3CCDC),
    mistFaint = Color(0xFF9AA8C0),
    glass = Color(0x14FFFFFF),
    glassStrong = Color(0x1FFFFFFF),
    hairline = Color(0x26FFFFFF),
    hairlineStrong = Color(0x3AFFFFFF),
    teal = Color(0xFF5EEAD4),
    violet = Color(0xFFA78BFA),
    rose = Color(0xFFFB7185),
    amber = Color(0xFFFBBF24),
    blue = Color(0xFF60A5FA),
    green = Color(0xFF34D399),
    onAccent = Color(0xFF071018),
    isDark = true,
)

val LightPalette = CurhatoPalette(
    obsidian = Color(0xFFF7F9FD),
    obsidian2 = Color(0xFFFFFFFF),
    obsidian3 = Color(0xFFEDF1F8),
    mist = Color(0xFF111827),
    mistDim = Color(0xFF374151),
    mistFaint = Color(0xFF5B6475),
    glass = Color(0xFFFFFFFF),
    glassStrong = Color(0xFFEEF2F9),
    hairline = Color(0x24111827),
    hairlineStrong = Color(0x3D111827),
    teal = Color(0xFF0F766E),
    violet = Color(0xFF6D28D9),
    rose = Color(0xFFBE123C),
    amber = Color(0xFFB45309),
    blue = Color(0xFF1D4ED8),
    green = Color(0xFF047857),
    onAccent = Color(0xFFFFFFFF),
    isDark = false,
)

val LocalCurhatoPalette = staticCompositionLocalOf { DarkPalette }

val Obsidian: Color
    @Composable get() = LocalCurhatoPalette.current.obsidian
val Obsidian2: Color
    @Composable get() = LocalCurhatoPalette.current.obsidian2
val Obsidian3: Color
    @Composable get() = LocalCurhatoPalette.current.obsidian3
val Mist: Color
    @Composable get() = LocalCurhatoPalette.current.mist
val MistDim: Color
    @Composable get() = LocalCurhatoPalette.current.mistDim
val MistFaint: Color
    @Composable get() = LocalCurhatoPalette.current.mistFaint
val Glass: Color
    @Composable get() = LocalCurhatoPalette.current.glass
val GlassStrong: Color
    @Composable get() = LocalCurhatoPalette.current.glassStrong
val Hairline: Color
    @Composable get() = LocalCurhatoPalette.current.hairline
val HairlineStrong: Color
    @Composable get() = LocalCurhatoPalette.current.hairlineStrong
val AuroraTeal: Color
    @Composable get() = LocalCurhatoPalette.current.teal
val AuroraViolet: Color
    @Composable get() = LocalCurhatoPalette.current.violet
val AuroraRose: Color
    @Composable get() = LocalCurhatoPalette.current.rose
val AuroraAmber: Color
    @Composable get() = LocalCurhatoPalette.current.amber
val AuroraBlue: Color
    @Composable get() = LocalCurhatoPalette.current.blue
val AuroraGreen: Color
    @Composable get() = LocalCurhatoPalette.current.green
val OnAccent: Color
    @Composable get() = LocalCurhatoPalette.current.onAccent

object TypeScale {
    const val LABEL = 11.0
    const val BODY_SMALL = 12.5
    const val BODY = 14.0
    const val CODE = 12.0
    const val TITLE = 18.0
}

val DisplayFamily = FontFamily.Serif
val BodyFamily = FontFamily.SansSerif
val MonoFamily = FontFamily.Monospace

@Composable
fun statusColor(status: String?): Color = when (status?.uppercase()) {
    "RUNNING" -> AuroraTeal
    "STARTING", "WAITING_FOR_CONFIRMATION" -> AuroraViolet
    "PAUSED", "WAITING_FOR_SANDBOX" -> AuroraAmber
    "ERROR", "STUCK", "MISSING" -> AuroraRose
    "FINISHED" -> AuroraGreen
    else -> MistFaint
}

private val darkColors = darkColorScheme(
    primary = DarkPalette.teal,
    onPrimary = DarkPalette.onAccent,
    primaryContainer = DarkPalette.teal.copy(alpha = 0.16f),
    onPrimaryContainer = DarkPalette.teal,
    secondary = DarkPalette.violet,
    onSecondary = DarkPalette.onAccent,
    secondaryContainer = DarkPalette.violet.copy(alpha = 0.16f),
    onSecondaryContainer = DarkPalette.violet,
    tertiary = DarkPalette.blue,
    background = DarkPalette.obsidian,
    onBackground = DarkPalette.mist,
    surface = DarkPalette.obsidian2,
    onSurface = DarkPalette.mist,
    surfaceVariant = DarkPalette.obsidian3,
    onSurfaceVariant = DarkPalette.mistDim,
    outline = DarkPalette.hairlineStrong,
    outlineVariant = DarkPalette.hairline,
    error = DarkPalette.rose,
    onError = DarkPalette.onAccent,
)

private val lightColors = lightColorScheme(
    primary = LightPalette.teal,
    onPrimary = LightPalette.onAccent,
    primaryContainer = LightPalette.teal.copy(alpha = 0.12f),
    onPrimaryContainer = LightPalette.teal,
    secondary = LightPalette.violet,
    onSecondary = LightPalette.onAccent,
    secondaryContainer = LightPalette.violet.copy(alpha = 0.12f),
    onSecondaryContainer = LightPalette.violet,
    tertiary = LightPalette.blue,
    background = LightPalette.obsidian,
    onBackground = LightPalette.mist,
    surface = LightPalette.obsidian2,
    onSurface = LightPalette.mist,
    surfaceVariant = LightPalette.obsidian3,
    onSurfaceVariant = LightPalette.mistDim,
    outline = LightPalette.hairlineStrong,
    outlineVariant = LightPalette.hairline,
    error = LightPalette.rose,
    onError = LightPalette.onAccent,
)

val CurhatoTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 48.sp,
        lineHeight = 50.sp,
        letterSpacing = (-0.8).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 38.sp,
        lineHeight = 42.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 30.sp,
        lineHeight = 34.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 26.sp,
        lineHeight = 30.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyFamily,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFamily,
        fontSize = TypeScale.BODY.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = BodyFamily,
        fontSize = TypeScale.BODY_SMALL.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.5.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        letterSpacing = 1.8.sp,
    ),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CurhatoTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = if (dark) DarkPalette else LightPalette
    CompositionLocalProvider(LocalCurhatoPalette provides palette) {
        MaterialTheme(
            colorScheme = if (dark) darkColors else lightColors,
            typography = CurhatoTypography,
            shapes = shapes,
            content = content,
        )
    }
}
