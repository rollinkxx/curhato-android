package dev.rollink.curhato.data

private val WAKE_STATUSES = setOf("PAUSED", "STARTING", "MISSING", "ERROR")

fun needsSandboxWake(status: String?): Boolean =
    status?.uppercase() in WAKE_STATUSES

/** Recognize only explicit inactive-state phrases, not arbitrary errors mentioning a sandbox. */
fun isSandboxInactiveError(detail: String): Boolean {
    val text = detail.lowercase().replace('_', ' ').replace('-', ' ')
    val state = "(?:not running|not active|inactive|sleeping|paused)"
    val subject = "(?:sandbox|runtime|environment|conversation)"
    val subjectThenState = Regex("\\b$subject\\b(?:\\s+(?:is|currently|has been))?\\s+$state\\b")
    val stateThenSubject = Regex("\\b$state\\s+$subject\\b")
    return subjectThenState.containsMatchIn(text) || stateThenSubject.containsMatchIn(text)
}
