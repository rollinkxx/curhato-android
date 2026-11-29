package dev.rollink.curhato.ui

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.rollink.curhato.CurhatoViewModel
import dev.rollink.curhato.Screen

@Composable
fun CurhatoApp(vm: CurhatoViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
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

    Box(Modifier.fillMaxSize().background(Obsidian)) {
        AuroraBackground()
        Box(Modifier.fillMaxSize()) {
            when (state.screen) {
                Screen.AUTH -> AuthScreen(state, vm::login)
                Screen.HOME -> HomeScreen(
                    state = state,
                    onOpen = vm::openConversation,
                    onNew = vm::openLaunch,
                    onSettings = vm::openSettings,
                    onRefresh = { vm.loadConversations() },
                    onSearch = vm::setSearch,
                )
                Screen.PROVISIONING -> ProvisioningScreen(
                    state = state,
                    onCancel = vm::cancelProvisioning,
                    onRetry = vm::launch,
                )
                Screen.CONVERSATION -> ConversationScreen(state, vm)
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
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
            )
        }

        if (state.launchOpen) LaunchSheet(state, vm)
        if (state.inspectorOpen) InspectorSheet(state, vm)
        if (state.settingsOpen) SettingsSheet(state, vm)

        if (state.booting) {
            Box(Modifier.fillMaxSize().background(Obsidian.copy(alpha = 0.94f)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ThinkingOrb(64.dp)
                    Spacer(Modifier.height(14.dp))
                    Text("Memulihkan sesi…", color = MistFaint)
                }
            }
        }
    }
}
