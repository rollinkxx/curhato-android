package dev.rollink.curhato.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rollink.curhato.CurhatoViewModel
import dev.rollink.curhato.UiState
import dev.rollink.curhato.data.ActionItem
import dev.rollink.curhato.data.ActionStatus
import dev.rollink.curhato.data.FileNode
import dev.rollink.curhato.data.compactNumber
import dev.rollink.curhato.data.flattenTree
import dev.rollink.curhato.data.formatCost
import dev.rollink.curhato.data.humanStatus
import dev.rollink.curhato.data.relativeTime
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

private data class InspectorTab(val label: String, val icon: ImageVector)

private val TABS = listOf(
    InspectorTab("Files", Icons.Outlined.Folder),
    InspectorTab("Terminal", Icons.Outlined.Terminal),
    InspectorTab("Metrics", Icons.Outlined.BarChart),
    InspectorTab("Info", Icons.Outlined.Info),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InspectorSheet(state: UiState, vm: CurhatoViewModel) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = vm::closeInspector,
        sheetState = sheetState,
        containerColor = Obsidian2,
        contentColor = Mist,
        dragHandle = { BottomSheetDefaults.DragHandle(color = HairlineStrong) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .imePadding()
                .navigationBarsPadding(),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    SectionLabel("Workspace")
                    Text("Inspector", fontFamily = DisplayFamily, fontSize = 24.sp, color = Mist)
                }
                AuroraIconButton(Icons.Outlined.Close, "Tutup", vm::closeInspector)
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TABS.forEachIndexed { index, tab ->
                    val selected = state.inspectorTab == index
                    Row(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) GlassStrong else Color.Transparent)
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                onClick = { vm.setInspectorTab(index) },
                            )
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            tab.icon,
                            contentDescription = null,
                            tint = if (selected) AuroraTeal else MistFaint,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            tab.label,
                            color = if (selected) Mist else MistFaint,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        )
                    }
                }
            }
            HorizontalDivider(color = Hairline)
            Box(Modifier.weight(1f)) {
                when (state.inspectorTab) {
                    0 -> FilesTab(state, vm)
                    1 -> TerminalTab(state, vm)
                    2 -> MetricsTab(state)
                    else -> InfoTab(state)
                }
            }
        }
    }
}

