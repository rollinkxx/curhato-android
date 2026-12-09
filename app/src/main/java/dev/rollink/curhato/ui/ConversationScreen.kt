package dev.rollink.curhato.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rollink.curhato.Connection
import dev.rollink.curhato.CurhatoViewModel
import dev.rollink.curhato.UiState
import dev.rollink.curhato.data.DraftStore
import dev.rollink.curhato.data.ActionItem
import dev.rollink.curhato.data.ActionStatus
import dev.rollink.curhato.data.ErrorItem
import dev.rollink.curhato.data.ImageAttach
import dev.rollink.curhato.data.MessageItem
import dev.rollink.curhato.data.Role
import dev.rollink.curhato.data.StatusItem
import dev.rollink.curhato.data.TimelineItem
import dev.rollink.curhato.data.formatCost
import dev.rollink.curhato.data.humanStatus
import dev.rollink.curhato.data.relativeTime
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(state: UiState, vm: CurhatoViewModel, modifier: Modifier = Modifier) {
    val active = state.active
    if (active == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = AuroraTeal)
        }
        return
    }

    val context = LocalContext.current
    var viewer by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var deleteOpen by remember { mutableStateOf(false) }
    var renameValue by remember { mutableStateOf(active.title ?: "") }

    val haptic = LocalHapticFeedback.current
    var lastHapticId by remember { mutableStateOf<String?>(state.timeline.lastOrNull { it is ActionItem }?.id) }
    val latestFinishedAction = state.timeline.lastOrNull {
        it is ActionItem && it.status != ActionStatus.PENDING
    } as? ActionItem
    LaunchedEffect(latestFinishedAction?.id, latestFinishedAction?.status) {
        val action = latestFinishedAction ?: return@LaunchedEffect
        if (action.id == lastHapticId) return@LaunchedEffect
        lastHapticId = action.id
        if (state.hapticsEnabled) {
            haptic.performHapticFeedback(
                if (action.status == ActionStatus.ERROR) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove,
            )
        }
    }

    val listState = rememberSaveable(active.id, saver = LazyListState.Saver) { LazyListState() }
    var initialJumpDone by rememberSaveable(active.id) { mutableStateOf(false) }
    var hasNewMessages by rememberSaveable(active.id) { mutableStateOf(false) }
    var lastItemId by remember(active.id) { mutableStateOf<String?>(null) }
    var forceScroll by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val window = TimelineWindow(state.hasOlder, state.timeline.size, state.streamingText.isNotBlank())
    LaunchedEffect(active.id, state.timelineLoading) {
        if (state.timelineLoading && state.timeline.isEmpty()) {
            initialJumpDone = false
            hasNewMessages = false
            lastItemId = null
        }
    }
    LaunchedEffect(active.id, state.timeline.size, state.hasOlder, state.streamingText.length) {
        if (state.timeline.isEmpty()) return@LaunchedEffect
        val lastId = state.timeline.lastOrNull()?.id
        if (!initialJumpDone) {
            listState.scrollToItem(window.lastItemIndex)
            initialJumpDone = true
            lastItemId = lastId
            return@LaunchedEffect
        }
        if (forceScroll) {
            listState.animateScrollToItem(window.lastItemIndex)
            hasNewMessages = false
            forceScroll = false
            lastItemId = lastId
            return@LaunchedEffect
        }
        val appended = lastId != null && lastId != lastItemId
        if (appended || state.streamingText.isNotBlank()) {
            val info = listState.layoutInfo
            val near = isNearBottom(info.visibleItemsInfo.lastOrNull()?.index ?: 0, info.totalItemsCount)
            if (near) {
                listState.animateScrollToItem(window.lastItemIndex)
                hasNewMessages = false
            } else {
                hasNewMessages = true
            }
        }
        lastItemId = lastId
    }
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            isNearBottom(info.visibleItemsInfo.lastOrNull()?.index ?: 0, info.totalItemsCount)
        }.collect { near -> if (near) hasNewMessages = false }
    }

    Column(
        modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AuroraIconButton(Icons.Outlined.ArrowBack, "Kembali", vm::back)
            Column(Modifier.weight(1f)) {
                Text(
                    active.title?.takeIf { it.isNotBlank() } ?: "Percakapan",
                    color = Mist,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(state.execution ?: state.sandbox, 5.dp)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        listOfNotNull(
                            humanStatus(state.sandbox),
                            state.activeMode?.let { if (it == "plan") "plan" else "code" },
                            active.selectedRepository ?: active.llmModel,
                        ).joinToString(" · "),
                        color = MistFaint,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box {
                AuroraIconButton(Icons.Outlined.MoreVert, "Menu", { menuOpen = true })
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    modifier = Modifier.background(Obsidian3),
                ) {
                    MenuAction(Icons.Outlined.Article, "Inspector") {
                        menuOpen = false
                        vm.openInspector(0)
                    }
                    MenuAction(Icons.Outlined.Difference, "Perubahan") {
                        menuOpen = false
                        vm.openChanges()
                    }
                    active.prNumbers.firstOrNull()?.let { number ->
                        MenuAction(Icons.Outlined.OpenInNew, "Buka PR #$number") {
                            menuOpen = false
                            val repo = active.selectedRepository
                            if (repo != null) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$repo/pull/$number")),
                                    )
                                }
                            }
                        }
                    }
                    MenuAction(Icons.Outlined.Edit, "Ganti nama") {
                        menuOpen = false
                        renameValue = active.title ?: ""
                        renameOpen = true
                    }
                    MenuAction(
                        Icons.Outlined.Share,
                        if (active.isPublic == true) "Jadikan privat" else "Bagikan",
                    ) {
                        menuOpen = false
                        vm.toggleShare()
                    }
                    MenuAction(Icons.Outlined.Download, "Unduh trajectory") {
                        menuOpen = false
                        vm.downloadTrajectory()
                    }
                    MenuAction(
                        if (state.sandbox == "PAUSED") Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                        if (state.sandbox == "PAUSED") "Bangunkan sandbox" else "Pause sandbox",
                    ) {
                        menuOpen = false
                        vm.sandboxAction(if (state.sandbox == "PAUSED") "resume" else "pause")
                    }
                    MenuAction(
                        if (state.execution == "paused") Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                        if (state.execution == "paused") "Lanjutkan percakapan" else "Pause percakapan",
                    ) {
                        menuOpen = false
                        vm.conversationAction(if (state.execution == "paused") "run" else "pause")
                    }
                    HorizontalDivider(color = Hairline)
                    MenuAction(Icons.Outlined.Delete, "Hapus percakapan", danger = true) {
                        menuOpen = false
                        deleteOpen = true
                    }
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // One primary status; "Running" already lives in the header, and the
            // transport state only matters when it is not online.
            val primary = state.sandbox ?: state.execution
            if (primary != null && !primary.equals("RUNNING", ignoreCase = true)) {
                Pill(humanStatus(primary), statusColor(primary), dot = true)
                Spacer(Modifier.width(5.dp))
            }
            if (state.steps > 0) {
                Pill("${state.steps} langkah", AuroraViolet)
                Spacer(Modifier.width(5.dp))
            }
            if ((active.metrics?.accumulatedCost ?: 0.0) > 0.0) {
                Pill(formatCost(active.metrics?.accumulatedCost), MistFaint)
                Spacer(Modifier.width(5.dp))
            }
            if (state.connection != Connection.LIVE) {
                Pill(connectionLabel(state.connection), connectionColor(state.connection), dot = true)
            }
            Spacer(Modifier.width(8.dp))
            SmallAction(Icons.Outlined.Article, "Inspector") { vm.openInspector(0) }
            SmallAction(
                if (state.sandbox == "PAUSED") Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                if (state.sandbox == "PAUSED") "Bangunkan sandbox" else "Pause sandbox",
            ) { vm.sandboxAction(if (state.sandbox == "PAUSED") "resume" else "pause") }
            SmallAction(Icons.Outlined.Share, "Bagikan") { vm.toggleShare() }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(Brush.verticalGradient(listOf(Obsidian, Obsidian.copy(alpha = 0f)))),
        )

        if (state.sandbox == "PAUSED") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(AuroraAmber.copy(alpha = 0.07f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.PauseCircle, contentDescription = null, tint = AuroraAmber, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(7.dp))
                Text("Sandbox dijeda — kirim pesan akan membangunkan sandbox.", color = AuroraAmber, fontSize = 12.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.sandboxAction("resume") }) {
                    Text("Bangunkan", color = AuroraAmber, fontSize = 12.sp)
                }
            }
        } else if (state.sandbox == "STARTING") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(AuroraViolet.copy(alpha = 0.06f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(Modifier.size(13.dp), color = AuroraViolet, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Sandbox sedang menyala; pesan dikirim setelah siap.", color = AuroraViolet, fontSize = 12.sp)
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.timelineLoading && state.timeline.isEmpty() -> {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        ThinkingOrb(
                            56.dp,
                            active = state.execution == "running",
                            tone = if (state.execution == "error") AuroraRose else AuroraTeal,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("Memuat event…", color = MistFaint, fontSize = 12.5.sp)
                    }
                }
                state.timeline.isEmpty() -> {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        EmptyState(
                            icon = Icons.Outlined.Forum,
                            title = "Menunggu event pertama",
                            description = "Kirim pesan di bawah. Pikiran dan tool call agent akan muncul di sini.",
                        )
                    }
                }
                else -> {
                    PullToRefreshBox(
                        isRefreshing = state.timelineLoading,
                        onRefresh = vm::refreshActive,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (state.hasOlder) {
                            item {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    TextButton(onClick = vm::loadOlder) {
                                        Text("Muat event lebih awal", color = AuroraTeal, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        items(state.timeline, key = { it.id }) { item ->
                            Box(
                                Modifier.animateItem(
                                    fadeInSpec = tween(180),
                                    placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    fadeOutSpec = tween(120),
                                ),
                            ) { TimelineRow(item) { message, index -> viewer = message.images to index } }
                        }
                        if (state.streamingText.isNotBlank()) {
                            item(key = "streaming") {
                                Box(Modifier.animateItem()) {
                                TimelineRow(
                                    MessageItem(
                                        id = "streaming",
                                        timestamp = "",
                                        role = Role.AGENT,
                                        text = state.streamingText,
                                    ),
                                )
                                }
                            }
                        }
                        item { Spacer(Modifier.height(4.dp)) }
                    }
                    }
                }
            }
            val newMessageAlpha by animateFloatAsState(
                targetValue = if (hasNewMessages) 1f else 0f,
                animationSpec = tween(160),
                label = "new-message-pill",
            )
            if (newMessageAlpha > 0.01f) {
                Button(
                    onClick = {
                        scope.launch {
                            listState.animateScrollToItem(window.lastItemIndex)
                            hasNewMessages = false
                        }
                    },
                    enabled = hasNewMessages,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .graphicsLayer {
                            alpha = newMessageAlpha
                            scaleX = 0.9f + 0.1f * newMessageAlpha
                            scaleY = 0.9f + 0.1f * newMessageAlpha
                        }
                        .padding(bottom = 10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AuroraTeal, contentColor = OnAccent),
                ) {
                    Icon(Icons.Outlined.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pesan baru", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        ComposerBar(
            state,
            onSend = { text, images ->
                forceScroll = true
                vm.send(text, images)
            },
            onStop = vm::stop,
        )
    }

    viewer?.let { (urls, index) ->
        Dialog(
            onDismissRequest = { viewer = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            ImageViewer(urls, index) { viewer = null }
        }
    }

    if (renameOpen) {
        AlertDialog(
            onDismissRequest = { renameOpen = false },
            containerColor = Obsidian2,
            titleContentColor = Mist,
            textContentColor = MistDim,
            title = { Text("Ganti nama", fontFamily = DisplayFamily, fontSize = 24.sp) },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    singleLine = true,
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.rename(renameValue)
                        renameOpen = false
                    },
                ) { Text("Simpan", color = AuroraTeal) }
            },
            dismissButton = {
                TextButton(onClick = { renameOpen = false }) { Text("Batal", color = MistDim) }
            },
        )
    }

    if (deleteOpen) {
        AlertDialog(
            onDismissRequest = { deleteOpen = false },
            containerColor = Obsidian2,
            titleContentColor = Mist,
            textContentColor = MistDim,
            title = { Text("Hapus percakapan?", fontFamily = DisplayFamily, fontSize = 24.sp) },
            text = { Text("Percakapan dan sandbox-nya akan dihapus dari OpenHands. Tindakan ini tidak bisa dibatalkan.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteOpen = false
                        vm.deleteActive()
                    },
                ) { Text("Hapus", color = AuroraRose) }
            },
            dismissButton = {
                TextButton(onClick = { deleteOpen = false }) { Text("Batal", color = MistDim) }
            },
        )
    }
}

@Composable
private fun MenuAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(label, color = if (danger) AuroraRose else MistDim, fontSize = 13.5.sp) },
        leadingIcon = {
            Icon(icon, contentDescription = null, tint = if (danger) AuroraRose else MistFaint, modifier = Modifier.size(17.dp))
        },
        onClick = onClick,
    )
}

