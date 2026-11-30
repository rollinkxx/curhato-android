package dev.rollink.curhato

import android.Manifest
import android.app.KeyguardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import dev.rollink.curhato.data.SecurePrefs
import dev.rollink.curhato.service.Notifications
import dev.rollink.curhato.ui.CurhatoApp
import dev.rollink.curhato.ui.CurhatoTheme

class MainActivity : ComponentActivity() {
    private val vm: CurhatoViewModel by lazy { ViewModelProvider(this)[CurhatoViewModel::class.java] }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermission()
        setContent {
            val state by vm.state.collectAsState()
            CurhatoTheme(mode = state.themeMode) {
                CurhatoApp(vm)
            }
        }
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val extraId = intent.getStringExtra(Notifications.EXTRA_CONVERSATION_ID)
        val deepLinkId = intent.data
            ?.takeIf { it.scheme == "curhato" && it.host == "conversation" }
            ?.lastPathSegment
        (extraId ?: deepLinkId)?.take(128)?.let(vm::openConversationById)
        intent.getStringExtra("shortcut")?.take(32)?.let(vm::openLaunchWithMode)
        if (intent.action == Intent.ACTION_SEND) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.take(20_000)?.takeIf { it.isNotBlank() }?.let(vm::openLaunchWithPrompt)
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
    }
}
