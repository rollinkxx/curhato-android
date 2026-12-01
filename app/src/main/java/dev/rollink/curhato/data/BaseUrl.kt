package dev.rollink.curhato.data

import java.net.URI

fun normalizeBaseUrl(raw: String): String? {
    val trimmed = raw.trim().trimEnd('/')
    if (!trimmed.startsWith("https://")) return null
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    if (uri.host.isNullOrBlank()) return null
    return trimmed
}

/** Host and port that receive the user's token; both URLs must agree before a credential is sent. */
data class Origin(val scheme: String, val host: String, val port: Int)

fun originOf(raw: String): Origin? {
    val uri = runCatching { URI(raw.trim()) }.getOrNull() ?: return null
    val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
    val scheme = uri.scheme?.lowercase() ?: return null
    if (scheme != "https") return null
    return Origin(scheme, host.lowercase(), if (uri.port > 0) uri.port else 443)
}

fun sameOrigin(base: String, candidate: String): Boolean {
    val left = originOf(base) ?: return false
    val right = originOf(candidate) ?: return false
    return left == right
}
