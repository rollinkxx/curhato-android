package dev.rollink.curhato.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.Role
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun crashFiles(context: Context): List<File> =
    File(context.filesDir, "crashes")
        .listFiles()
        ?.filter { it.isFile }
        ?.sortedByDescending { it.name }
        ?: emptyList()

private fun prettyName(file: File): String {
    val stamp = file.name.removePrefix("crash-").removeSuffix(".txt").toLongOrNull()
    if (stamp == null) return file.name
    val format = SimpleDateFormat("d MMM yyyy · HH:mm", Locale("in", "ID"))
    return format.format(Date(stamp))
}

/** Reads what CrashLogger wrote; the reports existed but had no way to reach the user. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogsSheet(onClose: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        containerColor = Obsidian2,
        contentColor = Mist,
        dragHandle = { BottomSheetDefaults.DragHandle(color = HairlineStrong) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        LogsContent(onClose)
    }
}

/** Split out of the sheet so a JVM render test can snapshot it without a dialog window. */
@Composable
fun LogsContent(onClose: () -> Unit) {
    val context = LocalContext.current
    var files by remember { mutableStateOf(crashFiles(context)) }
    var open by remember { mutableStateOf<File?>(null) }
    var content by remember { mutableStateOf("") }

    Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
        ) {
            SectionLabel("Diagnostik")
            Spacer(Modifier.height(4.dp))
            Text("Log & crash", fontFamily = DisplayFamily, fontSize = 26.sp, color = Mist)
            Spacer(Modifier.height(6.dp))
            Text(
                "Laporan crash tersimpan lokal dan tidak dikirim ke mana pun. Bagikan hanya bila Anda mau.",
                color = MistFaint,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
            Spacer(Modifier.height(12.dp))

            if (files.isEmpty()) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Tidak ada laporan crash.", color = MistDim, fontSize = 13.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(files, key = { it.name }) { file ->
                        val isOpen = open?.name == file.name
                        GlassCard(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.Button) {
                                        if (isOpen) {
                                            open = null
                                            content = ""
                                        } else {
                                            open = file
                                            content = runCatching { file.readText() }.getOrDefault("Gagal membaca berkas.")
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(prettyName(file), color = Mist, fontSize = 13.sp)
                                    Text(
                                        "${maxOf(1, file.length() / 1024)} KB · ${if (isOpen) "tutup" else "lihat"}",
                                        color = MistFaint,
                                        fontSize = 11.5.sp,
                                    )
                                }
                            }
                            if (isOpen) {
                                Spacer(Modifier.height(8.dp))
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 240.dp)
                                        .verticalScroll(rememberScrollState()),
                                ) {
                                    Text(
                                        content,
                                        color = MistDim,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        lineHeight = 15.sp,
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("crash", content))
                                    }) { Text("Salin", color = AuroraTeal, fontSize = 12.5.sp) }
                                    TextButton(onClick = { share(context, file) }) {
                                        Icon(Icons.Outlined.Share, null, tint = AuroraTeal, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Bagikan", color = AuroraTeal, fontSize = 12.5.sp)
                                    }
                                    TextButton(onClick = {
                                        file.delete()
                                        open = null
                                        content = ""
                                        files = crashFiles(context)
                                    }) {
                                        Icon(Icons.Outlined.Delete, null, tint = AuroraRose, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Hapus", color = AuroraRose, fontSize = 12.5.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
    }
}

private fun share(context: Context, file: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Bagikan log crash"))
    }
}
