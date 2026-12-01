package dev.rollink.curhato.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rollink.curhato.BuildConfig
import dev.rollink.curhato.UiState

@Composable
fun AuthScreen(state: UiState, onLogin: (String) -> Unit) {
    val context = LocalContext.current
    // Does not survive process death: a raw token must not sit in the saved instance state.
    var token by remember { mutableStateOf("") }
    var visible by rememberSaveable { mutableStateOf(false) }
    val busy = state.busy == "login"

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        SectionLabel("Aurora Observatory")
        Spacer(Modifier.height(10.dp))
        Text(
            "Curhato",
            fontFamily = DisplayFamily,
            fontSize = 64.sp,
            lineHeight = 66.sp,
            color = Mist,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Cockpit sinematik untuk agent coding OpenHands.",
            color = MistDim,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        Spacer(Modifier.height(34.dp))

        GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(20.dp)) {
            SectionLabel("Access token")
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Tempel token OpenHands") },
                leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null, tint = MistFaint) },
                trailingIcon = {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (visible) "Sembunyikan token" else "Tampilkan token",
                            tint = MistFaint,
                        )
                    }
                },
                colors = fieldColors(),
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { if (token.isNotBlank()) onLogin(token) }),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Token disegel AES-GCM di Android Keystore dan tidak pernah dikirim ke server perantara.",
                color = MistFaint,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
            if (state.error != null) {
                Spacer(Modifier.height(10.dp))
                Text(state.error, color = AuroraRose, fontSize = 12.5.sp, lineHeight = 17.sp)
            }
            Spacer(Modifier.height(16.dp))
            GradientButton(
                text = "Masuk",
                onClick = { onLogin(token) },
                enabled = token.isNotBlank(),
                loading = busy,
                icon = Icons.Outlined.ArrowForward,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(18.dp))
        TextButton(
            onClick = {
                context.startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://app.all-hands.dev/settings/api-keys"),
                    ),
                )
            },
        ) {
            Text("Buat token di OpenHands", color = AuroraTeal, fontSize = 12.5.sp)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Outlined.OpenInNew, contentDescription = null, tint = AuroraTeal, modifier = Modifier.size(14.dp))
        }

        Spacer(Modifier.height(28.dp))
        Text(
            "v${BuildConfig.VERSION_NAME} · tanpa mock · data langsung dari OpenHands Cloud",
            color = MistFaint,
            fontSize = 11.5.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
    }
}