@Composable
private fun SmallAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = MistFaint, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun TimelineRow(item: TimelineItem, onImageClick: (MessageItem, Int) -> Unit = { _, _ -> }) {
    val hairline = Hairline
    val nodeColor = when (item) {
        is MessageItem -> if (item.role == Role.USER) AuroraTeal else AuroraViolet
        is ActionItem -> when (item.status) {
            ActionStatus.PENDING -> AuroraViolet
            ActionStatus.DONE -> AuroraGreen
            ActionStatus.ERROR -> AuroraRose
        }
        is StatusItem -> MistFaint
        is ErrorItem -> AuroraRose
    }
    Row(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val x = 8.dp.toPx()
                drawLine(hairline, Offset(x, -5.dp.toPx()), Offset(x, size.height + 5.dp.toPx()), strokeWidth = 1.5f)
                drawCircle(nodeColor, radius = 4.dp.toPx(), center = Offset(x, 18.dp.toPx()))
            },
    ) {
        Spacer(Modifier.width(22.dp))
        Box(Modifier.weight(1f)) {
            when (item) {
                is MessageItem -> MessageView(item) { index -> onImageClick(item, index) }
                is ActionItem -> ActionCardView(item)
                is StatusItem -> Text(
                    humanStatus(item.status).uppercase(),
                    color = MistFaint,
                    fontSize = 11.sp,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
                is ErrorItem -> ErrorView(item)
            }
        }
    }
}

