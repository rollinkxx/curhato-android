package dev.rollink.curhato.ui

import android.animation.ValueAnimator
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.Role

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        scale == 0f || !ValueAnimator.areAnimatorsEnabled()
    }
}

@Composable
fun AuroraBackground(modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    val transition = rememberInfiniteTransition(label = "aurora")
    val animatedDrift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(26_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "drift",
    )
    val drift = if (reduced) 0f else animatedDrift
    val teal = AuroraTeal
    val violet = AuroraViolet
    val rose = AuroraRose
    val blue = AuroraBlue
    val grid = Mist.copy(alpha = 0.03f)
    val tint = if (LocalCurhatoPalette.current.isDark) 1f else 0.45f
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        fun blob(cx: Float, cy: Float, radius: Float, color: Color) {
            val center = Offset(cx, cy)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color, Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }
        blob(w * (0.78f + 0.05f * drift), h * 0.02f, w * 0.95f, teal.copy(alpha = 0.16f * tint))
        blob(w * (0.10f - 0.04f * drift), h * 0.35f, w * 0.85f, violet.copy(alpha = 0.14f * tint))
        blob(w * (0.62f + 0.03f * drift), h * 0.92f, w * 0.80f, rose.copy(alpha = 0.07f * tint))
        blob(w * 0.30f, h * 1.02f, w * 0.55f, blue.copy(alpha = 0.06f * tint))

        val step = 44.dp.toPx()
        var x = 0f
        while (x < w) {
            drawLine(grid, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
            x += step
        }
        var y = 0f
        while (y < h) {
            drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            y += step
        }
    }
}

/** Light theme only: a 1.5dp shadow read as flat on a white background. */
@Composable
fun Modifier.cardElevation(shape: androidx.compose.ui.graphics.Shape, elevation: Dp = 4.dp): Modifier {
    val dark = LocalCurhatoPalette.current.isDark
    return if (dark) {
        this
    } else {
        shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.06f),
            spotColor = Color.Black.copy(alpha = 0.12f),
        )
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.large,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = LocalCurhatoPalette.current.isDark
    Column(
        modifier
            .cardElevation(shape)
            .clip(shape)
            .background(Glass)
            .border(1.dp, Hairline, shape)
            .padding(padding),
        content = content,
    )
}

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .height(50.dp)
            .alpha(if (enabled && !loading) 1f else 0.45f)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(AuroraTeal, AuroraViolet)))
            .clickable(role = Role.Button, enabled = enabled && !loading, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = OnAccent,
                    strokeWidth = 2.dp,
                )
            } else if (icon != null) {
                Icon(icon, contentDescription = null, tint = OnAccent, modifier = Modifier.size(18.dp))
            }
            if (loading || icon != null) Spacer(Modifier.width(8.dp))
            Text(
                text,
                color = OnAccent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun AuroraIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MistDim,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = if (enabled) tint else tint.copy(alpha = 0.35f), modifier = Modifier.size(20.dp))
    }
}

@Composable
fun StatusDot(status: String?, size: Dp = 8.dp) {
    val color = statusColor(status)
    val running = status?.uppercase() in setOf("RUNNING", "STARTING", "WORKING", "WAITING_FOR_SANDBOX")
    val reduced = rememberReducedMotion()
    val pulse = rememberPulse(active = running && !reduced)
    Canvas(Modifier.size(size * 2.2f)) {
        if (running && !reduced) {
            drawCircle(
                color = color.copy(alpha = (0.45f * (1.8f - pulse)).coerceIn(0f, 0.45f)),
                radius = size.toPx() * pulse,
            )
        }
        drawCircle(color = color, radius = size.toPx())
    }
}

/** Finished rows must not keep an infinite animation alive; only running dots tick. */
@Composable
private fun rememberPulse(active: Boolean): Float {
    if (!active) return 1.8f
    val transition = rememberInfiniteTransition(label = "dot")
    val value by transition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )
    return value
}

@Composable
fun Pill(
    text: String,
    tint: Color = AuroraTeal,
    dot: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val animatedTint by animateColorAsState(tint, tween(280), label = "pill-tint")
    Row(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(animatedTint.copy(alpha = 0.10f))
            .border(1.dp, animatedTint.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot) {
            Box(Modifier.size(5.dp).clip(CircleShape).background(animatedTint))
            Spacer(Modifier.width(5.dp))
        }
        Text(text, color = animatedTint, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        color = MistFaint,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.8.sp,
    )
}

@Composable
fun ThinkingOrb(
    size: Dp = 56.dp,
    active: Boolean = true,
    tone: Color = AuroraTeal,
) {
    val reduced = rememberReducedMotion()
    val transition = rememberInfiniteTransition(label = "orb")
    val animatedAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "angle",
    )
    val animatedBreathe by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Reverse),
        label = "breathe",
    )
    val angle = if (reduced || !active) 0f else animatedAngle
    val breathe = if (reduced || !active) 1f else animatedBreathe
    val violet = AuroraViolet
    val rose = AuroraRose
    val obsidian = Obsidian
    val mist = Mist
    Canvas(Modifier.size(size)) {
        val radius = size.toPx() / 2f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(tone.copy(alpha = if (active) 0.28f else 0.12f), Color.Transparent),
                center = center,
                radius = radius,
            ),
            radius = radius,
        )
        rotate(angle) {
            drawCircle(
                brush = Brush.sweepGradient(listOf(tone, violet, rose, tone)),
                radius = radius * 0.78f * breathe,
                style = Stroke(width = radius * 0.16f),
            )
        }
        drawCircle(color = obsidian, radius = radius * 0.52f)
        drawCircle(
            brush = Brush.radialGradient(listOf(mist, tone, violet), center = center, radius = radius * 0.4f),
            radius = radius * 0.34f * breathe,
        )
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = MistFaint, modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Mist, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            description,
            style = MaterialTheme.typography.bodyMedium,
            color = MistFaint,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

@Composable
fun fieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Mist,
    unfocusedTextColor = Mist,
    focusedBorderColor = AuroraTeal.copy(alpha = 0.55f),
    unfocusedBorderColor = Hairline,
    focusedContainerColor = Glass,
    unfocusedContainerColor = Glass,
    cursorColor = AuroraTeal,
    focusedLabelColor = AuroraTeal,
    unfocusedLabelColor = MistFaint,
    focusedPlaceholderColor = MistFaint,
    unfocusedPlaceholderColor = MistFaint,
)

@Composable
fun Wordmark(subtitle: String = "AURORA OBSERVATORY") {
    Row(verticalAlignment = Alignment.Bottom) {
        Text("Curhato", fontFamily = DisplayFamily, fontSize = 30.sp, color = Mist)
        Spacer(Modifier.width(8.dp))
        Text(
            subtitle,
            color = MistFaint,
            fontSize = 11.sp,
            letterSpacing = 2.2.sp,
            modifier = Modifier.padding(bottom = 4.dp),
        )
    }
}