@Composable
private fun FilesTab(state: UiState, vm: CurhatoViewModel) {
    if (state.openFile != null) {
        FileViewer(state, vm)
        return
    }
    var expanded by remember(state.fileTree) {
        mutableStateOf(state.fileTree.filter { it.isDirectory }.map { it.path }.toSet())
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = state.fileSearch,
                onValueChange = vm::setFileSearch,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("Cari file") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = MistFaint) },
                colors = fieldColors(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            )
            Spacer(Modifier.width(4.dp))
            AuroraIconButton(Icons.Outlined.Refresh, "Muat ulang file", vm::loadFiles)
        }
        Text(
            "${state.files.size} file",
            color = MistFaint,
            fontSize = 11.5.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
        )
        if (state.filesLoading && state.files.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AuroraTeal)
            }
        } else if (!state.filesLoading && state.files.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Outlined.Folder,
                    title = "Workspace kosong",
                    description = "File muncul setelah sandbox menulis ke workspace.",
                )
            }
        } else {
            val query = state.fileSearch.trim().lowercase()
            if (query.isNotEmpty()) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(8.dp)) {
                    items(state.files.filter { it.lowercase().contains(query) }.take(500), key = { it }) { path ->
                        FileRow(path.substringAfterLast('/'), path, false, 0) { vm.openFile(path) }
                    }
                }
            } else {
                val rows = flattenTree(state.fileTree, expanded)
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(8.dp)) {
                    items(rows, key = { it.first.path }) { (node, depth) ->
                        FileRow(
                            name = node.name,
                            path = node.path,
                            isDir = node.isDirectory,
                            depth = depth,
                            onClick = {
                                if (node.isDirectory) {
                                    expanded = if (node.path in expanded) expanded - node.path else expanded + node.path
                                } else {
                                    vm.openFile(node.path)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FileRow(
    name: String,
    path: String,
    isDir: Boolean,
    depth: Int,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = (8 + depth * 12).dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (isDir) Icons.Outlined.Folder else Icons.Outlined.InsertDriveFile,
            contentDescription = null,
            tint = if (isDir) AuroraTeal.copy(alpha = 0.75f) else MistFaint,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            name,
            color = if (isDir) Mist else MistDim,
            fontFamily = if (isDir) BodyFamily else MonoFamily,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FileViewer(state: UiState, vm: CurhatoViewModel) {
    val clipboard = LocalClipboardManager.current
    var query by rememberSaveable(state.openFile) { mutableStateOf("") }
    var wrap by rememberSaveable(state.openFile) { mutableStateOf(true) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AuroraIconButton(Icons.Outlined.ArrowBack, "Kembali ke daftar file", vm::closeFile)
            Text(
                state.openFile ?: "",
                color = Mist,
                fontFamily = MonoFamily,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            AuroraIconButton(
                Icons.Outlined.ContentCopy,
                "Salin file",
                { state.fileContent?.let { clipboard.setText(AnnotatedString(it)) } },
            )
            AuroraIconButton(Icons.Outlined.Close, "Tutup file", vm::closeFile)
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cari di file…", color = MistFaint, fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f).padding(end = 4.dp),
            )
            AuroraIconButton(
                Icons.Outlined.WrapText,
                if (wrap) "Matikan wrap" else "Aktifkan wrap",
                { wrap = !wrap },
                tint = if (wrap) AuroraTeal else MistFaint,
            )
        }
        HorizontalDivider(color = Hairline)
        when {
            state.fileLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AuroraTeal)
            }
            state.fileContent == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("File tidak bisa dimuat.", color = MistFaint, fontSize = 12.5.sp)
            }
            state.fileContent.length > 500_000 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("File lebih dari 500 KB. Salin lewat tombol di atas.", color = MistFaint, fontSize = 12.5.sp)
            }
            else -> Box(Modifier.fillMaxSize()) {
                FileCodeView(
                    content = state.fileContent,
                    path = state.openFile,
                    query = query,
                    wrap = wrap,
                )
            }
        }
    }
}

@Composable
private fun TerminalTab(state: UiState, vm: CurhatoViewModel) {
    var command by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    val allCommands = state.timeline.filterIsInstance<ActionItem>()
        .filter { it.actionKind.startsWith("Terminal") }
    if (allCommands.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Outlined.Terminal,
                title = "Belum ada terminal",
                description = "Perintah bash yang dijalankan agent akan terkumpul di sini.",
            )
        }
        return
    }
    val commands = if (query.isBlank()) {
        allCommands
    } else {
        allCommands.filter { item ->
            item.action.str("command")?.contains(query, ignoreCase = true) == true ||
                item.observationText?.contains(query, ignoreCase = true) == true
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (state.activeMode == "plan") {
            Row(
                Modifier.fillMaxWidth().background(AuroraViolet.copy(alpha = 0.08f)).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Mode Plan read-only. Buat percakapan Code untuk menjalankan perintah.",
                    color = AuroraViolet,
                    fontSize = 12.sp,
                )
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            singleLine = true,
            placeholder = { Text("Cari command atau output…", color = MistFaint, fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = MistFaint, modifier = Modifier.size(16.dp)) },
        )
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (commands.isEmpty()) {
                item { Text("Tidak ada hasil.", color = MistFaint, fontSize = 12.sp) }
            }
            items(commands, key = { it.id }) { item ->
                val cmd = item.action.str("command") ?: item.title
                val exit = item.observation.str("exit_code")
                    ?: (item.observation?.get("metadata") as? JsonObject)?.str("exit_code")
                    ?: item.observation.str("return_code")
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Obsidian2)
                        .border(1.dp, Hairline, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "❯ $cmd",
                            color = AuroraTeal,
                            fontFamily = MonoFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.weight(1f),
                        )
                        if (!exit.isNullOrBlank()) {
                            Pill(if (exit == "0") "exit 0" else "exit $exit", if (exit == "0") AuroraGreen else AuroraRose)
                        }
                        AuroraIconButton(
                            Icons.Outlined.ContentCopy,
                            "Salin command",
                            { clipboard.setText(AnnotatedString(cmd)) },
                            )
                    }
                    val output = item.observationText
                    if (!output.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "OUTPUT",
                                color = MistFaint,
                                fontSize = 11.sp,
                                letterSpacing = 1.2.sp,
                                modifier = Modifier.weight(1f),
                            )
                            AuroraIconButton(
                                Icons.Outlined.ContentCopy,
                                "Salin output",
                                { clipboard.setText(AnnotatedString(output)) },
                                    )
                        }
                        Box(Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                            AnsiText(output)
                        }
                    } else if (item.status == ActionStatus.PENDING) {
                        Text("menjalankan…", color = MistFaint, fontSize = 11.5.sp)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = command,
                onValueChange = { command = it },
                placeholder = { Text("Minta agent menjalankan perintah…", color = MistFaint, fontSize = 12.sp) },
                singleLine = true,
                enabled = state.activeMode != "plan",
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            AuroraIconButton(
                Icons.Outlined.Send,
                "Minta agent menjalankan",
                {
                    vm.runInTerminal(command)
                    command = ""
                },
                enabled = command.isNotBlank() && state.activeMode != "plan",
                tint = AuroraTeal,
            )
        }
    }
}

