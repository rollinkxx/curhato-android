package dev.rollink.curhato

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.rollink.curhato.data.ActionItem
import dev.rollink.curhato.data.ApiException
import dev.rollink.curhato.data.AppError
import dev.rollink.curhato.data.ConversationDataRepository
import dev.rollink.curhato.data.isSandboxInactiveError
import dev.rollink.curhato.data.marksOffline
import dev.rollink.curhato.data.normalizeBaseUrl
import dev.rollink.curhato.data.sameOrigin
import dev.rollink.curhato.data.toAppError
import dev.rollink.curhato.data.userMessage
import dev.rollink.curhato.data.Branch
import dev.rollink.curhato.data.CacheStore
import dev.rollink.curhato.data.Conversation
import dev.rollink.curhato.data.DraftStore
import dev.rollink.curhato.data.FileNode
import dev.rollink.curhato.data.GitChange
import dev.rollink.curhato.data.UpdateInfo
import dev.rollink.curhato.data.Updates
import dev.rollink.curhato.data.LlmModel
import dev.rollink.curhato.data.MessageItem
import dev.rollink.curhato.data.ActionStatus
import dev.rollink.curhato.data.OpenHandsApi
import dev.rollink.curhato.data.Repository
import dev.rollink.curhato.data.Role
import dev.rollink.curhato.data.SecurePrefs
import dev.rollink.curhato.data.SessionSocket
import dev.rollink.curhato.data.StartTask
import dev.rollink.curhato.data.TimelineItem
import dev.rollink.curhato.service.AgentService
import dev.rollink.curhato.widget.CurhatoWidgetProvider
import dev.rollink.curhato.data.actionCount
import dev.rollink.curhato.data.buildFileTree
import dev.rollink.curhato.data.latestStatus
import dev.rollink.curhato.data.mergeTimeline
import dev.rollink.curhato.data.normalizeEvents
import dev.rollink.curhato.ui.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.time.Instant
import java.io.IOException

enum class Screen { AUTH, HOME, PROVISIONING, CONVERSATION }

enum class Connection { LIVE, CONNECTING, POLLING, OFFLINE }

data class LaunchForm(
    val prompt: String = "",
    val title: String = "",
    val repo: String = "",
    val branch: String = "",
    val model: String = "",
    val agentType: String = "plan",
    val repoQuery: String = "",
    val branchQuery: String = "",
    val repos: List<Repository> = emptyList(),
    val branches: List<Branch> = emptyList(),
    val models: List<LlmModel> = emptyList(),
    val loadingRepos: Boolean = false,
    val loadingBranches: Boolean = false,
    val loadingModels: Boolean = false,
)

data class UiState(
    val booting: Boolean = true,
    val screen: Screen = Screen.AUTH,
    val token: String? = null,
    val email: String? = null,
    val baseUrl: String = "https://app.all-hands.dev",
    val conversations: List<Conversation> = emptyList(),
    val conversationsLoading: Boolean = false,
    val search: String = "",
    val active: Conversation? = null,
    val timeline: List<TimelineItem> = emptyList(),
    val timelineLoading: Boolean = false,
    val hasOlder: Boolean = false,
    val oldest: String? = null,
    val connection: Connection = Connection.OFFLINE,
    val streamingText: String = "",
    val activeMode: String? = null,
    val modes: Map<String, String> = emptyMap(),
    val offline: Boolean = false,
    val backgroundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val defaultAgentType: String = "plan",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val biometricEnabled: Boolean = false,
    val busy: String? = null,
    val error: String? = null,
    val toast: String? = null,
    val startTask: StartTask? = null,
    val startTaskError: String? = null,
    val startedAt: Long = 0L,
    val launchOpen: Boolean = false,
    val launch: LaunchForm = LaunchForm(),
    val settingsOpen: Boolean = false,
    val inspectorOpen: Boolean = false,
    val inspectorTab: Int = 0,
    val files: List<String> = emptyList(),
    val fileTree: List<FileNode> = emptyList(),
    val filesLoading: Boolean = false,
    val fileSearch: String = "",
    val openFile: String? = null,
    val fileContent: String? = null,
    val fileLoading: Boolean = false,
    val shareFile: File? = null,
    val update: UpdateInfo? = null,
    val updateChecking: Boolean = false,
    val updateInstalling: Boolean = false,
    val updateProgress: Int = 0,
    val changes: List<GitChange> = emptyList(),
    val changesOpen: Boolean = false,
    val changesLoading: Boolean = false,
    val previews: Map<String, String> = emptyMap(),
) {
    val steps: Int get() = actionCount(timeline)
    val execution: String? get() = latestStatus(timeline) ?: active?.executionStatus
    val sandbox: String? get() = active?.sandboxStatus
    val live: Boolean get() = connection == Connection.LIVE
}

private data class CurhatoViewModelDependencies(
    val prefs: SecurePrefs,
    val api: OpenHandsApi,
    val socket: SessionSocket,
) {
    companion object {
        fun production(app: Application): CurhatoViewModelDependencies {
            val prefs = SecurePrefs(app)
            val api = OpenHandsApi(prefs.baseUrl)
            return CurhatoViewModelDependencies(
                prefs = prefs,
                api = api,
                socket = SessionSocket(OpenHandsApi.defaultClient(), OpenHandsApi.defaultJson()),
            )
        }
    }
}

