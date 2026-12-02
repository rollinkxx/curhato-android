package dev.rollink.curhato.ui

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.rollink.curhato.CurhatoViewModel
import dev.rollink.curhato.Screen

@Composable
fun CurhatoApp(
    vm: CurhatoViewModel,
    locked: Boolean = false,
    authError: String? = null,
    onUnlock: () -> Unit = {},
    onLogout: () -> Unit = {},
) {
    val state by vm.state.collectAsStateWithLifecycle()
    if (locked && state.token != null) {
        LockScreen(onUnlock, onLogout, authError)
        return
    }
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbar.showSnackbar(it)
            vm.consumeError()
        }
    }
    LaunchedEffect(state.toast) {
        state.toast?.let {
            snackbar.showSnackbar(it)
            vm.consumeToast()
        }
    }
    LaunchedEffect(state.shareFile) {
        val file = state.shareFile ?: return@LaunchedEffect
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, "Bagikan trajectory"))
        }
        vm.consumeShareFile()
    }

    BackHandler(enabled = state.screen != Screen.AUTH && !state.booting) {
        when (state.screen) {
            Screen.CONVERSATION, Screen.PROVISIONING -> vm.back()
            else -> (context as? Activity)?.finish()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Obsidian)) {
        val wide = maxWidth >= 840.dp
        AuroraBackground()
        val showOffline = state.offline && state.screen != Screen.AUTH
        Column(Modifier.fillMaxSize()) {
            if (showOffline) {
                OfflineBanner()
            }
            Box(
                Modifier
                    .weight(1f)
                    .then(if (showOffline) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier),
            ) {
                AnimatedContent(
                    targetState = state.screen,
                    transitionSpec = {
                        (fadeIn(tween(260)) + scaleIn(initialScale = 0.985f)) togetherWith fadeOut(tween(160))
                    },
                    label = "screen",
                ) { screen ->
                    when (screen) {
                        Screen.AUTH -> AuthScreen(state, vm::login)
                        Screen.HOME -> HomeScreen(
                            state = state,
                            onOpen = vm::openConversation,
                            onNew = vm::openLaunch,
                            onSettings = vm::openSettings,
                            onRefresh = { vm.loadConversations() },
                            onSearch = vm::setSearch,
                            onSandboxAction = vm::rowSandboxAction,
                            onToggleShare = vm::rowToggleShare,
                            onRename = vm::rowRename,
                            onDelete = vm::rowDelete,
                        )
                        Screen.PROVISIONING -> ProvisioningScreen(
                            state = state,
                            onCancel = vm::cancelProvisioning,
                            onRetry = vm::launch,
                        )
                        Screen.CONVERSATION -> if (wide) {
                            Row(Modifier.fillMaxSize()) {
                                ConversationListPane(
                                    state = state,
                                    onOpen = vm::openConversation,
                                    onNew = vm::openLaunch,
                                    onSettings = vm::openSettings,
                                    onSearch = vm::setSearch,
                                    modifier = Modifier.width(340.dp),
                                )
                                ConversationScreen(state, vm, Modifier.weight(1f))
                            }
                        } else {
                            ConversationScreen(state, vm)
                        }
                    }
                }

                SnackbarHost(
                    hostState = snackbar,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(12.dp),
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = Obsidian3,
                        contentColor = Mist,
                        actionColor = AuroraTeal,
                        shape = RoundedCornerShape(12.dp),
                    )
                }

                if (state.booting) {
                    Box(
                        Modifier.fillMaxSize().background(Obsidian.copy(alpha = 0.94f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ThinkingOrb(64.dp)
                            Spacer(Modifier.height(14.dp))
                            Text("Memulihkan sesi…", color = MistFaint)
                        }
                    }
                }
            }
        }

        if (state.launchOpen) LaunchSheet(state, vm)
        if (state.inspectorOpen) InspectorSheet(state, vm)
        if (state.settingsOpen) SettingsSheet(state, vm)
        if (state.changesOpen) ChangesSheet(state, vm)
    }
}

/** In-flow banner: it must push content down, never overlay the header or the search field. */
@Composable
fun OfflineBanner(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 6.dp, bottom = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(AuroraRose.copy(alpha = 0.14f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(AuroraRose))
            Spacer(Modifier.width(6.dp))
            Text("Offline — menampilkan data terakhir", color = AuroraRose, fontSize = 11.5.sp)
        }
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit, onLogout: () -> Unit, error: String?) {
    Box(Modifier.fillMaxSize().background(Obsidian)) {
        AuroraBackground()
        Column(
            Modifier.fillMaxSize().statusBarsPadding().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            ThinkingOrb(78.dp, active = false, tone = AuroraViolet)
            Spacer(Modifier.height(22.dp))
            Text("Curhato terkunci", color = Mist, fontSize = 24.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Token dan percakapan Anda dilindungi. Verifikasi untuk melanjutkan.",
                color = MistFaint,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
            if (error != null) {
                Spacer(Modifier.height(12.dp))
                Text(error, color = AuroraRose, fontSize = 12.5.sp, lineHeight = 17.sp)
            }
            Spacer(Modifier.height(22.dp))
            GradientButton(
                text = "Buka dengan PIN/biometrik",
                onClick = onUnlock,
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(onClick = onLogout) {
                Text("Keluar dan hapus token", color = MistFaint, fontSize = 12.sp)
            }
        }
    }
}