@Composable
private fun MetricsTab(state: UiState) {
    val metrics = state.active?.metrics
    if (metrics == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Outlined.BarChart,
                title = "Belum ada metrik",
                description = "Biaya dan token muncul setelah agent mulai bekerja.",
            )
        }
        return
    }
    val usage = metrics.tokenUsage
    val used = (usage?.promptTokens ?: 0) + (usage?.completionTokens ?: 0)
    val context = usage?.contextWindow ?: 0
    val ratio = if (context > 0) (used.toFloat() / context).coerceIn(0f, 1f) else 0f

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassCard(Modifier.fillMaxWidth()) {
            SectionLabel("Akumulasi biaya")
            Spacer(Modifier.height(4.dp))
            Text(formatCost(metrics.accumulatedCost), fontFamily = DisplayFamily, fontSize = 38.sp, color = Mist)
            Text(
                "model ${usage?.model ?: metrics.modelName ?: "default"}",
                color = MistFaint,
                fontFamily = MonoFamily,
                fontSize = 11.5.sp,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCell("Prompt", compactNumber(usage?.promptTokens ?: 0), Modifier.weight(1f))
            MetricCell("Completion", compactNumber(usage?.completionTokens ?: 0), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCell("Cache read", compactNumber(usage?.cacheReadTokens ?: 0), Modifier.weight(1f))
            MetricCell("Per turn", compactNumber(usage?.perTurnToken ?: 0), Modifier.weight(1f))
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Context window")
                Spacer(Modifier.weight(1f))
                Text("${(ratio * 100).toInt()}%", color = MistDim, fontFamily = MonoFamily, fontSize = 11.5.sp)
            }
            Spacer(Modifier.height(7.dp))
            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)),
                color = AuroraTeal,
                trackColor = GlassStrong,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                "${compactNumber(used)} / ${compactNumber(context)}",
                color = MistFaint,
                fontFamily = MonoFamily,
                fontSize = 11.5.sp,
            )
        }
        if (usage != null) {
            GlassCard(Modifier.fillMaxWidth()) {
                SectionLabel("Komposisi token")
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))) {
                    Box(
                        Modifier.weight((usage.promptTokens + 1).toFloat()).fillMaxHeight().background(AuroraTeal),
                    )
                    Box(
                        Modifier.weight((usage.completionTokens + 1).toFloat()).fillMaxHeight().background(AuroraViolet),
                    )
                    Box(
                        Modifier.weight((usage.cacheReadTokens + 1).toFloat()).fillMaxHeight().background(AuroraBlue),
                    )
                }
                Spacer(Modifier.height(7.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendDot("prompt", AuroraTeal)
                    LegendDot("completion", AuroraViolet)
                    LegendDot("cache", AuroraBlue)
                }
            }
        }
    }
}

@Composable
private fun MetricCell(label: String, value: String, modifier: Modifier = Modifier) {
    GlassCard(modifier) {
        SectionLabel(label)
        Spacer(Modifier.height(4.dp))
        Text(value, color = Mist, fontSize = 20.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, color = MistFaint, fontSize = 11.5.sp)
    }
}

@Composable
private fun InfoTab(state: UiState) {
    val c = state.active ?: return
    val clipboard = LocalClipboardManager.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        InfoRow("Conversation", c.id, clipboard)
        InfoRow("Sandbox", c.sandboxId ?: "—", clipboard)
        InfoRow("Execution", humanStatus(c.executionStatus), clipboard, mono = false)
        InfoRow("Sandbox status", humanStatus(c.sandboxStatus), clipboard, mono = false)
        InfoRow("Repository", c.selectedRepository ?: "—", clipboard)
        InfoRow("Branch", c.selectedBranch ?: "—", clipboard)
        InfoRow("Model", c.llmModel ?: "—", clipboard)
        InfoRow("Agent", c.agentKind ?: "—", clipboard, mono = false)
        InfoRow("Public", if (c.isPublic == true) "shared" else "private", clipboard, mono = false)
        InfoRow("Dibuat", relativeTime(c.createdAt), clipboard, mono = false)
        InfoRow("Diperbarui", relativeTime(c.updatedAt), clipboard, mono = false)
        InfoRow("Langkah", "${state.steps}", clipboard, mono = false)
        if (c.prNumbers.isNotEmpty()) {
            val context = LocalContext.current
            Spacer(Modifier.height(10.dp))
            c.prNumbers.forEach { pr ->
                val repo = c.selectedRepository
                if (repo != null) {
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$repo/pull/$pr")),
                                )
                            }
                        },
                    ) {
                        Text("Buka PR #$pr di GitHub", color = AuroraTeal, fontSize = 12.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, clipboard: androidx.compose.ui.platform.ClipboardManager, mono: Boolean = true) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label.uppercase(),
            color = MistFaint,
            fontSize = 11.sp,
            letterSpacing = 1.2.sp,
            modifier = Modifier.weight(0.38f),
        )
        Text(
            value,
            color = Mist,
            fontFamily = if (mono) MonoFamily else BodyFamily,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            modifier = Modifier.weight(1f),
        )
        AuroraIconButton(
            Icons.Outlined.ContentCopy,
            "Salin $label",
            { clipboard.setText(AnnotatedString(value)) },
        )
    }
    HorizontalDivider(color = Hairline)
}

private fun JsonObject?.str(key: String): String? =
    (this?.get(key) as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
