package dev.rollink.curhato.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Obsidian = Color(0xFF05060A)
val Obsidian2 = Color(0xFF080A12)
val Obsidian3 = Color(0xFF0C0F1A)
val Mist = Color(0xFFE8ECF8)
val MistDim = Color(0xFFA9B2C9)
val MistFaint = Color(0xFF6B7590)
val AuroraTeal = Color(0xFF5EEAD4)
val AuroraViolet = Color(0xFFA78BFA)
val AuroraRose = Color(0xFFFB7185)
val AuroraAmber = Color(0xFFFBBF24)
val AuroraBlue = Color(0xFF60A5FA)
val AuroraGreen = Color(0xFF34D399)
val Glass = Color(0x0AFFFFFF)
val GlassStrong = Color(0x12FFFFFF)
val Hairline = Color(0x1AFFFFFF)
val HairlineStrong = Color(0x2EFFFFFF)

val DisplayFamily = FontFamily.Serif
val BodyFamily = FontFamily.SansSerif
val MonoFamily = FontFamily.Monospace

fun statusColor(status: String?): Color = when (status?.uppercase()) {
    "RUNNING" -> AuroraTeal
    "STARTING", "WAITING_FOR_CONFIRMATION" -> AuroraViolet
    "PAUSED", "WAITING_FOR_SANDBOX" -> AuroraAmber
    "ERROR", "STUCK", "MISSING" -> AuroraRose
    "FINISHED" -> AuroraGreen
    else -> MistFaint
}

private val colors = darkColorScheme(
    primary = AuroraTeal,
    onPrimary = Obsidian,
    primaryContainer = AuroraTeal.copy(alpha = 0.16f),
    onPrimaryContainer = AuroraTeal,
    secondary = AuroraViolet,
    onSecondary = Obsidian,
    secondaryContainer = AuroraViolet.copy(alpha = 0.16f),
    onSecondaryContainer = AuroraViolet,
    tertiary = AuroraBlue,
    background = Obsidian,
    onBackground = Mist,
    surface = Obsidian2,
    onSurface = Mist,
    surfaceVariant = Obsidian3,
    onSurfaceVariant = MistDim,
    outline = HairlineStrong,
    outlineVariant = Hairline,
    error = AuroraRose,
    onError = Obsidian,
)

private val typography = Typography(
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
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyFamily,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFamily,
        fontSize = 13.5.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = BodyFamily,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.5.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 9.5.sp,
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
fun CurhatoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = colors,
        typography = typography,
        shapes = shapes,
        content = content,
    )
}