@Composable
private fun MessageView(item: MessageItem, onImageClick: (Int) -> Unit = {}) {
    val user = item.role == Role.USER
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (user) Alignment.End else Alignment.Start,
    ) {
        Text(
            if (user) "ANDA" else "AGENT",
            color = if (user) MistFaint else AuroraTeal.copy(alpha = 0.75f),
            fontSize = 11.sp,
            letterSpacing = 1.6.sp,
            modifier = Modifier.padding(bottom = 3.dp, start = 2.dp, end = 2.dp),
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = if (user) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Top,
        ) {
            if (!user) {
                Box(
                    Modifier
                        .padding(top = 3.dp, end = 8.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(AuroraTeal, AuroraViolet))),
                )
            }
            val bubble = RoundedCornerShape(16.dp)
            Box(
                if (user) {
                    Modifier
                        .widthIn(max = 320.dp)
                        .clip(bubble)
                        .background(AuroraTeal.copy(alpha = 0.08f))
                        .border(1.dp, AuroraTeal.copy(alpha = 0.22f), bubble)
                        .padding(horizontal = 13.dp, vertical = 10.dp)
                } else {
                    Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 2.dp)
                },
            ) {
                Column {
                    if (item.images.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            item.images.forEachIndexed { index, url ->
                                MessageImage(url) { onImageClick(index) }
                            }
                        }
                    }
                    if (item.text.isNotBlank()) {
                        if (item.images.isNotEmpty()) Spacer(Modifier.height(6.dp))
                        MarkdownText(item.text, color = if (user) Mist else MistDim)
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageImage(url: String, onClick: () -> Unit = {}) {
    val (bitmap, failed) = rememberImageBitmap(url)
    val image = bitmap
    if (image != null) {
        val ratio = image.width.toFloat() / image.height.coerceAtLeast(1)
        val width = if (ratio >= 1f) 260.dp else (260f * ratio).dp
        val height = if (ratio >= 1f) (260f / ratio).dp else 260.dp
        Image(
            bitmap = image.asImageBitmap(),
            contentDescription = "Lampiran gambar",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .width(width)
                .height(height)
                .clip(RoundedCornerShape(10.dp))
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
        )
    } else {
        Box(
            Modifier
                .size(160.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Obsidian2)
                .border(1.dp, Hairline, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (failed) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.BrokenImage, contentDescription = null, tint = MistFaint, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(4.dp))
                    Text("Gambar tidak bisa dimuat", color = MistFaint, fontSize = 11.sp)
                }
            } else {
                CircularProgressIndicator(Modifier.size(18.dp), color = AuroraTeal, strokeWidth = 2.dp)
            }
        }
    }
}

