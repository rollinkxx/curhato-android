package dev.rollink.curhato.ui

import android.os.SystemClock
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rollink.curhato.UiState
import dev.rollink.curhato.data.humanStatus
import kotlinx.coroutines.delay

private val STAGES = listOf(
    "WORKING" to "Antrean",
    "WAITING_FOR_SANDBOX" to "Meminta sandbox",
    "PREPARING_REPOSITORY" to "Menyiapkan repository",
    "RUNNING_SETUP_SCRIPT" to "Menjalankan setup",
    "SETTING_UP_GIT_HOOKS" to "Memasang git hooks",
    "SETTING_UP_SKILLS" to "Memuat skills",
    "STARTING_CONVERSATION" to "Menyalakan agent",
    "READY" to "Siap",
)

@Composable
fun ProvisioningScreen(
    state: UiState,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
) {
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.startedAt) {
        while (true) {
            elapsed = ((SystemClock.elapsedRealtime() - state.startedAt) / 1000).coerceAtLeast(0)
            delay(1000)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        ThinkingOrb(
            76.dp,
            active = state.startTaskError == null,
            tone = if (state.startTaskError == null) AuroraViolet else AuroraRose,
        )
        Spacer(Modifier.height(18.dp))
        Text(
            if (state.startTaskError != null) "Provisioning gagal" else "Menyiapkan sandbox",
            fontFamily = DisplayFamily,
            fontSize = 32.sp,
            color = Mist,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (state.startTaskError != null) {
                state.startTaskError
            } else {
                "Tahap nyata dari OpenHands Cloud. Biasanya 30–90 detik."
            },
            color = MistDim,
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(
                if (state.launch.agentType == "plan") "plan · read-only" else "code · eksekusi",
                if (state.launch.agentType == "plan") AuroraViolet else AuroraTeal,
                dot = true,
            )
            Spacer(Modifier.width(7.dp))
            Text(
                "${state.startTask?.status ?: "menghubungkan"} · ${elapsed}s",
                color = MistFaint,
                fontFamily = MonoFamily,
                fontSize = 12.sp,
            )
        }
        Spacer(Modifier.height(22.dp))

        val currentIndex = STAGES.indexOfFirst { it.first == state.startTask?.status }
        val progressTarget = if (currentIndex < 0) 0f else (currentIndex + 1f) / STAGES.size
        val progress by animateFloatAsState(progressTarget, tween(420), label = "provisioning-progress")
        GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(14.dp)) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(999.dp)),
                color = AuroraViolet,
                trackColor = GlassStrong,
            )
            Spacer(Modifier.height(10.dp))
            STAGES.forEachIndexed { index, (key, label) ->
                val done = currentIndex >= 0 && index < currentIndex
                val active = currentIndex == index && state.startTaskError == null
                val failed = state.startTaskError != null && currentIndex == index
                val checkScale by animateFloatAsState(
                    targetValue = if (done) 1f else 0.6f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                    label = "stage-check",
                )
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when {
                        done -> Icon(
                            Icons.Outlined.Check,
                            contentDescription = null,
                            tint = AuroraTeal,
                            modifier = Modifier.size(18.dp).scale(checkScale),
                        )
                        active -> CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = AuroraViolet,
                            strokeWidth = 2.dp,
                        )
                        failed -> Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = AuroraRose, modifier = Modifier.size(18.dp))
                        else -> Icon(Icons.Outlined.RadioButtonUnchecked, contentDescription = null, tint = MistFaint, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        label,
                        color = if (done || active || failed) Mist else MistFaint,
                        fontSize = 13.5.sp,
                        fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                    )
                    Spacer(Modifier.weight(1f))
                    if (done) Text("selesai", color = AuroraTeal, fontSize = 11.sp)
                    if (active) Text(humanStatus(key), color = AuroraViolet, fontSize = 11.sp)
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onCancel) { Text("Kembali", color = MistDim) }
            if (state.startTaskError != null) {
                GradientButton(
                    text = "Coba lagi",
                    onClick = onRetry,
                    loading = state.busy == "launch",
                    modifier = Modifier.width(140.dp),
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "Sandbox ini nyata dan metered. Anda bisa pause atau hapus nanti.",
            color = MistFaint,
            fontSize = 11.5.sp,
            textAlign = TextAlign.Center,
        )
    }
}
