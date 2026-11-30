package dev.rollink.curhato.data

import java.net.URI

fun normalizeBaseUrl(raw: String): String? {
    val trimmed = raw.trim().trimEnd('/')
    if (!trimmed.startsWith("https://")) return null
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
    if (uri.host.isNullOrBlank()) return null
    return trimmed
}