@Composable
private fun ErrorView(item: ErrorItem) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AuroraRose.copy(alpha = 0.07f))
            .border(1.dp, AuroraRose.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = AuroraRose, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(item.title, color = AuroraRose, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(4.dp))
        Text(item.detail, color = MistDim, fontSize = 12.5.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun ActionCardView(item: ActionItem) {
    var expanded by rememberSaveable(item.id) { mutableStateOf(item.isError) }
    var thoughtOpen by rememberSaveable(item.id) { mutableStateOf(false) }
    LaunchedEffect(item.isError) { if (item.isError) expanded = true }
    val risk = item.risk
    val accentTarget = when (item.status) {
        ActionStatus.PENDING -> AuroraViolet
        ActionStatus.DONE -> AuroraGreen
        ActionStatus.ERROR -> AuroraRose
    }
    val accent by animateColorAsState(accentTarget, tween(320), label = "action-accent")
    val shape = RoundedCornerShape(12.dp)
    val preview = actionPreview(item)
    Column(
        Modifier
            .fillMaxWidth()
            .animateContentSize()
            .cardElevation(shape, 3.dp)
            .clip(shape)
            .background(Glass)
            .border(1.dp, if (item.isError) AuroraRose.copy(alpha = 0.35f) else Hairline, shape)
            .drawBehind {
                val bar = 3.dp.toPx()
                drawRoundRect(
                    color = accent,
                    size = Size(bar, size.height),
                    cornerRadius = CornerRadius(bar / 2f),
                )
            },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = androidx.compose.ui.semantics.Role.Button) { expanded = !expanded }
                .padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(actionIcon(item.actionKind), contentDescription = null, tint = AuroraTeal.copy(alpha = 0.85f), modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, color = Mist, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!expanded && preview != null) {
                    Text(
                        preview,
                        color = MistFaint,
                        fontFamily = MonoFamily,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (shouldShowRiskPill(risk) && risk != null) {
                Pill(risk, if (risk.uppercase() == "HIGH") AuroraRose else AuroraAmber)
                Spacer(Modifier.width(6.dp))
            }
            if (item.status == ActionStatus.PENDING) {
                CircularProgressIndicator(Modifier.size(13.dp), color = AuroraViolet, strokeWidth = 2.dp)
                Spacer(Modifier.width(4.dp))
            }
            Icon(
                if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Tutup detail" else "Buka detail",
                tint = MistFaint,
                modifier = Modifier.size(18.dp),
            )
        }

        if (expanded) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 10.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val thought = item.thought
                if (!thought.isNullOrBlank() && !item.actionKind.startsWith("Think")) {
                    SectionCaption("Penalaran")
                    Text(
                        thought,
                        color = MistFaint,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        maxLines = if (thoughtOpen) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (thought.length > 120) {
                        Text(
                            if (thoughtOpen) "Ringkas" else "Selengkapnya",
                            color = AuroraTeal,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .heightIn(min = 32.dp)
                                .clickable(role = androidx.compose.ui.semantics.Role.Button) { thoughtOpen = !thoughtOpen }
                                .padding(vertical = 6.dp),
                        )
                    }
                }
                ActionBody(item)
            }
        }
    }
}

/** One-line hint shown while a tool card is collapsed, so the row is never anonymous. */
private fun actionPreview(item: ActionItem): String? = when {
    item.actionKind.startsWith("Terminal") -> item.action.str("command")?.let { "❯ $it" }
    item.actionKind.startsWith("FileEditor") -> item.action.str("path")
    item.actionKind.startsWith("Think") -> (item.action.str("thought") ?: item.thought)?.lineSequence()?.firstOrNull()
    else -> null
}

@Composable
private fun SectionCaption(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        color = MistFaint,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.4.sp,
    )
}

