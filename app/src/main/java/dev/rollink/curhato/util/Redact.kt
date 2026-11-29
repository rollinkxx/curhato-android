package dev.rollink.curhato.util

private val BEARER = Regex("(?i)Bearer\\s+[A-Za-z0-9._~+/=-]+")
private val SECRET_PAIR = Regex("(?i)(authorization|api[_-]?key|session[_-]?api[_-]?key|token)\\s*[:=]\\s*[^\\s,;]+")

fun redactToken(text: String, token: String?): String {
    var result = text
    if (!token.isNullOrBlank() && token.length >= 6) result = result.replace(token, "***")
    result = result.replace(BEARER, "Bearer ***")
    result = result.replace(SECRET_PAIR) { match ->
        val key = match.groupValues[1]
        "$key=***"
    }
    return result
}

fun redactHeaders(headers: Map<String, String>): Map<String, String> = headers.mapValues { (key, value) ->
    val sensitive = listOf("authorization", "api_key", "api-key", "session", "token")
        .any { key.contains(it, ignoreCase = true) }
    if (sensitive) "***" else value
}
