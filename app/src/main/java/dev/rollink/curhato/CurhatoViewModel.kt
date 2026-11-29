package dev.rollink.curhato

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.rollink.curhato.data.ActionItem
import dev.rollink.curhato.data.ApiException
import dev.rollink.curhato.data.Branch
import dev.rollink.curhato.data.Conversation
import dev.rollink.curhato.data.FileNode
import dev.rollink.curhato.data.LlmModel
import dev.rollink.curhato.data.MessageItem
import dev.rollink.curhato.data.OpenHandsApi
import dev.rollink.curhato.data.Repository
import dev.rollink.curhato.data.Role
import dev.rollink.curhato.data.SecurePrefs
import dev.rollink.curhato.data.StartTask
import dev.rollink.curhato.data.TimelineItem
import dev.rollink.curhato.data.actionCount
import dev.rollink.curhato.data.buildFileTree
import dev.rollink.curhato.data.latestStatus
import dev.rollink.curhato.data.mergeTimeline
import dev.rollink.curhato.data.normalizeEvents
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.io.IOException

enum class Screen { AUTH, HOME, PROVISIONING, CONVERSATION }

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
    val live: Boolean = false,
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
) {
    val steps: Int get() = actionCount(timeline)
    val execution: String? get() = latestStatus(timeline) ?: active?.executionStatus
    val sandbox: String? get() = active?.sandboxStatus
}

class CurhatoViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = SecurePrefs(app)
    private val api = OpenHandsApi(prefs.baseUrl)
    private val _state = MutableStateFlow(UiState(baseUrl = prefs.baseUrl))
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var pollJob: Job? = null
    private var startPollJob: Job? = null
    private var searchJob: Job? = null
    private var repoSearchJob: Job? = null
    private var branchSearchJob: Job? = null

    init {
        bootstrap()
    }

    private fun bootstrap() {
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
            } catch (e: Exception) {
                if (e is ApiException && e.isUnauthorized) {
                    prefs.clear()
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
                    )
                }
                loadConversations()
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = friendly(e)) }
            }
        }
    }

    fun logout() {
        pollJob?.cancel()
        startPollJob?.cancel()
        prefs.clear()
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
        viewModelScope.launch {
            _state.update { it.copy(conversationsLoading = true) }
            try {
                val page = api.listConversations(token, query ?: _state.value.search)
                _state.update {
                    it.copy(
                        conversations = page.items,
                        conversationsLoading = false,
                        error = null,
                    )
                }
            } catch (e: Exception) {
                if (e is ApiException && e.isUnauthorized) {
                    logout()
                    return@launch
                }
                _state.update { it.copy(conversationsLoading = false, error = friendly(e)) }
            }
        }
    }

    fun openConversation(conversation: Conversation) {
        pollJob?.cancel()
        _state.update {
            it.copy(
                screen = Screen.CONVERSATION,
                active = conversation,
                timeline = emptyList(),
                timelineLoading = true,
                oldest = null,
                hasOlder = false,
                live = true,
                inspectorOpen = false,
                files = emptyList(),
                fileTree = emptyList(),
                openFile = null,
                fileContent = null,
                error = null,
            )
        }
        refreshConversation(conversation.id)
        loadInitialEvents(conversation.id)
        startPolling(conversation.id)
    }

    fun openConversationById(id: String) {
        val token = _state.value.token ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = "open") }
            try {
                val conversation = api.conversation(token, id)
                if (conversation == null) {
                    _state.update { it.copy(busy = null, error = "Percakapan tidak ditemukan.") }
                } else {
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
            runCatching { api.conversation(token, id) }.getOrNull()?.let { conversation ->
                _state.update { it.copy(active = conversation) }
            }
        }
    }

    private fun loadInitialEvents(id: String) {
        val token = _state.value.token ?: return
        viewModelScope.launch {
            try {
                val page = api.events(token, id)
                val raw = page.items.reversed()
                val normalized = normalizeEvents(raw)
                _state.update {
                    it.copy(
                        timeline = mergeTimeline(it.timeline, normalized),
                        timelineLoading = false,
                        oldest = raw.firstOrNull()?.let { e -> e["timestamp"].toString().trim('"') } ?: it.oldest,
                        hasOlder = page.nextPageId != null,
                        live = true,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(timelineLoading = false, live = false, error = friendly(e)) }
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
                val page = api.events(token, id, before = current.oldest)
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

    private fun startPolling(id: String) {
        val token = _state.value.token ?: return
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            var tick = 0
            while (isActive) {
                delay(2000)
                try {
                    val page = api.events(token, id)
                    val normalized = normalizeEvents(page.items.reversed())
                    _state.update { s ->
                        val realUserTexts = normalized.filterIsInstance<MessageItem>()
                            .filter { it.role == Role.USER }.map { it.text }.toSet()
                        val base = s.timeline.filterNot {
                            it is MessageItem && it.id.startsWith("local-") && it.text in realUserTexts
                        }
                        s.copy(timeline = mergeTimeline(base, normalized), live = true)
                    }
                    if (tick % 3 == 0) {
                        runCatching { api.conversation(token, id) }.getOrNull()?.let { c ->
                            _state.update { it.copy(active = c) }
                        }
                    }
                } catch (e: Exception) {
                    if (e is ApiException && e.isUnauthorized) {
                        logout()
                        return@launch
                    }
                    _state.update { it.copy(live = false) }
                }
                tick++
            }
        }
    }

    fun send(text: String) {
        val current = _state.value
        val token = current.token ?: return
        val active = current.active ?: return
        val trimmed = text.trim()
        if (trimmed.isEmpty() || current.busy == "send") return
        val optimistic = MessageItem(
            id = "local-${System.currentTimeMillis()}",
            timestamp = Instant.now().toString(),
            role = Role.USER,
            text = trimmed,
        )
        _state.update {
            it.copy(timeline = mergeTimeline(it.timeline, listOf(optimistic)), busy = "send", error = null)
        }
        viewModelScope.launch {
            try {
                val response = api.sendMessage(token, active.id, trimmed)
                if (!response.success) {
                    throw ApiException(400, response.message ?: "Pesan ditolak.")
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
                pollJob?.cancel()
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
                val file = File(getApplication<Application>().cacheDir, "curhato-${active.id}.json")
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
                pollJob?.cancel()
                _state.update { it.copy(screen = Screen.HOME, active = null, timeline = emptyList()) }
                loadConversations()
            }
            Screen.PROVISIONING -> cancelProvisioning()
            else -> Unit
        }
    }

    fun openLaunch() {
        val current = _state.value
        val form = current.launch.copy(
            repo = current.launch.repo.ifBlank { prefs.lastRepo ?: "" },
            repoQuery = current.launch.repoQuery.ifBlank {
                prefs.lastRepo ?: ""
            },
            model = current.launch.model.ifBlank { prefs.lastModel ?: "" },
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
                val task = api.startConversation(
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
            while (isActive) {
                delay(2000)
                try {
                    val task = api.startTask(token, taskId) ?: continue
                    _state.update { it.copy(startTask = task) }
                    when (task.status) {
                        "READY" -> {
                            val id = task.appConversationId
                            if (id != null) {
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

    fun openSettings() = _state.update { it.copy(settingsOpen = true) }
    fun closeSettings() = _state.update { it.copy(settingsOpen = false) }

    fun saveBaseUrl(url: String) {
        val trimmed = url.trim().trimEnd('/')
        if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) {
            _state.update { it.copy(error = "URL harus diawali https:// atau http://") }
            return
        }
        prefs.baseUrl = trimmed
        api.baseUrl = trimmed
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

    private fun friendly(e: Throwable): String = when (e) {
        is ApiException -> e.detail
        is IllegalArgumentException -> e.message ?: "Input tidak valid."
        is IOException -> "Tidak bisa menghubungi OpenHands. Periksa koneksi."
        else -> e.message ?: "Terjadi kesalahan."
    }
}
