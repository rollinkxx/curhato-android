package dev.rollink.curhato

import android.Manifest
import android.app.KeyguardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import dev.rollink.curhato.data.SecurePrefs
import dev.rollink.curhato.service.Notifications
import dev.rollink.curhato.ui.CurhatoApp
import dev.rollink.curhato.ui.CurhatoTheme
import dev.rollink.curhato.ui.LockPolicy

class MainActivity : FragmentActivity() {
    private val vm: CurhatoViewModel by lazy { ViewModelProvider(this)[CurhatoViewModel::class.java] }
    private val prefs by lazy { SecurePrefs(this) }
    private val lockPolicy = LockPolicy()

    // Fail closed until onStart evaluates the lock policy.
    private var locked by mutableStateOf(true)
    private var authError by mutableStateOf<String?>(null)
    private var pendingIntent: Intent? = null

    private val credentialLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                unlock()
            } else {
                pendingIntent = null
                authError = "Verifikasi dibatalkan."
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by vm.state.collectAsState()
            CurhatoTheme(mode = state.themeMode) {
                CurhatoApp(
                    vm = vm,
                    locked = locked,
                    authError = authError,
                    onUnlock = ::requestUnlock,
                    onLogout = {
                        pendingIntent = null
                        vm.setAccessUnlocked(false)
                        lockPolicy.onSessionEnded()
                        locked = false
                        authError = null
                        vm.logout()
                    },
                )
            }
        }
        handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        locked = lockPolicy.requiresAuth(
            SystemClock.elapsedRealtime(),
            enabled = prefs.biometricEnabled,
            hasSession = prefs.token != null,
        )
        lockPolicy.onForeground()
        vm.setAccessUnlocked(!locked)
        if (locked) requestUnlock() else {
            requestNotificationPermission()
            drainPendingIntent()
        }
    }

    override fun onStop() {
        lockPolicy.onBackground(SystemClock.elapsedRealtime())
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun requestUnlock() {
        if (!prefs.biometricEnabled) {
            unlock()
            return
        }
        val secure = getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
        val manager = BiometricManager.from(this)
        when {
            manager.canAuthenticate(authenticators()) == BiometricManager.BIOMETRIC_SUCCESS -> showPrompt()
            Build.VERSION.SDK_INT < Build.VERSION_CODES.R && secure -> launchDeviceCredential()
            else -> authError = if (secure) {
                "Verifikasi tidak tersedia di perangkat ini. Coba lagi."
            } else {
                "Atur PIN, pola, atau sandi perangkat lebih dulu, lalu coba lagi."
            }
        }
    }

    private fun authenticators(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) BIOMETRIC_WEAK or DEVICE_CREDENTIAL else BIOMETRIC_WEAK

    private fun showPrompt() {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    unlock()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode == BiometricPrompt.ERROR_NO_BIOMETRICS ||
                        errorCode == BiometricPrompt.ERROR_HW_NOT_PRESENT
                    ) {
                        launchDeviceCredential()
                    } else {
                        pendingIntent = null
                        authError = errString.toString().ifBlank { "Verifikasi gagal." }
                    }
                }
            },
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Buka Curhato")
                .setSubtitle("Verifikasi untuk melihat percakapan dan token.")
                .apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
                    } else {
                        setAllowedAuthenticators(BIOMETRIC_WEAK)
                        setNegativeButtonText("Batal")
                    }
                }
                .build(),
        )
    }

    private fun launchDeviceCredential() {
        val intent = getSystemService(KeyguardManager::class.java)
            ?.createConfirmDeviceCredentialIntent("Buka Curhato", "Verifikasi untuk melihat percakapan.")
        if (intent == null) {
            authError = "Perangkat belum punya PIN, pola, atau sandi."
            return
        }
        runCatching { credentialLauncher.launch(intent) }
            .onFailure { authError = "Verifikasi tidak bisa dibuka." }
    }

    private fun unlock() {
        locked = false
        authError = null
        lockPolicy.onAuthenticated()
        vm.setAccessUnlocked(true)
        requestNotificationPermission()
        drainPendingIntent()
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        if (locked) {
            // Keep only the latest launch request while locked. No state or network side effect
            // below this point is allowed until authentication succeeds.
            pendingIntent = Intent(intent)
            return
        }
        dispatchIntent(intent)
    }

    private fun drainPendingIntent() {
        val intent = pendingIntent ?: return
        pendingIntent = null
        dispatchIntent(intent)
    }

    private fun dispatchIntent(intent: Intent) {
        val extraId = intent.getStringExtra(Notifications.EXTRA_CONVERSATION_ID)
            ?.takeIf(::isValidConversationId)
        val deepLinkId = intent.data
            ?.takeIf { it.scheme == "curhato" && it.host == "conversation" }
            ?.lastPathSegment
            ?.takeIf(::isValidConversationId)
        (extraId ?: deepLinkId)?.let(vm::openConversationById)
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

internal fun isValidConversationId(id: String): Boolean =
    id.length in 1..128 && id.matches(Regex("[A-Za-z0-9_-]+"))
