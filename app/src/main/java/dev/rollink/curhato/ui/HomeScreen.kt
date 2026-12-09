package dev.rollink.curhato.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rollink.curhato.CurhatoViewModel
import dev.rollink.curhato.LaunchForm
import dev.rollink.curhato.UiState
import dev.rollink.curhato.data.Branch
import dev.rollink.curhato.data.Conversation
import dev.rollink.curhato.data.LlmModel
import dev.rollink.curhato.data.Repository
import dev.rollink.curhato.data.formatCost
import dev.rollink.curhato.data.humanStatus
import dev.rollink.curhato.data.relativeTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: UiState,
    onOpen: (Conversation) -> Unit,
    onNew: () -> Unit,
    onSettings: () -> Unit,
    onRefresh: () -> Unit,
    onSearch: (String) -> Unit,
    onSandboxAction: (Conversation, String) -> Unit = { _, _ -> },
    onToggleShare: (Conversation) -> Unit = {},
    onRename: (Conversation, String) -> Unit = { _, _ -> },
    onDelete: (Conversation) -> Unit = {},
) {
    var menuFor by remember { mutableStateOf<Conversation?>(null) }
    var renameFor by remember { mutableStateOf<Conversation?>(null) }
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Wordmark()
            Spacer(Modifier.weight(1f))
            AuroraIconButton(Icons.Outlined.Settings, "Pengaturan", onSettings)
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = state.search,
                onValueChange = onSearch,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("Cari percakapan") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = MistFaint) },
                trailingIcon = {
                    if (state.search.isNotEmpty()) {
                        IconButton(onClick = { onSearch("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Hapus pencarian", tint = MistFaint)
                        }
                    }
                },
                colors = fieldColors(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            )
            Spacer(Modifier.width(6.dp))
            AuroraIconButton(Icons.Outlined.Refresh, "Muat ulang", onRefresh)
        }

        if (state.conversationsLoading && state.conversations.isNotEmpty()) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(1.dp),
                color = AuroraTeal,
                trackColor = Color.Transparent,
            )
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel("Percakapan")
            Spacer(Modifier.width(8.dp))
            Pill("${state.conversations.size}", MistFaint)
            Spacer(Modifier.weight(1f))
            if (state.conversations.size in 1..3) {
                val total = state.conversations.sumOf { it.metrics?.accumulatedCost ?: 0.0 }
                if (total > 0.0) {
                    Text(
                        formatCost(total),
                        color = MistFaint,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }
            Pill(
                homeConnectionLabel(state.offline),
                if (state.offline) AuroraRose else AuroraTeal,
                dot = true,
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.conversationsLoading && state.conversations.isEmpty() -> {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        ThinkingOrb(64.dp, active = state.conversationsLoading)
                        Spacer(Modifier.height(14.dp))
                        Text("Menyinkronkan percakapan…", color = MistFaint, fontSize = 12.5.sp)
                    }
                }
                state.conversations.isEmpty() -> {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        EmptyState(
                            icon = Icons.Outlined.Forum,
                            title = if (state.search.isBlank()) "Belum ada percakapan" else "Tidak ada hasil",
                            description = if (state.search.isBlank()) {
                                "Mulai agent pertama Anda dari launch pad."
                            } else {
                                "Coba kata kunci lain atau hapus pencarian."
                            },
                        )
                    }
                }
                else -> {
                    PullToRefreshBox(
                        isRefreshing = state.conversationsLoading,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        val running = state.conversations.filter {
                            isActiveConversationStatus(it.sandboxStatus)
                        }
                        val rest = state.conversations.filterNot { it in running }
                        LazyColumn(
                            Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (running.isNotEmpty() && rest.isNotEmpty()) {
                                item(key = "section-active") {
                                    SectionLabel("Aktif", Modifier.padding(start = 4.dp, top = 2.dp))
                                }
                            }
                            items(running, key = { it.id }) { conversation ->
                                ConversationRow(
                                    conversation,
                                    state.modes[conversation.id],
                                    state.previews[conversation.id],
                                    onClick = { onOpen(conversation) },
                                    onLongClick = { menuFor = conversation },
                                )
                            }
                            if (running.isNotEmpty() && rest.isNotEmpty()) {
                                item(key = "section-rest") {
                                    SectionLabel("Lainnya", Modifier.padding(start = 4.dp, top = 6.dp))
                                }
                            }
                            items(rest, key = { it.id }) { conversation ->
                                ConversationRow(
                                    conversation,
                                    state.modes[conversation.id],
                                    state.previews[conversation.id],
                                    onClick = { onOpen(conversation) },
                                    onLongClick = { menuFor = conversation },
                                )
                            }
                            item { Spacer(Modifier.height(10.dp)) }
                        }
                    }
                }
            }
        }

        menuFor?.let { conversation ->
            ConversationActionsSheet(
                conversation = conversation,
                onOpen = { menuFor = null; onOpen(conversation) },
                onRename = { menuFor = null; renameFor = conversation },
                onSandboxAction = { action -> menuFor = null; onSandboxAction(conversation, action) },
                onToggleShare = { menuFor = null; onToggleShare(conversation) },
                onDelete = { menuFor = null; onDelete(conversation) },
                onDismiss = { menuFor = null },
            )
        }
        renameFor?.let { conversation ->
            RenameDialog(
                current = conversation.title.orEmpty(),
                onConfirm = { title -> onRename(conversation, title); renameFor = null },
                onDismiss = { renameFor = null },
            )
        }

        Box(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp),
        ) {
            GradientButton(
                text = "Percakapan baru",
                onClick = onNew,
                icon = Icons.Outlined.Add,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun ConversationListPane(
    state: UiState,
    onOpen: (Conversation) -> Unit,
    onNew: () -> Unit,
    onSettings: () -> Unit,
    onSearch: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxHeight().background(Obsidian2)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Curhato", color = Mist, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            AuroraIconButton(Icons.Outlined.Settings, "Pengaturan", onSettings)
            AuroraIconButton(Icons.Outlined.Add, "Percakapan baru", onNew, tint = AuroraTeal)
        }
        OutlinedTextField(
            value = state.search,
            onValueChange = onSearch,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            singleLine = true,
            placeholder = { Text("Cari percakapan…", color = MistFaint, fontSize = 12.5.sp) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = MistFaint, modifier = Modifier.size(16.dp)) },
            colors = fieldColors(),
        )
        HorizontalDivider(color = Hairline, modifier = Modifier.padding(vertical = 4.dp))
        if (state.conversations.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (state.conversationsLoading) "Menyinkronkan…" else "Belum ada percakapan", color = MistFaint, fontSize = 12.5.sp)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.conversations, key = { it.id }) { conversation ->
                    ConversationRow(
                        conversation = conversation,
                        mode = state.modes[conversation.id],
                        preview = state.previews[conversation.id],
                        onClick = { onOpen(conversation) },
                        onLongClick = {},
                    )
                }
                item { Spacer(Modifier.height(10.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    conversation: Conversation,
    mode: String?,
    preview: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val running = isActiveConversationStatus(conversation.sandboxStatus)
    val status = if (running) conversation.sandboxStatus else conversation.executionStatus ?: conversation.sandboxStatus
    GlassCard(
        Modifier.fillMaxWidth().combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick),
        padding = PaddingValues(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        conversation.title?.takeIf { it.isNotBlank() } ?: "Tanpa judul",
                        color = Mist,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (conversation.isPublic == true) {
                        Spacer(Modifier.width(6.dp))
                        Pill("dibagikan", AuroraAmber)
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    listOfNotNull(
                        conversation.selectedRepository,
                        conversation.selectedBranch,
                    ).joinToString(" · ").ifBlank { humanStatus(status) },
                    color = MistFaint,
                    fontFamily = MonoFamily,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!preview.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        preview,
                        color = MistDim,
                        fontSize = 12.sp,
                        fontFamily = if (preview.startsWith("❯")) MonoFamily else null,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(7.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill(humanStatus(status), statusColor(status), dot = running)
                    if (mode != null) {
                        Spacer(Modifier.width(5.dp))
                        Pill(
                            if (mode == "plan") "plan" else "code",
                            if (mode == "plan") AuroraViolet else AuroraTeal,
                        )
                    }
                    if ((conversation.metrics?.accumulatedCost ?: 0.0) > 0.0) {
                        Spacer(Modifier.width(5.dp))
                        Pill(formatCost(conversation.metrics?.accumulatedCost), MistFaint)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(relativeTime(conversation.updatedAt), color = MistFaint, fontSize = 11.5.sp)
                }
            }
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MistFaint, modifier = Modifier.size(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LaunchSheet(
    state: UiState,
    vm: CurhatoViewModel,
) {
    val form = state.launch
    var repoFocused by remember { mutableStateOf(false) }
    var branchFocused by remember { mutableStateOf(false) }
    var modelOpen by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = vm::closeLaunch,
        containerColor = Obsidian2,
        contentColor = Mist,
        dragHandle = { BottomSheetDefaults.DragHandle(color = HairlineStrong) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
        ) {
            SectionLabel("Launch pad")
            Spacer(Modifier.height(6.dp))
            Text("Apa yang harus dibangun?", fontFamily = DisplayFamily, fontSize = 30.sp, color = Mist)
            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = form.prompt,
                onValueChange = vm::setPrompt,
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                maxLines = 8,
                placeholder = { Text("Contoh: Tambahkan endpoint health + test, lalu buat branch…") },
                colors = fieldColors(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = form.title,
                onValueChange = vm::setTitle,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Judul (opsional)") },
                colors = fieldColors(),
            )

            Spacer(Modifier.height(14.dp))
            SectionLabel("Mode")
            Spacer(Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeOption(
                    title = "Plan",
                    subtitle = "Baca kode + tulis PLAN.md",
                    selected = form.agentType == "plan",
                    modifier = Modifier.weight(1f),
                ) { vm.setAgentType("plan") }
                ModeOption(
                    title = "Code",
                    subtitle = "Terminal + edit source",
                    selected = form.agentType != "plan",
                    modifier = Modifier.weight(1f),
                ) { vm.setAgentType("default") }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                "Plan bersifat read-only untuk source. Mode dipilih saat percakapan dibuat dan tidak bisa diubah di tengah percakapan.",
                color = MistFaint,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
            )

            Spacer(Modifier.height(14.dp))
            SectionLabel("Repository")
            Spacer(Modifier.height(5.dp))
            OutlinedTextField(
                value = form.repoQuery,
                onValueChange = vm::setRepo,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { repoFocused = it.isFocused },
                singleLine = true,
                placeholder = { Text("owner/repo (opsional)") },
                trailingIcon = {
                    if (form.loadingRepos) CircularProgressIndicator(Modifier.size(16.dp), color = AuroraTeal, strokeWidth = 2.dp)
                },
                colors = fieldColors(),
            )
            if (repoFocused && form.repos.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                RepoSuggestions(form.repos.take(6)) { repo ->
                    vm.selectRepo(repo)
                    repoFocused = false
                }
            }

            Spacer(Modifier.height(12.dp))
            SectionLabel("Branch")
            Spacer(Modifier.height(5.dp))
            OutlinedTextField(
                value = form.branchQuery,
                onValueChange = vm::setBranch,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { branchFocused = it.isFocused },
                singleLine = true,
                placeholder = { Text(if (form.repo.isBlank()) "pilih repo dulu" else "main") },
                trailingIcon = {
                    if (form.loadingBranches) CircularProgressIndicator(Modifier.size(16.dp), color = AuroraTeal, strokeWidth = 2.dp)
                },
                colors = fieldColors(),
            )
            if (branchFocused && form.branches.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                BranchSuggestions(form.branches.take(6)) { branch ->
                    vm.selectBranch(branch)
                    branchFocused = false
                }
            }

            Spacer(Modifier.height(12.dp))
            SectionLabel("Model")
            Spacer(Modifier.height(5.dp))
            Box(Modifier.fillMaxWidth()) {
                GlassCard(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { modelOpen = true },
                    padding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            form.model.ifBlank { "Default server" },
                            color = if (form.model.isBlank()) MistFaint else Mist,
                            fontFamily = MonoFamily,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (form.loadingModels) {
                            CircularProgressIndicator(Modifier.size(14.dp), color = AuroraTeal, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, tint = MistFaint)
                        }
                    }
                }
                DropdownMenu(
                    expanded = modelOpen,
                    onDismissRequest = { modelOpen = false },
                    modifier = Modifier.background(Obsidian3),
                ) {
                    DropdownMenuItem(
                        text = { Text("Default server", color = MistDim) },
                        onClick = {
                            vm.setModel("")
                            modelOpen = false
                        },
                    )
                    form.models.forEach { model: LlmModel ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(model.id, color = Mist, fontFamily = MonoFamily, fontSize = 12.5.sp)
                                    if (model.free) Text("gratis", color = AuroraGreen, fontSize = 11.sp)
                                }
                            },
                            onClick = {
                                vm.selectModel(model)
                                modelOpen = false
                            },
                        )
                    }
                }
            }

            if (state.error != null) {
                Spacer(Modifier.height(10.dp))
                Text(state.error, color = AuroraRose, fontSize = 12.5.sp, lineHeight = 17.sp)
            }

            Spacer(Modifier.height(20.dp))
            GradientButton(
                text = "Jalankan agent",
                onClick = vm::launch,
                enabled = form.prompt.isNotBlank(),
                loading = state.busy == "launch",
                icon = Icons.Outlined.AutoAwesome,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Sandbox nyata dan berbayar. Hentikan atau hapus percakapan yang tidak dipakai.",
                color = MistFaint,
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
            )
        }
    }
}

@Composable
private fun ModeOption(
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
            .padding(11.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    color = if (selected) Mist else MistDim,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                if (selected) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = AuroraTeal, modifier = Modifier.size(14.dp))
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = MistFaint, fontSize = 11.5.sp, lineHeight = 13.sp)
        }
    }
}

@Composable
private fun RepoSuggestions(repos: List<Repository>, onPick: (Repository) -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
        repos.forEach { repo ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { onPick(repo) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Folder, contentDescription = null, tint = AuroraTeal.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(8.dp))
                Text(repo.fullName, color = Mist, fontFamily = MonoFamily, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                if (repo.mainBranch != null) Text(repo.mainBranch, color = MistFaint, fontSize = 11.5.sp)
            }
        }
    }
}

@Composable
private fun BranchSuggestions(branches: List<Branch>, onPick: (Branch) -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(vertical = 4.dp)) {
        branches.forEach { branch ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { onPick(branch) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.AccountTree, contentDescription = null, tint = AuroraViolet.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(8.dp))
                Text(branch.name, color = Mist, fontFamily = MonoFamily, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                if (branch.protected) Text("terlindungi", color = AuroraAmber, fontSize = 11.sp)
            }
        }
    }
}
