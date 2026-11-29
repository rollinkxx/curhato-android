package dev.rollink.curhato.ui

import dev.rollink.curhato.data.humanStatus

fun shouldShowSandboxPill(sandbox: String?, execution: String?): Boolean {
    if (sandbox.isNullOrBlank()) return false
    val sandboxLabel = humanStatus(sandbox)
    val executionLabel = humanStatus(execution)
    return !sandboxLabel.equals(executionLabel, ignoreCase = true)
}

fun homeConnectionLabel(offline: Boolean): String = if (offline) "offline" else "online"