@Composable
private fun ActionBody(item: ActionItem) {
    val clipboard = LocalClipboardManager.current
    val obsText = item.observationText
    when {
        item.actionKind.startsWith("Terminal") -> {
            val command = item.action.str("command")
            val exit = item.observation.str("exit_code")
                ?: (item.observation?.get("metadata") as? JsonObject)?.str("exit_code")
                ?: item.observation.str("return_code")
            if (!exit.isNullOrBlank()) {
                Pill(
                    if (exit == "0") "exit 0" else "exit $exit",
                    if (exit == "0") AuroraGreen else AuroraRose,
                )
            }
            if (!command.isNullOrBlank()) {
                SectionCaption("Perintah")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Obsidian2)
                        .border(1.dp, Hairline, RoundedCornerShape(8.dp))
                        .padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "❯ $command",
                        color = AuroraTeal,
                        fontFamily = MonoFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.weight(1f),
                    )
                    AuroraIconButton(
                        Icons.Outlined.ContentCopy,
                        "Salin perintah",
                        { clipboard.setText(AnnotatedString(command)) },
                    )
                }
            }
            if (!obsText.isNullOrBlank()) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionCaption("Output", Modifier.weight(1f))
                    AuroraIconButton(
                        Icons.Outlined.ContentCopy,
                        "Salin output",
                        { clipboard.setText(AnnotatedString(obsText)) },
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Obsidian2.copy(alpha = 0.75f))
                        .border(1.dp, Hairline, RoundedCornerShape(8.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(8.dp),
                ) {
                    AnsiText(obsText)
                }
            }
        }

        item.actionKind.startsWith("FileEditor") -> {
            val path = item.action.str("path")
            if (!path.isNullOrBlank()) {
                Text(path, color = AuroraViolet, fontFamily = MonoFamily, fontSize = 12.sp)
            }
            val oldText = item.observation.str("old_content") ?: item.action.str("old_str") ?: ""
            val newText = item.observation.str("new_content") ?: item.action.str("file_text") ?: item.action.str("new_str") ?: ""
            if (oldText.isNotBlank() || newText.isNotBlank()) {
                SectionCaption("Perubahan")
                DiffView(oldText, newText, path)
            } else if (!obsText.isNullOrBlank()) {
                CodeSurface(obsText)
            }
        }

        item.actionKind.startsWith("TaskTracker") -> {
            TaskList(item)
        }

        item.actionKind.startsWith("Think") -> {
            Text(
                item.action.str("thought") ?: item.thought ?: "Berpikir…",
                color = MistDim,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
        }

        item.actionKind.startsWith("Finish") -> {
            Text(
                item.action.str("message") ?: obsText ?: "Selesai.",
                color = Mist,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
        }

        !obsText.isNullOrBlank() -> {
            if (item.actionKind.startsWith("Browser")) {
                Text(obsText, color = MistDim, fontSize = 12.5.sp, lineHeight = 17.sp)
            } else {
                CodeSurface(obsText)
            }
        }
    }
}

