package dev.rollink.curhato.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

sealed interface TimelineItem {
    val id: String
    val timestamp: String
}

enum class Role { USER, AGENT }

data class MessageItem(
    override val id: String,
    override val timestamp: String,
    val role: Role,
    val text: String,
    val images: List<String> = emptyList(),
) : TimelineItem

enum class ActionStatus { PENDING, DONE, ERROR }

data class ActionItem(
    override val id: String,
    override val timestamp: String,
    val toolCallId: String,
    val toolName: String,
    val actionKind: String,
    val title: String,
    val thought: String? = null,
    val action: JsonObject? = null,
    var observation: JsonObject? = null,
    var observationText: String? = null,
    var status: ActionStatus = ActionStatus.PENDING,
    var isError: Boolean = false,
    var risk: String? = null,
) : TimelineItem

data class StatusItem(
    override val id: String,
    override val timestamp: String,
    val status: String,
) : TimelineItem

data class ErrorItem(
    override val id: String,
    override val timestamp: String,
    val title: String,
    val detail: String,
) : TimelineItem

private val SKIP_KINDS = setOf(
    "SystemPromptEvent",
    "LLMCompletionLogEvent",
    "Condensation",
    "CondensationRequest",
    "CondensationSummaryEvent",
    "HookExecutionEvent",
    "MessageEditEvent",
    "ReactionEvent",
    "CreatePrButtonClickedEvent",
    "PauseEvent",
    "ResumeEvent",
)

private val ACTION_TITLES = mapOf(
    "TerminalAction" to "Terminal",
    "FileEditorAction" to "Edit file",
    "TaskTrackerAction" to "Rencana tugas",
    "ThinkAction" to "Berpikir",
    "FinishAction" to "Selesai",
    "DelegateAction" to "Delegasi",
    "TaskAction" to "Subtask",
    "ApplyPatchAction" to "Patch",
    "AskUserAction" to "Pertanyaan",
    "ListDirectoryAction" to "Daftar folder",
    "GlobAction" to "Glob",
    "GrepAction" to "Grep",
    "InvokeSkillAction" to "Skill",
)

private fun JsonElement?.asString(): String? = (this as? JsonPrimitive)?.contentOrNull

private fun JsonObject.str(key: String): String? = this[key].asString()

private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

private fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray

fun contentText(content: JsonArray?): String {
    if (content == null) return ""
    return content.mapNotNull { element ->
        val obj = element as? JsonObject ?: return@mapNotNull null
        when (obj.str("type")) {
            "text" -> obj.str("text")?.takeIf { it.isNotBlank() }
            else -> null
        }
    }.joinToString("\n")
}

