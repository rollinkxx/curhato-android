package dev.rollink.curhato.data

private val WAKE_STATUSES = setOf("PAUSED", "STARTING", "MISSING", "ERROR")

fun needsSandboxWake(status: String?): Boolean =
    status?.uppercase() in WAKE_STATUSES

fun isSandboxInactiveError(detail: String): Boolean {
    val text = detail.lowercase()
    return listOf("sandbox", "not running", "paused", "inactive", "not active", "sleeping")
        .any { it in text }
}