@Composable
private fun TaskList(item: ActionItem) {
    val tasks = (item.observation?.get("task_list") ?: item.action?.get("task_list")) as? JsonArray
    if (tasks.isNullOrEmpty()) {
        Text("Tidak ada tugas.", color = MistFaint, fontSize = 12.sp)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        tasks.forEach { element ->
            val obj = element as? JsonObject ?: return@forEach
            val status = (obj["status"] as? JsonPrimitive)?.contentOrNull?.lowercase() ?: "todo"
            val done = status.contains("done") || status.contains("complete")
            val active = status.contains("progress") || status.contains("doing")
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    when {
                        done -> Icons.Outlined.CheckCircle
                        active -> Icons.Outlined.Pending
                        else -> Icons.Outlined.RadioButtonUnchecked
                    },
                    contentDescription = null,
                    tint = when {
                        done -> AuroraGreen
                        active -> AuroraAmber
                        else -> MistFaint
                    },
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        (obj["title"] as? JsonPrimitive)?.contentOrNull ?: "Tugas",
                        color = if (done) MistFaint else MistDim,
                        fontSize = 12.5.sp,
                    )
                    (obj["notes"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let {
                        Text(it, color = MistFaint, fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposerBar(state: UiState, onSend: (String, List<String>) -> Unit, onStop: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val draftKey = state.active?.id
    var text by rememberSaveable(draftKey) {
        mutableStateOf(draftKey?.let { DraftStore.load(context, it) } ?: "")
    }
    LaunchedEffect(draftKey, text) {
        if (draftKey != null) DraftStore.save(context, draftKey, text)
    }
    var draft by remember { mutableStateOf(ComposerDraft()) }
    val current = draft.copy(text = text)
    val sandboxHint = when (state.sandbox) {
        "STARTING" -> "Sandbox sedang menyala; pesan dikirim setelah siap."
        "PAUSED" -> "Sandbox dijeda; kirim pesan akan membangunkan sandbox."
        "MISSING", "ERROR" -> "Sandbox tidak tersedia; kirim akan mencoba memulihkan."
        else -> null
    }
    val running = state.execution == "running"
    val sending = state.busy == "send"
    val canSend = current.canSend(sending)

    fun addUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val remaining = (4 - draft.attachments.size).coerceAtLeast(0)
        if (remaining == 0) {
            draft = draft.copy(error = "Maksimal 4 gambar.")
            return
        }
        draft = draft.copy(processing = true, error = null)
        scope.launch {
            val loaded = mutableListOf<AttachmentDraft>()
            var failure: String? = null
            for (uri in uris.take(remaining)) {
                withContext(Dispatchers.IO) { ImageAttach.readDataUri(context, uri) }
                    .onSuccess { loaded += AttachmentDraft(uri.toString(), it) }
                    .onFailure { failure = it.message ?: "Gagal membaca gambar." }
            }
            var next = draft.copy(processing = false)
            failure?.let { next = next.copy(error = it) }
            next = next.withAttachments(loaded)
            if (uris.size > remaining) {
                next = next.copy(error = "Maksimal 4 gambar; ${uris.size - remaining} diabaikan.")
            }
            draft = next
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)) { uris ->
        addUris(uris)
    }
    fun submit() {
        if (!canSend) return
        onSend(text, draft.attachments.map { it.dataUri })
        text = ""
        draftKey?.let { DraftStore.save(context, it, "") }
        draft = draft.cleared()
    }

    Column(
        Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        if (draft.attachments.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                draft.attachments.forEach { attachment ->
                    Box {
                        var preview by remember(attachment.dataUri) { mutableStateOf<Bitmap?>(null) }
                        LaunchedEffect(attachment.dataUri) {
                            preview = withContext(Dispatchers.IO) { ImageAttach.previewDataUri(attachment.dataUri) }
                        }
                        val previewImage = preview
                        if (previewImage != null) {
                            Image(
                                bitmap = previewImage.asImageBitmap(),
                                contentDescription = "Lampiran gambar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(54.dp).clip(RoundedCornerShape(8.dp)),
                            )
                        } else {
                            Column(
                                Modifier.size(54.dp).clip(RoundedCornerShape(8.dp)).background(GlassStrong),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    Icons.Outlined.BrokenImage,
                                    contentDescription = "Preview tidak tersedia",
                                    tint = MistFaint,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text("Preview", color = MistFaint, fontSize = 11.5.sp)
                            }
                        }
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .size(44.dp)
                                .clickable(role = androidx.compose.ui.semantics.Role.Button) { draft = draft.withoutAttachment(attachment.uri) },
                            contentAlignment = Alignment.TopEnd,
                        ) {
                            Box(
                                Modifier.size(20.dp).clip(CircleShape).background(Obsidian),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = "Hapus gambar", tint = Mist, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                }
            }
        }
        draft.error?.let {
            Text(it, color = AuroraRose, fontSize = 11.5.sp, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        }
        Row(verticalAlignment = Alignment.Bottom) {
            AuroraIconButton(
                icon = Icons.Outlined.Image,
                label = "Lampirkan gambar",
                onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                enabled = !draft.processing && draft.attachments.size < 4,
                modifier = Modifier.padding(end = 4.dp),
            )
            if (draft.processing) {
                CircularProgressIndicator(Modifier.size(16.dp).padding(end = 4.dp), color = AuroraTeal, strokeWidth = 2.dp)
            }
            MessageField(
                value = text,
                onValueChange = { text = it },
                onSend = { submit() },
                enabled = true,
                placeholder = "Tulis pesan ke agent…",
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            val actionSource = remember { MutableInteractionSource() }
            val pressed by actionSource.collectIsPressedAsState()
            val actionScale by animateFloatAsState(
                targetValue = if (pressed) 0.92f else 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "composer-press",
            )
            Crossfade(targetState = running, animationSpec = tween(180), label = "composer-action") { stopping ->
                if (stopping) {
                    Box(
                        Modifier
                            .size(50.dp)
                            .scale(actionScale)
                            .clip(CircleShape)
                            .background(AuroraRose.copy(alpha = 0.14f))
                            .border(1.dp, AuroraRose.copy(alpha = 0.4f), CircleShape)
                            .clickable(
                                role = androidx.compose.ui.semantics.Role.Button,
                                interactionSource = actionSource,
                                indication = LocalIndication.current,
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStop()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Stop, contentDescription = "Stop", tint = AuroraRose, modifier = Modifier.size(20.dp))
                    }
                } else {
                    Box(
                        Modifier
                            .size(50.dp)
                            .scale(actionScale)
                            .clip(CircleShape)
                            .background(
                                if (canSend) Brush.linearGradient(listOf(AuroraTeal, AuroraViolet))
                                else Brush.linearGradient(listOf(GlassStrong, GlassStrong)),
                            )
                            .clickable(
                                role = androidx.compose.ui.semantics.Role.Button,
                                interactionSource = actionSource,
                                indication = LocalIndication.current,
                                enabled = canSend,
                            ) { submit() },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (sending || draft.processing) {
                            CircularProgressIndicator(Modifier.size(17.dp), color = OnAccent, strokeWidth = 2.dp)
                        } else {
                            Icon(
                                Icons.Outlined.ArrowUpward,
                                contentDescription = "Kirim",
                                tint = if (canSend) OnAccent else MistFaint,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
        Text(
            sandboxHint ?: "Enter = baris baru · maks 4 gambar",
            color = if (sandboxHint != null) AuroraAmber else MistFaint,
            fontSize = 11.5.sp,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
        )
    }
}

private fun JsonObject?.str(key: String): String? = (this?.get(key) as? JsonPrimitive)?.contentOrNull

private fun connectionLabel(connection: Connection): String = when (connection) {
    Connection.LIVE -> "live"
    Connection.CONNECTING -> "connecting"
    Connection.POLLING -> "polling"
    Connection.OFFLINE -> "offline"
}

@Composable
private fun connectionColor(connection: Connection) = when (connection) {
    Connection.LIVE -> AuroraTeal
    Connection.CONNECTING -> AuroraViolet
    Connection.POLLING -> AuroraAmber
    Connection.OFFLINE -> AuroraRose
}

private fun actionIcon(kind: String) = when {
    kind.startsWith("Terminal") -> Icons.Outlined.Terminal
    kind.startsWith("FileEditor") -> Icons.Outlined.Edit
    kind.startsWith("TaskTracker") -> Icons.Outlined.TaskAlt
    kind.startsWith("Think") -> Icons.Outlined.Psychology
    kind.startsWith("Finish") -> Icons.Outlined.Flag
    kind.startsWith("Browser") -> Icons.Outlined.Public
    else -> Icons.Outlined.Build
}