fun contentImages(content: JsonArray?): List<String> {
    if (content == null) return emptyList()
    return content.mapNotNull { element ->
        val obj = element as? JsonObject ?: return@mapNotNull null
        if (obj.str("type") != "image") return@mapNotNull null
        (obj["image_urls"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
    }.flatten()
}

private fun humanizeKind(kind: String): String =
    kind.replace(Regex("Action$|Observation$"), "")
        .replace(Regex("([a-z0-9])([A-Z])"), "$1 $2")
        .trim()

private fun actionTitle(kind: String, toolName: String): String =
    ACTION_TITLES[kind]
        ?: when {
            kind.startsWith("Browser") -> "Browser"
            kind.startsWith("Terminal") -> "Terminal"
            kind.startsWith("FileEditor") -> "Edit file"
            else -> humanizeKind(kind).ifBlank { toolName.ifBlank { "Aksi" } }
        }

private fun isErrorObservation(obs: JsonObject?): Boolean =
    obs?.get("is_error").asString()?.toBoolean() == true

private fun sortKey(timestamp: String): Long = eventTime(timestamp)

fun normalizeEvents(events: List<JsonObject>): List<TimelineItem> {
    val sorted = events.sortedBy { sortKey(it.str("timestamp") ?: "") }
    val items = mutableListOf<TimelineItem>()
    val byToolCall = mutableMapOf<String, ActionItem>()
    val byEventId = mutableMapOf<String, ActionItem>()

    for (ev in sorted) {
        val id = ev.str("id") ?: continue
        val timestamp = ev.str("timestamp") ?: ""
        val kind = ev.str("kind") ?: ev.str("original_kind") ?: "unknown"

        when (kind) {
            "ConversationStateUpdateEvent" -> {
                if (ev.str("key") == "execution_status") {
                    ev.str("value")?.let { items += StatusItem(id, timestamp, it) }
                }
                continue
            }

            "SecurityAnalysisEvent" -> {
                val risks = ev.obj("risks") ?: continue
                for ((eventId, risk) in risks) {
                    byEventId[eventId]?.let { it.risk = risk.asString() }
                }
                continue
            }
        }

        if (kind in SKIP_KINDS) continue

        when (kind) {
            "MessageEvent" -> {
                val message = ev.obj("llm_message") ?: continue
                val role = message.str("role") ?: ""
                val text = contentText(message.arr("content"))
                val images = contentImages(message.arr("content"))
                if (text.isBlank() && images.isEmpty()) continue
                when (role) {
                    "user" -> items += MessageItem(id, timestamp, Role.USER, text, images)
                    "assistant" -> items += MessageItem(id, timestamp, Role.AGENT, text, images)
                }
                continue
            }

            "ActionEvent" -> {
                val action = ev.obj("action") ?: JsonObject(emptyMap())
                val actionKind = action.str("kind") ?: "Action"
                val thought = contentText(ev.arr("thought")).ifBlank { ev.str("reasoning_content") ?: "" }
                val item = ActionItem(
                    id = id,
                    timestamp = timestamp,
                    toolCallId = ev.str("tool_call_id") ?: id,
                    toolName = ev.str("tool_name") ?: "",
                    actionKind = actionKind,
                    title = actionTitle(actionKind, ev.str("tool_name") ?: ""),
                    thought = thought.ifBlank { null },
                    action = action,
                    risk = ev.str("security_risk"),
                )
                items += item
                byEventId[id] = item
                byToolCall[item.toolCallId] = item
                continue
            }

            "ObservationEvent", "UserRejectObservation" -> {
                val obs = ev.obj("observation") ?: if (kind == "UserRejectObservation") ev else JsonObject(emptyMap())
                val key = ev.str("tool_call_id") ?: ev.str("action_id") ?: ""
                val target = byToolCall[key] ?: byEventId[ev.str("action_id") ?: ""]
                val text = contentText(obs.arr("content"))
                val error = isErrorObservation(obs) || kind == "UserRejectObservation"
                if (target != null) {
                    target.observation = obs
                    target.observationText = listOfNotNull(target.observationText, text.ifBlank { null })
                        .distinct().joinToString("\n").ifBlank { null }
                    target.status = if (error) ActionStatus.ERROR else ActionStatus.DONE
                    target.isError = target.isError || error
                } else {
                    val obsKind = obs.str("kind") ?: kind
                    val item = ActionItem(
                        id = id,
                        timestamp = timestamp,
                        toolCallId = key.ifBlank { id },
                        toolName = ev.str("tool_name") ?: "",
                        actionKind = obsKind,
                        title = actionTitle(obsKind, ev.str("tool_name") ?: ""),
                        observation = obs,
                        observationText = text.ifBlank { null },
                        status = if (error) ActionStatus.ERROR else ActionStatus.DONE,
                        isError = error,
                    )
                    items += item
                    if (key.isNotBlank()) byToolCall[key] = item
                    byEventId[id] = item
                }
                continue
            }

            "AgentErrorEvent" -> {
                val title = ev.str("tool_name")?.let { "Tool gagal: $it" } ?: "Agent error"
                items += ErrorItem(id, timestamp, title, ev.str("error") ?: "Error tidak diketahui")
                continue
            }

            "ConversationErrorEvent" -> {
                val title = ev.str("code")?.let { "Error: $it" } ?: "Conversation error"
                items += ErrorItem(id, timestamp, title, ev.str("detail") ?: "Error tidak diketahui")
                continue
            }
        }
    }

    return items.sortedBy { sortKey(it.timestamp) }
}

private fun mergeAction(a: ActionItem, b: ActionItem): ActionItem {
    val status = when {
        a.status == ActionStatus.ERROR || b.status == ActionStatus.ERROR -> ActionStatus.ERROR
        a.status == ActionStatus.DONE || b.status == ActionStatus.DONE -> ActionStatus.DONE
        else -> ActionStatus.PENDING
    }
    return a.copy(
        thought = a.thought ?: b.thought,
        observation = a.observation ?: b.observation,
        observationText = listOfNotNull(a.observationText, b.observationText)
            .distinct().joinToString("\n").ifBlank { null },
        status = status,
        isError = a.isError || b.isError,
        risk = a.risk ?: b.risk,
    )
}

/** Merge timelines: de-dupe ids, fold observations into actions by tool call, sort ascending. */
fun mergeTimeline(first: List<TimelineItem>, second: List<TimelineItem>): List<TimelineItem> {
    val out = LinkedHashMap<String, TimelineItem>()
    val actionByTool = mutableMapOf<String, String>()

    fun add(item: TimelineItem) {
        if (item is ActionItem) {
            val key = item.toolCallId.ifBlank { item.id }
            val existingId = actionByTool[key]
            val existing = existingId?.let { out[it] as? ActionItem }
            if (existing != null) {
                val merged = mergeAction(existing, item)
                out[existing.id] = merged
                actionByTool[key] = existing.id
                return
            }
            actionByTool[key] = item.id
        }
        out.putIfAbsent(item.id, item)
    }

    first.forEach(::add)
    second.forEach(::add)
    return out.values.sortedBy { sortKey(it.timestamp) }
}

fun latestStatus(items: List<TimelineItem>): String? =
    items.filterIsInstance<StatusItem>().lastOrNull()?.status

fun actionCount(items: List<TimelineItem>): Int =
    items.count { it is ActionItem }