class CurhatoViewModel private constructor(
    app: Application,
    dependencies: CurhatoViewModelDependencies,
) : AndroidViewModel(app) {
    constructor(app: Application) : this(app, CurhatoViewModelDependencies.production(app))

    internal constructor(
        app: Application,
        prefs: SecurePrefs,
        api: OpenHandsApi,
        socket: SessionSocket,
    ) : this(app, CurhatoViewModelDependencies(prefs, api, socket))

    private val prefs = dependencies.prefs
    private val api = dependencies.api
    private val _state = MutableStateFlow(UiState(baseUrl = prefs.baseUrl))
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val socket = dependencies.socket
    private var streamJob: Job? = null
    private var catchUpJob: Job? = null
    private var lastSeq = 0L
    private val streaming = StringBuilder()
    private var startPollJob: Job? = null
    private var pendingConversationId: String? = null
    private var pendingMode: String? = null
    private var searchJob: Job? = null
    private var conversationsRequest = 0
    private fun cache() = CacheStore(getApplication(), prefs.email ?: "default")
    private fun repo() = ConversationDataRepository(api, cache())
    private var repoSearchJob: Job? = null
    private var branchSearchJob: Job? = null
    private var accessUnlocked = false
    private var bootstrapStarted = false

    init {
        api.onUnauthorized = {
            viewModelScope.launch { logout() }
        }
        _state.update {
            it.copy(
                backgroundEnabled = prefs.backgroundEnabled,
                hapticsEnabled = prefs.hapticsEnabled,
                defaultAgentType = prefs.defaultAgentType,
                themeMode = runCatching { ThemeMode.valueOf(prefs.themeMode) }.getOrDefault(ThemeMode.SYSTEM),
                biometricEnabled = prefs.biometricEnabled,
                modes = prefs.allModes(),
            )
        }
    }

    /** Activity owns authentication; no token-backed bootstrap is allowed before it opens access. */
    fun setAccessUnlocked(unlocked: Boolean) {
        accessUnlocked = unlocked
        if (unlocked && !bootstrapStarted) bootstrap()
    }

    private fun bootstrap() {
        if (bootstrapStarted) return
        bootstrapStarted = true
        viewModelScope.launch {
            val token = prefs.token
            if (token.isNullOrBlank()) {
                _state.update { it.copy(booting = false, screen = Screen.AUTH) }
                return@launch
            }
            _state.update { it.copy(token = token, email = prefs.email, booting = true) }
            try {
                val me = api.me(token)
                prefs.email = me.email
                _state.update {
                    it.copy(booting = false, screen = Screen.HOME, email = me.email, error = null)
                }
                loadConversations()
                checkUpdates()
                pendingConversationId?.let { id ->
                    pendingConversationId = null
                    openConversationById(id)
                }
            } catch (e: Exception) {
                if (e is ApiException && e.isUnauthorized) {
                    prefs.clearSession()
                    _state.update { it.copy(booting = false, screen = Screen.AUTH, token = null) }
                } else {
                    _state.update {
                        it.copy(booting = false, screen = Screen.HOME, error = friendly(e))
                    }
                    loadConversations()
                }
            }
        }
    }

    fun login(rawToken: String) {
        val token = rawToken.trim().removePrefix("Bearer ").trim()
        if (token.length < 8) {
            _state.update { it.copy(error = "Token terlalu pendek.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(busy = "login", error = null) }
            try {
                val me = api.me(token)
                prefs.token = token
                prefs.email = me.email
                prefs.baseUrl = api.baseUrl
                _state.update {
                    it.copy(
                        token = token,
                        email = me.email,
                        baseUrl = api.baseUrl,
                        screen = Screen.HOME,
                        busy = null,
                        error = null,
                        backgroundEnabled = prefs.backgroundEnabled,
                        hapticsEnabled = prefs.hapticsEnabled,
                        defaultAgentType = prefs.defaultAgentType,
                        themeMode = runCatching { ThemeMode.valueOf(prefs.themeMode) }.getOrDefault(ThemeMode.SYSTEM),
                        modes = prefs.allModes(),
                    )
                }
                loadConversations()
                pendingConversationId?.let { id ->
                    pendingConversationId = null
                    openConversationById(id)
                }
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = friendly(e)) }
            }
        }
    }

    fun logout() {
        streamJob?.cancel()
        catchUpJob?.cancel()
        startPollJob?.cancel()
        AgentService.stop(getApplication())
        cache().clear()
        DraftStore.clearAll(getApplication())
        prefs.clearSession()
        _state.value = UiState(booting = false, screen = Screen.AUTH)
    }

    fun setSearch(query: String) {
        _state.update { it.copy(search = query) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(350)
            loadConversations(query)
        }
    }

    fun loadConversations(query: String? = null) {
        val token = _state.value.token ?: return
        val effectiveQuery = query ?: _state.value.search
        val requestId = ++conversationsRequest
        cache().loadConversations()?.let { cached ->
            if (_state.value.conversations.isEmpty()) {
                _state.update { it.copy(conversations = cached.items, modes = prefs.allModes()) }
            }
        }
        viewModelScope.launch {
            _state.update { it.copy(conversationsLoading = true) }
            try {
                val page = repo().list(token, effectiveQuery)
                if (requestId != conversationsRequest) return@launch
                refreshPreviews(page.items)
                _state.update {
                    it.copy(
                        conversations = page.items,
                        conversationsLoading = false,
                        offline = false,
                        error = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is ApiException && e.isUnauthorized) {
                    logout()
                    return@launch
                }
                if (requestId != conversationsRequest) return@launch
                val mapped = e.toAppError()
                _state.update {
                    it.copy(
                        conversationsLoading = false,
                        offline = e.marksOffline(),
                        error = mapped.userMessage(),
                    )
                }
            }
        }
    }

    fun openConversation(conversation: Conversation) {
        streamJob?.cancel()
        val mode = pendingMode ?: prefs.modeFor(conversation.id)
        if (mode != null) {
            prefs.setMode(conversation.id, mode)
            pendingMode = null
        }
        prefs.activeConversationId = conversation.id
        prefs.activeTitle = conversation.title
        prefs.resetNotificationCursor(System.currentTimeMillis())
        if (prefs.backgroundEnabled) AgentService.start(getApplication())
        CurhatoWidgetProvider.refresh(getApplication())
        _state.update {
            it.copy(
                screen = Screen.CONVERSATION,
                active = conversation,
                timeline = emptyList(),
                timelineLoading = true,
                oldest = null,
                hasOlder = false,
                connection = Connection.CONNECTING,
                streamingText = "",
                activeMode = mode ?: prefs.modeFor(conversation.id),
                modes = prefs.allModes(),
                inspectorOpen = false,
                files = emptyList(),
                fileTree = emptyList(),
                openFile = null,
                fileContent = null,
                error = null,
            )
        }
        lastSeq = 0L
        streaming.clear()
        refreshConversation(conversation.id)
        loadInitialEvents(conversation.id)
        startStreaming(conversation.id)
    }

    fun openConversationById(id: String) {
        if (!accessUnlocked) {
            pendingConversationId = id
            return
        }
        val token = _state.value.token
        if (token == null) {
            pendingConversationId = id
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(busy = "open") }
            try {
                val conversation = repo().conversation(token, id)
                if (conversation == null) {
                    _state.update { it.copy(busy = null, error = "Percakapan tidak ditemukan.") }
                } else {
                    pendingMode?.let { prefs.setMode(conversation.id, it) }
                    _state.update { it.copy(busy = null) }
                    openConversation(conversation)
                }
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = friendly(e)) }
            }
        }
    }

    private fun refreshConversation(id: String) {
        val token = _state.value.token ?: return
        viewModelScope.launch {
            runCatching { repo().conversation(token, id) }.getOrNull()?.let { conversation ->
                _state.update { it.copy(active = conversation) }
            }
        }
    }

    fun refreshActive() {
        val id = _state.value.active?.id ?: return
        loadInitialEvents(id)
        refreshConversation(id)
    }

    private fun loadInitialEvents(id: String) {
        val token = _state.value.token ?: return
        cache().loadEvents(id)?.let { cached ->
            val cachedRaw = cached.items.reversed()
            if (cachedRaw.isNotEmpty()) {
                _state.update {
                    it.copy(
                        timeline = mergeTimeline(it.timeline, normalizeEvents(cachedRaw)),
                        oldest = cachedRaw.firstOrNull()?.let { e -> e["timestamp"].toString().trim('"') } ?: it.oldest,
                        hasOlder = cached.nextPageId != null,
                    )
                }
            }
        }
        _state.update { it.copy(timelineLoading = true) }
        viewModelScope.launch {
            try {
                val page = repo().events(token, id)
                val raw = page.items.reversed()
                val normalized = normalizeEvents(raw)
                _state.update {
                    it.copy(
                        timeline = mergeTimeline(it.timeline, normalized),
                        timelineLoading = false,
                        oldest = raw.firstOrNull()?.let { e -> e["timestamp"].toString().trim('"') } ?: it.oldest,
                        hasOlder = page.nextPageId != null,
                        connection = if (it.connection == Connection.LIVE) Connection.LIVE else Connection.POLLING,
                        offline = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val network = e.marksOffline()
                _state.update {
                    it.copy(
                        timelineLoading = false,
                        connection = if (network) Connection.OFFLINE else it.connection,
                        offline = network,
                        error = friendly(e),
                    )
                }
            }
        }
    }

    fun loadOlder() {
        val current = _state.value
        val token = current.token ?: return
        val id = current.active?.id ?: return
        if (current.oldest == null) return
        viewModelScope.launch {
            _state.update { it.copy(busy = "older") }
            try {
                val page = repo().events(token, id, before = current.oldest)
                val raw = page.items.reversed()
                val older = normalizeEvents(raw)
                _state.update {
                    it.copy(
                        timeline = mergeTimeline(older, it.timeline),
                        oldest = raw.firstOrNull()?.let { e -> e["timestamp"].toString().trim('"') } ?: it.oldest,
                        hasOlder = page.nextPageId != null,
                        busy = null,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = friendly(e)) }
            }
        }
    }

    private fun startStreaming(id: String) {
        val token = _state.value.token ?: return
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            var backoff = 1_000L
            while (isActive) {
                val conversation = ensureConversation(id)
                if (conversation == null) {
                    // The global offline flag is owned by real request failures, not by this retry loop.
                    _state.update { it.copy(connection = Connection.OFFLINE) }
                    delay(3_000)
                    continue
                }
                val key = conversation.sessionApiKey
                val url = conversation.conversationUrl?.let { SessionSocket.socketUrl(it, id, lastSeq, _state.value.baseUrl) }
                if (key.isNullOrBlank() || url == null) {
                    _state.update { it.copy(connection = Connection.POLLING) }
                    catchUp(id)
                    delay(3_000)
                    continue
                }
                _state.update { it.copy(connection = Connection.CONNECTING) }
                var connected = false
                val syncJob = launch {
                    while (isActive) {
                        delay(10_000)
                        catchUp(id)
                    }
                }
                val code = socket.run(
                    url,
                    key,
                    onConnected = {
                        connected = true
                        _state.update { it.copy(connection = Connection.LIVE, offline = false) }
                    },
                ) { frame ->
                    handleFrame(id, frame)
                }
                syncJob.cancel()
                if (connected) backoff = 1_000L
                _state.update { it.copy(connection = Connection.POLLING) }
                catchUp(id)
                if (code == 4004) refreshConversation(id)
                delay(backoff)
                backoff = (backoff * 2).coerceAtMost(15_000L)
            }
        }
    }

    private suspend fun ensureConversation(id: String): Conversation? {
        val current = _state.value.active
        if (current?.id == id && !current.conversationUrl.isNullOrBlank() && !current.sessionApiKey.isNullOrBlank()) {
            return current
        }
        val token = _state.value.token ?: return null
        val fresh = (try {
            repo().conversation(token, id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return null
        }) ?: return null
        prefs.activeTitle = fresh.title
        _state.update { s -> if (s.active?.id == id) s.copy(active = fresh) else s }
        return fresh
    }

    private fun handleFrame(id: String, frame: JsonObject) {
        when (frame["type"]?.jsonPrimitive?.contentOrNull) {
            "durable" -> {
                frame["seq"]?.jsonPrimitive?.longOrNull?.let { if (it > lastSeq) lastSeq = it }
                val event = frame["event"] as? JsonObject ?: return
                val normalized = normalizeEvents(listOf(event))
                val agentMessage = normalized.any { it is MessageItem && it.role == Role.AGENT }
                _state.update { s ->
                    val realUserTexts = normalized.filterIsInstance<MessageItem>()
                        .filter { it.role == Role.USER }.map { it.text }.toSet()
                    val base = s.timeline.filterNot {
                        it is MessageItem && it.id.startsWith("local-") && it.text in realUserTexts
                    }
                    s.copy(
                        timeline = mergeTimeline(base, normalized),
                        streamingText = if (agentMessage) "" else s.streamingText,
                    )
                }
                if (agentMessage) streaming.clear()
            }
            "item_started" -> {
                streaming.clear()
                _state.update { it.copy(streamingText = "") }
            }
            "delta" -> {
                if (frame["kind"]?.jsonPrimitive?.contentOrNull == "text") {
                    val chunk = frame["content"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    synchronized(streaming) { streaming.append(chunk) }
                    _state.update { it.copy(streamingText = synchronized(streaming) { streaming.toString() }) }
                }
            }
            "item_aborted" -> {
                streaming.clear()
                _state.update { it.copy(streamingText = "") }
            }
            "sync" -> {
                frame["through_seq"]?.jsonPrimitive?.longOrNull?.let { if (it > lastSeq) lastSeq = it }
                catchUp(id)
            }
            "error" -> {
                _state.update { it.copy(error = frame["detail"]?.jsonPrimitive?.contentOrNull ?: "Aliran data bermasalah.") }
            }
        }
    }

    private fun catchUp(id: String) {
        if (catchUpJob?.isActive == true) return
        val token = _state.value.token ?: return
        catchUpJob = viewModelScope.launch {
            try {
                val page = repo().events(token, id)
                val normalized = normalizeEvents(page.items.reversed())
                _state.update { s ->
                    val realUserTexts = normalized.filterIsInstance<MessageItem>()
                        .filter { it.role == Role.USER }.map { it.text }.toSet()
                    val base = s.timeline.filterNot {
                        it is MessageItem && it.id.startsWith("local-") && it.text in realUserTexts
                    }
                    s.copy(timeline = mergeTimeline(base, normalized), offline = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is ApiException && e.isUnauthorized) {
                    logout()
                } else {
                    _state.update { it.copy(offline = e.marksOffline()) }
                }
            }
        }
    }

    fun send(text: String, images: List<String> = emptyList()) {
        val current = _state.value
        val token = current.token ?: return
        val active = current.active ?: return
        val trimmed = text.trim()
        if ((trimmed.isEmpty() && images.isEmpty()) || current.busy == "send") return
        val optimistic = MessageItem(
            id = "local-${System.currentTimeMillis()}",
            timestamp = Instant.now().toString(),
            role = Role.USER,
            text = trimmed,
            images = images,
        )
        _state.update {
            it.copy(timeline = mergeTimeline(it.timeline, listOf(optimistic)), busy = "send", error = null)
        }
        val idempotencyKey = "curhato-${java.util.UUID.randomUUID()}"
        viewModelScope.launch {
            try {
                val ready = runCatching { repo().ensureSandboxReady(token, active) }
                    .getOrDefault(active)
                if (_state.value.active?.id != active.id) return@launch
                if (ready !== active) {
                    _state.update { it.copy(active = ready) }
                }
                var attempt = 0
                var woke = false
                while (true) {
                    try {
                        val response = repo().sendMessage(token, ready.id, trimmed, idempotencyKey, images)
                        if (!response.success) {
                            throw ApiException(400, response.message ?: "Pesan ditolak.")
                        }
                        break
                    } catch (e: Exception) {
                        if (e is ApiException && !woke && isSandboxInactiveError(e.detail)) {
                            woke = true
                            repo().ensureSandboxReady(token, ready)
                            continue
                        }
                        if (e is IOException && attempt < 1) {
                            attempt++
                            delay(1_200)
                            continue
                        }
                        throw e
                    }
                }
                _state.update { it.copy(busy = null) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        timeline = it.timeline.filterNot { item -> item.id == optimistic.id },
                        busy = null,
                        error = friendly(e),
                    )
                }
            }
        }
    }

    fun runInTerminal(command: String) {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return
        if (_state.value.activeMode == "plan") {
            _state.update { it.copy(error = "Mode Plan read-only. Buat percakapan Code untuk menjalankan perintah.") }
            return
        }
        send("Jalankan perintah ini di terminal dan tampilkan output-nya:\n\n```bash\n$trimmed\n```")
    }

    fun stop() {
        val current = _state.value
        val token = current.token ?: return
        val active = current.active ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = "stop") }
            try {
                api.runtimeAction(token, active, "interrupt")
                _state.update { it.copy(busy = null, toast = "Interrupt dikirim.") }
                refreshConversation(active.id)
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = friendly(e)) }
            }
        }
    }

    fun sandboxAction(action: String) {
        val current = _state.value
        val token = current.token ?: return
        val active = current.active ?: return
        val sandboxId = active.sandboxId ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = "sandbox") }
            try {
                api.sandboxAction(token, sandboxId, action)
                _state.update {
                    it.copy(
                        busy = null,
                        toast = if (action == "pause") "Sandbox dijeda." else "Sandbox dibangunkan.",
                    )
                }
                refreshConversation(active.id)
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = friendly(e)) }
            }
        }
    }

    fun conversationAction(action: String) {
        val current = _state.value
        val token = current.token ?: return
        val active = current.active ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = "conversation") }
            try {
                api.runtimeAction(token, active, action)
                _state.update {
                    it.copy(
                        busy = null,
                        toast = if (action == "pause") "Percakapan dijeda." else "Percakapan dilanjutkan.",
                    )
                }
                refreshConversation(active.id)
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = friendly(e)) }
            }
        }
    }

    fun toggleShare() {
        val current = _state.value
        val token = current.token ?: return
        val active = current.active ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = "share") }
            try {
                val updated = api.updateConversation(token, active.id, isPublic = active.isPublic != true)
                _state.update {
                    it.copy(
                        active = updated,
                        busy = null,
                        toast = if (updated.isPublic == true) "Percakapan dibagikan." else "Percakapan dibuat privat.",
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = friendly(e)) }
            }
        }
    }

    fun rename(title: String) {
        val current = _state.value
        val token = current.token ?: return
        val active = current.active ?: return
        if (title.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(busy = "rename") }
            try {
                val updated = api.updateConversation(token, active.id, title = title.trim())
                _state.update {
                    it.copy(
                        active = updated,
                        conversations = it.conversations.map { c -> if (c.id == updated.id) updated else c },
                        busy = null,
                        toast = "Nama diperbarui.",
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = friendly(e)) }
            }
        }
    }

    fun deleteActive() {
        val current = _state.value
        val token = current.token ?: return
        val active = current.active ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = "delete") }
            try {
                api.deleteConversation(token, active.id)
                streamJob?.cancel()
                catchUpJob?.cancel()
                AgentService.stop(getApplication())
                prefs.clearActiveConversation()
                _state.update {
                    it.copy(
                        conversations = it.conversations.filterNot { c -> c.id == active.id },
                        active = null,
                        screen = Screen.HOME,
                        busy = null,
                        toast = "Percakapan dihapus.",
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = friendly(e)) }
            }
        }
    }

    fun downloadTrajectory() {
        val current = _state.value
        val token = current.token ?: return
        val active = current.active ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = "download") }
            try {
                val bytes = api.downloadTrajectory(token, active.id)
                val dir = File(getApplication<Application>().cacheDir, "curhato-share").apply { mkdirs() }
                val safeId = active.id.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "conversation" }
                val file = File(dir, "curhato-$safeId.json")
                file.writeBytes(bytes)
                _state.update { it.copy(busy = null, shareFile = file) }
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = friendly(e)) }
            }
        }
    }

    fun consumeShareFile() = _state.update { it.copy(shareFile = null) }

    fun back() {
        when (_state.value.screen) {
            Screen.CONVERSATION -> {
                streamJob?.cancel()
                catchUpJob?.cancel()
                AgentService.stop(getApplication())
                prefs.clearActiveConversation()
                CurhatoWidgetProvider.refresh(getApplication())
                _state.update { it.copy(screen = Screen.HOME, active = null, timeline = emptyList(), streamingText = "") }
                loadConversations()
            }
            Screen.PROVISIONING -> cancelProvisioning()
            else -> Unit
        }
    }

    fun openLaunchWithMode(mode: String) {
        openLaunch()
        updateForm { it.copy(agentType = if (mode == "default") "default" else "plan") }
    }

    fun openLaunchWithPrompt(prompt: String) {
        openLaunch()
        updateForm { it.copy(prompt = prompt) }
    }

    fun openLaunch() {
        val current = _state.value
        val form = current.launch.copy(
            repo = current.launch.repo.ifBlank { prefs.lastRepo ?: "" },
            repoQuery = current.launch.repoQuery.ifBlank {
                prefs.lastRepo ?: ""
            },
            model = current.launch.model.ifBlank { prefs.lastModel ?: "" },
            branch = current.launch.branch.ifBlank { prefs.lastBranch ?: "" },
            agentType = prefs.defaultAgentType,
        )
        _state.update { it.copy(launchOpen = true, launch = form, error = null) }
        if (form.models.isEmpty()) loadModels()
        if (form.repos.isEmpty()) searchRepos(form.repoQuery)
        if (form.repo.isNotBlank() && form.branches.isEmpty()) loadBranches(form.repo, "")
    }

    fun closeLaunch() = _state.update { it.copy(launchOpen = false) }

    fun setPrompt(value: String) = updateForm { it.copy(prompt = value) }
    fun setTitle(value: String) = updateForm { it.copy(title = value) }

    fun setRepo(value: String) {
        updateForm { it.copy(repo = value, repoQuery = value) }
        repoSearchJob?.cancel()
        repoSearchJob = viewModelScope.launch {
            delay(350)
            searchRepos(value)
        }
        branchSearchJob?.cancel()
        branchSearchJob = viewModelScope.launch {
            delay(350)
            if (value.isNotBlank()) loadBranches(value, _state.value.launch.branchQuery)
        }
    }

    fun selectRepo(repo: Repository) {
        updateForm {
            it.copy(
                repo = repo.fullName,
                repoQuery = repo.fullName,
                branch = repo.mainBranch ?: "main",
                branchQuery = repo.mainBranch ?: "main",
            )
        }
        loadBranches(repo.fullName, "")
    }

    fun setBranch(value: String) {
        updateForm { it.copy(branch = value, branchQuery = value) }
        branchSearchJob?.cancel()
        branchSearchJob = viewModelScope.launch {
            delay(350)
            loadBranches(_state.value.launch.repo, value)
        }
    }

    fun selectBranch(branch: Branch) {
        updateForm { it.copy(branch = branch.name, branchQuery = branch.name) }
    }

    fun setModel(value: String) = updateForm { it.copy(model = value) }

    fun setAgentType(value: String) {
        if (value == "plan" || value == "default") {
            updateForm { it.copy(agentType = value) }
        }
    }

    fun setBackgroundEnabled(value: Boolean) {
        prefs.backgroundEnabled = value
        _state.update { it.copy(backgroundEnabled = value) }
        if (value && _state.value.active != null) {
            AgentService.start(getApplication())
        } else if (!value) {
            AgentService.stop(getApplication())
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.themeMode = mode.name
        _state.update { it.copy(themeMode = mode) }
    }

    fun setHapticsEnabled(value: Boolean) {
        prefs.hapticsEnabled = value
        _state.update { it.copy(hapticsEnabled = value) }
    }

    fun setDefaultAgentType(value: String) {
        if (value != "plan" && value != "default") return
        prefs.defaultAgentType = value
        _state.update { it.copy(defaultAgentType = value) }
    }

    fun setBiometricEnabled(value: Boolean) {
        if (value) {
            val keyguard = getApplication<Application>().getSystemService(android.app.KeyguardManager::class.java)
            if (keyguard?.isDeviceSecure != true) {
                _state.update { it.copy(error = "Atur PIN, pola, atau sidik jari di pengaturan HP terlebih dahulu.") }
                return
            }
        }
        prefs.biometricEnabled = value
        _state.update { it.copy(biometricEnabled = value) }
    }

    fun selectModel(model: LlmModel) {
        updateForm { it.copy(model = model.id) }
    }

    private fun loadModels() {
        val token = _state.value.token ?: return
        updateForm { it.copy(loadingModels = true) }
        viewModelScope.launch {
            try {
                val models = api.models(token)
                updateForm { it.copy(models = models, loadingModels = false) }
            } catch (e: Exception) {
                updateForm { it.copy(loadingModels = false) }
            }
        }
    }

    private fun searchRepos(query: String) {
        val token = _state.value.token ?: return
        updateForm { it.copy(loadingRepos = true) }
        viewModelScope.launch {
            try {
                val repos = api.repositories(token, query)
                updateForm { it.copy(repos = repos, loadingRepos = false) }
            } catch (e: Exception) {
                updateForm { it.copy(loadingRepos = false) }
            }
        }
    }

    private fun loadBranches(repo: String, query: String) {
        val token = _state.value.token ?: return
        if (repo.isBlank()) return
        updateForm { it.copy(loadingBranches = true) }
        viewModelScope.launch {
            try {
                val branches = api.branches(token, repo, query)
                updateForm { it.copy(branches = branches, loadingBranches = false) }
            } catch (e: Exception) {
                updateForm { it.copy(loadingBranches = false) }
            }
        }
    }

    fun launch() {
        val current = _state.value
        val token = current.token ?: return
        val form = current.launch
        if (form.prompt.isBlank() || current.busy == "launch") return
        viewModelScope.launch {
            _state.update { it.copy(busy = "launch", error = null) }
            try {
                val task = repo().startConversation(
                    token = token,
                    prompt = form.prompt.trim(),
                    title = form.title,
                    repository = form.repo,
                    branch = form.branch,
                    model = form.model,
                    agentType = form.agentType,
                )
                if (form.repo.isNotBlank()) prefs.lastRepo = form.repo
                if (form.model.isNotBlank()) prefs.lastModel = form.model
                if (form.branch.isNotBlank()) prefs.lastBranch = form.branch
                pendingMode = form.agentType
                _state.update {
                    it.copy(
                        busy = null,
                        launchOpen = false,
                        startTask = task,
                        startTaskError = null,
                        startedAt = SystemClock.elapsedRealtime(),
                        screen = Screen.PROVISIONING,
                    )
                }
                startTaskPolling(task.id)
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = friendly(e)) }
            }
        }
    }

    private fun startTaskPolling(taskId: String) {
        val token = _state.value.token ?: return
        startPollJob?.cancel()
        startPollJob = viewModelScope.launch {
            val deadline = SystemClock.elapsedRealtime() + 5 * 60_000L
            while (isActive) {
                if (SystemClock.elapsedRealtime() > deadline) {
                    _state.update { it.copy(startTaskError = "Provisioning timeout. Coba lagi.") }
                    return@launch
                }
                delay(2000)
                try {
                    val task = repo().startTask(token, taskId) ?: continue
                    _state.update { it.copy(startTask = task) }
                    when (task.status) {
                        "READY" -> {
                            val id = task.appConversationId
                            if (id == null) {
                                _state.update { it.copy(startTaskError = "Percakapan tidak terbentuk. Coba lagi.") }
                            } else {
                                startPollJob?.cancel()
                                openConversationById(id)
                            }
                            return@launch
                        }
                        "ERROR" -> {
                            _state.update {
                                it.copy(startTaskError = task.detail ?: "Provisioning gagal.")
                            }
                            return@launch
                        }
                    }
                } catch (e: Exception) {
                    _state.update { it.copy(startTaskError = friendly(e)) }
                    return@launch
                }
            }
        }
    }

    fun cancelProvisioning() {
        startPollJob?.cancel()
        _state.update {
            it.copy(screen = Screen.HOME, startTask = null, startTaskError = null)
        }
        loadConversations()
    }

    private var updateChecked = false

    fun checkUpdates(force: Boolean = false) {
        if (_state.value.updateChecking) return
        if (updateChecked && !force) return
        updateChecked = true
        viewModelScope.launch {
            _state.update { it.copy(updateChecking = true, update = null) }
            val info = runCatching { Updates.latest(BuildConfig.VERSION_NAME) }.getOrNull()
            _state.update { it.copy(update = info, updateChecking = false) }
        }
    }

    fun installUpdate() {
        val info = _state.value.update ?: return
        if (_state.value.updateInstalling) return
        viewModelScope.launch {
            _state.update { it.copy(updateInstalling = true, updateProgress = 0, error = null) }
            try {
                val file = Updates.download(getApplication(), info) { percent ->
                    _state.update { it.copy(updateProgress = percent) }
                }
                _state.update { it.copy(updateInstalling = false, updateProgress = 100) }
                launchInstaller(file)
            } catch (e: Exception) {
                _state.update { it.copy(updateInstalling = false, updateProgress = 0, error = friendly(e)) }
            }
        }
    }

    private fun launchInstaller(file: File) {
        val context = getApplication<Application>()
        if (!context.packageManager.canRequestPackageInstalls()) {
            _state.update {
                it.copy(toast = "Izinkan pemasangan aplikasi tak dikenal untuk Curhato, lalu ulangi.")
            }
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure {
            _state.update { state -> state.copy(error = "Tidak ada aplikasi pemasang paket.") }
        }
    }

    fun openChanges() {
        _state.update { it.copy(changesOpen = true) }
        loadChanges()
    }

    fun closeChanges() = _state.update { it.copy(changesOpen = false) }

    fun loadChanges() {
        val current = _state.value
        val token = current.token ?: return
        val id = current.active?.id ?: return
        viewModelScope.launch {
            _state.update { it.copy(changesLoading = true) }
            try {
                val changes = api.gitChanges(token, id)
                _state.update { it.copy(changes = changes, changesLoading = false) }
            } catch (e: Exception) {
                _state.update { it.copy(changesLoading = false, error = friendly(e)) }
            }
        }
    }

    fun openChangesFile(path: String) {
        _state.update { it.copy(changesOpen = false) }
        openInspector(0)
        openFile(path)
    }

    fun rowSandboxAction(conversation: Conversation, action: String) {
        val token = _state.value.token ?: return
        val sandboxId = conversation.sandboxId ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = "sandbox") }
            try {
                api.sandboxAction(token, sandboxId, action)
                _state.update {
                    it.copy(
                        busy = null,
                        toast = if (action == "pause") "Sandbox dijeda." else "Sandbox dibangunkan.",
                    )
                }
                loadConversations()
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = friendly(e)) }
            }
        }
    }

    fun rowToggleShare(conversation: Conversation) {
        val token = _state.value.token ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = "share") }
            try {
                val updated = api.updateConversation(token, conversation.id, isPublic = conversation.isPublic != true)
                _state.update { state ->
                    state.copy(
                        conversations = state.conversations.map { if (it.id == updated.id) updated else it },
                        active = if (state.active?.id == updated.id) updated else state.active,
                        busy = null,
                        toast = if (updated.isPublic == true) "Percakapan dibagikan." else "Percakapan dibuat privat.",
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = friendly(e)) }
            }
        }
    }

    fun rowRename(conversation: Conversation, title: String) {
        val token = _state.value.token ?: return
        if (title.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(busy = "rename") }
            try {
                val updated = api.updateConversation(token, conversation.id, title = title.trim())
                _state.update { state ->
                    state.copy(
                        conversations = state.conversations.map { if (it.id == updated.id) updated else it },
                        active = if (state.active?.id == updated.id) updated else state.active,
                        busy = null,
                        toast = "Nama diperbarui.",
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = friendly(e)) }
            }
        }
    }

    fun rowDelete(conversation: Conversation) {
        val token = _state.value.token ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = "delete") }
            try {
                api.deleteConversation(token, conversation.id)
                cache().clear()
                _state.update { state ->
                    state.copy(
                        conversations = state.conversations.filterNot { it.id == conversation.id },
                        active = if (state.active?.id == conversation.id) null else state.active,
                        busy = null,
                        toast = "Percakapan dihapus.",
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = friendly(e)) }
            }
        }
    }

    /** One line per conversation from the cached transcript, so the list says what happened last. */
    private fun refreshPreviews(items: List<Conversation>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val store = cache()
            val previews = withContext(Dispatchers.IO) {
                items.mapNotNull { conversation ->
                    val page = store.loadEvents(conversation.id) ?: return@mapNotNull null
                    val last = normalizeEvents(page.items).lastOrNull {
                        it is ActionItem || it is MessageItem
                    } ?: return@mapNotNull null
                    val text = when (last) {
                        is ActionItem -> {
                            val detail = last.action?.get("command")?.toString()?.trim('"')
                                ?: last.action?.get("path")?.toString()?.trim('"')
                                ?: last.title
                            "❯ " + detail.take(90)
                        }
                        is MessageItem -> last.text.lineSequence()
                            .firstOrNull { it.isNotBlank() }
                            ?.trim()
                            ?.take(90)
                        else -> null
                    }
                    if (text.isNullOrBlank()) null else conversation.id to text
                }.toMap()
            }
            _state.update { it.copy(previews = previews) }
        }
    }

    fun openSettings() = _state.update { it.copy(settingsOpen = true) }
    fun closeSettings() = _state.update { it.copy(settingsOpen = false) }

    fun saveBaseUrl(url: String) {
        val trimmed = normalizeBaseUrl(url)
        if (trimmed == null) {
            _state.update { it.copy(error = "Base URL harus HTTPS dan punya host.") }
            return
        }
        val originChanged = !sameOrigin(prefs.baseUrl, trimmed)
        val previous = _state.value
        prefs.baseUrl = trimmed
        api.baseUrl = trimmed
        if (originChanged) {
            logout()
            _state.update {
                it.copy(
                    baseUrl = trimmed,
                    themeMode = previous.themeMode,
                    hapticsEnabled = previous.hapticsEnabled,
                    backgroundEnabled = previous.backgroundEnabled,
                    defaultAgentType = previous.defaultAgentType,
                    toast = "Host berubah. Masuk ulang dengan token host tersebut.",
                )
            }
            return
        }
        _state.update { it.copy(baseUrl = trimmed, settingsOpen = false, toast = "Base URL disimpan.") }
    }

    fun openInspector(tab: Int = 0) {
        _state.update { it.copy(inspectorOpen = true, inspectorTab = tab) }
        if (_state.value.files.isEmpty()) loadFiles()
    }

    fun closeInspector() = _state.update { it.copy(inspectorOpen = false) }

    fun setInspectorTab(tab: Int) {
        _state.update { it.copy(inspectorTab = tab) }
        if (tab == 0 && _state.value.files.isEmpty()) loadFiles()
    }

    fun loadFiles() {
        val current = _state.value
        val token = current.token ?: return
        val id = current.active?.id ?: return
        viewModelScope.launch {
            _state.update { it.copy(filesLoading = true) }
            try {
                val files = api.files(token, id)
                _state.update {
                    it.copy(
                        files = files,
                        fileTree = buildFileTree(files),
                        filesLoading = false,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(filesLoading = false, error = friendly(e)) }
            }
        }
    }

    fun setFileSearch(query: String) = _state.update { it.copy(fileSearch = query) }

    fun openFile(path: String) {
        val current = _state.value
        val token = current.token ?: return
        val id = current.active?.id ?: return
        viewModelScope.launch {
            _state.update { it.copy(openFile = path, fileLoading = true, fileContent = null) }
            try {
                val content = api.file(token, id, path)
                _state.update { it.copy(fileContent = content, fileLoading = false) }
            } catch (e: Exception) {
                _state.update { it.copy(fileLoading = false, error = friendly(e)) }
            }
        }
    }

    fun closeFile() = _state.update { it.copy(openFile = null, fileContent = null) }

    fun consumeError() = _state.update { it.copy(error = null) }
    fun consumeToast() = _state.update { it.copy(toast = null) }

    private fun updateForm(transform: (LaunchForm) -> LaunchForm) {
        _state.update { it.copy(launch = transform(it.launch)) }
    }

    private fun friendly(e: Throwable): String = e.toAppError().userMessage()
}
