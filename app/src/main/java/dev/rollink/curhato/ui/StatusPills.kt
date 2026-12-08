package dev.rollink.curhato.ui

import dev.rollink.curhato.data.humanStatus

private val ACTIVE_CONVERSATION_STATUSES = setOf(
    "RUNNING",
    "STARTING",
    "PAUSED",
    "WORKING",
    "WAITING_FOR_SANDBOX",
    "PREPARING_REPOSITORY",
    "RUNNING_SETUP_SCRIPT",
    "SETTING_UP_GIT_HOOKS",
    "SETTING_UP_SKILLS",
    "STARTING_CONVERSATION",
)

/** A shared definition keeps Home grouping and row status affordances consistent. */
fun isActiveConversationStatus(status: String?): Boolean =
    status?.trim()?.uppercase() in ACTIVE_CONVERSATION_STATUSES

fun shouldShowSandboxPill(sandbox: String?, execution: String?): Boolean {
    if (sandbox.isNullOrBlank()) return false
    val sandboxLabel = humanStatus(sandbox)
    val executionLabel = humanStatus(execution)
    return !sandboxLabel.equals(executionLabel, ignoreCase = true)
}

fun homeConnectionLabel(offline: Boolean): String = if (offline) "offline" else "online"

/** LOW is the default risk, so it is noise on every row; only elevated risk is worth a pill. */
fun shouldShowRiskPill(risk: String?): Boolean =
    when (risk?.trim()?.uppercase()) {
        "HIGH", "MEDIUM" -> true
        else -> false
    }
