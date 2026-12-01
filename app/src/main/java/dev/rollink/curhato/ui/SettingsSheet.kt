package dev.rollink.curhato.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rollink.curhato.BuildConfig
import dev.rollink.curhato.CurhatoViewModel
import dev.rollink.curhato.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(state: UiState, vm: CurhatoViewModel) {
    val context = LocalContext.current
    var baseUrl by remember(state.baseUrl) { mutableStateOf(state.baseUrl) }
    var confirmLogout by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = vm::closeSettings,
        containerColor = Obsidian2,
        contentColor = Mist,
        dragHandle = { BottomSheetDefaults.DragHandle(color = HairlineStrong) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
        ) {
            SectionLabel("Pengaturan")
            Spacer(Modifier.height(4.dp))
            Text("Preferensi", fontFamily = DisplayFamily, fontSize = 28.sp, color = Mist)
            Spacer(Modifier.height(14.dp))

            GlassCard(Modifier.fillMaxWidth()) {
                SectionLabel("Tampilan")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.themeMode == mode,
                            onClick = { vm.setThemeMode(mode) },
                            label = { Text(mode.label, fontSize = 12.sp) },
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionLabel("Sesi")
                Spacer(Modifier.height(6.dp))
                Text(state.email ?: "Token tersimpan", color = Mist, fontSize = 13.5.sp)
                Spacer(Modifier.height(2.dp))
                Text(
                    if (state.token != null) "Token tersegel di Android Keystore" else "Belum masuk",
                    color = MistFaint,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://app.all-hands.dev/settings/api-keys")),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, tint = AuroraTeal, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Kelola token di OpenHands", color = AuroraTeal, fontSize = 12.5.sp)
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionLabel("Agent & latar belakang")
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Notifikasi background", color = Mist, fontSize = 13.5.sp)
                        Text(
                            "Agent selesai/error saat app ditutup. Butuh izin notifikasi Android 13+.",
                            color = MistFaint,
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                        )
                    }
                    Switch(
                        checked = state.backgroundEnabled,
                        onCheckedChange = vm::setBackgroundEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Obsidian,
                            checkedTrackColor = AuroraTeal,
                            uncheckedThumbColor = MistFaint,
                            uncheckedTrackColor = GlassStrong,
                        ),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Haptics", color = Mist, fontSize = 13.5.sp)
                        Text("Getaran halus saat tool selesai atau error.", color = MistFaint, fontSize = 11.5.sp)
                    }
                    Switch(
                        checked = state.hapticsEnabled,
                        onCheckedChange = vm::setHapticsEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Obsidian,
                            checkedTrackColor = AuroraTeal,
                            uncheckedThumbColor = MistFaint,
                            uncheckedTrackColor = GlassStrong,
                        ),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Kunci aplikasi", color = Mist, fontSize = 13.5.sp)
                        Text("Minta PIN/sidik jari saat app dibuka kembali.", color = MistFaint, fontSize = 11.5.sp)
                    }
                    Switch(
                        checked = state.biometricEnabled,
                        onCheckedChange = vm::setBiometricEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Obsidian,
                            checkedTrackColor = AuroraTeal,
                            uncheckedThumbColor = MistFaint,
                            uncheckedTrackColor = GlassStrong,
                        ),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text("Default mode Launch pad", color = MistDim, fontSize = 12.5.sp)
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeChip("Plan", "read-only", state.defaultAgentType == "plan", Modifier.weight(1f)) {
                        vm.setDefaultAgentType("plan")
                    }
                    ModeChip("Code", "eksekusi", state.defaultAgentType != "plan", Modifier.weight(1f)) {
                        vm.setDefaultAgentType("default")
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionLabel("Base URL")
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = fieldColors(),
                    placeholder = { Text("https://app.all-hands.dev") },
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Hanya HTTPS yang disarankan.", color = MistFaint, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.saveBaseUrl(baseUrl) }) {
                        Text("Simpan", color = AuroraTeal, fontSize = 12.5.sp)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionLabel("Pembaruan")
                Spacer(Modifier.height(6.dp))
                val update = state.update
                when {
                    state.updateChecking -> Text("Memeriksa rilis terbaru…", color = MistDim, fontSize = 12.5.sp)
                    update != null -> {
                        Text("Versi ${update.version} tersedia", color = Mist, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                        Text("Terpasang ${BuildConfig.VERSION_NAME}", color = MistFaint, fontSize = 11.5.sp)
                        if (state.updateInstalling) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { state.updateProgress / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = AuroraTeal,
                                trackColor = GlassStrong,
                            )
                            Text("Mengunduh ${state.updateProgress}%", color = MistFaint, fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { vm.checkUpdates(force = true) }) {
                                Text("Periksa lagi", color = MistDim, fontSize = 12.5.sp)
                            }
                            Spacer(Modifier.weight(1f))
                            GradientButton(
                                text = if (state.updateInstalling) "Mengunduh…" else "Unduh & pasang",
                                onClick = vm::installUpdate,
                                enabled = !state.updateInstalling,
                                loading = state.updateInstalling,
                            )
                        }
                    }
                    else -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Sudah versi terbaru (${BuildConfig.VERSION_NAME})", color = MistDim, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { vm.checkUpdates(force = true) }) {
                            Text("Periksa", color = AuroraTeal, fontSize = 12.5.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionLabel("Diagnostik")
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { showLogs = true }
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Log & crash", color = Mist, fontSize = 13.5.sp)
                        Text("Laporan lokal, tidak dikirim otomatis", color = MistFaint, fontSize = 11.5.sp)
                    }
                    Icon(Icons.Outlined.ChevronRight, null, tint = MistFaint, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                SectionLabel("Tentang")
                Spacer(Modifier.height(6.dp))
                Text("Curhato ${BuildConfig.VERSION_NAME}", color = Mist, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                Text("Aurora Observatory · native Android", color = MistFaint, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Semua data berasal dari OpenHands Cloud. Tidak ada mock atau seed data. Token tidak pernah dikirim ke server perantara.",
                    color = MistFaint,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                )
            }

            Spacer(Modifier.height(16.dp))
            OutlinedButton(
                onClick = { confirmLogout = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AuroraRose),
            ) {
                Icon(Icons.Outlined.Logout, contentDescription = null, tint = AuroraRose, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Keluar", color = AuroraRose, fontSize = 12.5.sp)
            }
        }
    }

    if (showLogs) {
        LogsSheet { showLogs = false }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            containerColor = Obsidian2,
            titleContentColor = Mist,
            textContentColor = MistDim,
            title = { Text("Keluar?", fontFamily = DisplayFamily, fontSize = 24.sp) },
            text = { Text("Token akan dihapus dari perangkat. Percakapan di OpenHands tidak terhapus.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLogout = false
                        vm.logout()
                    },
                ) { Text("Keluar", color = AuroraRose) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("Batal", color = MistDim) }
            },
        )
    }
}

@Composable
private fun ModeChip(
    title: String,
    subtitle: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(if (selected) AuroraTeal.copy(alpha = 0.10f) else Glass)
            .border(
                1.dp,
                if (selected) AuroraTeal.copy(alpha = 0.55f) else Hairline,
                MaterialTheme.shapes.medium,
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(10.dp),
    ) {
        Column {
            Text(title, color = if (selected) Mist else MistDim, fontSize = 12.5.sp)
            Text(subtitle, color = MistFaint, fontSize = 11.sp)
        }
    }
}
