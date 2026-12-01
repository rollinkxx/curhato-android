package dev.rollink.curhato.data

import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private val timezoneRe = Regex("[zZ]$|[+-]\\d{2}:?\\d{2}$")

fun hasTimezone(ts: String): Boolean = timezoneRe.containsMatchIn(ts)

fun eventTime(ts: String?): Long {
    if (ts.isNullOrBlank()) return 0
    val normalized = if (hasTimezone(ts)) ts else "${ts}Z"
    return runCatching { Instant.parse(normalized).toEpochMilli() }.getOrDefault(0)
}

fun relativeTime(iso: String?): String {
    val ms = eventTime(iso)
    if (ms == 0L) return "—"
    val delta = abs(System.currentTimeMillis() - ms) / 1000
    return when {
        delta < 60 -> "baru saja"
        delta < 3600 -> "${delta / 60} mnt lalu"
        delta < 86_400 -> "${delta / 3600} jam lalu"
        delta < 604_800 -> "${delta / 86_400} hr lalu"
        else -> {
            val dt = runCatching {
                LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), ZoneOffset.UTC)
            }.getOrNull()
            dt?.format(DateTimeFormatter.ofPattern("d MMM")) ?: "—"
        }
    }
}

fun humanStatus(status: String?): String = when (status?.uppercase()) {
    null, "" -> "—"
    "RUNNING" -> "Running"
    "STARTING" -> "Starting"
    "PAUSED" -> "Paused"
    "MISSING" -> "Missing"
    "ERROR" -> "Error"
    "IDLE" -> "Idle"
    "WAITING_FOR_CONFIRMATION" -> "Waiting"
    "FINISHED" -> "Finished"
    "STUCK" -> "Stuck"
    "DELETING" -> "Deleting"
    "WORKING" -> "Queued"
    "WAITING_FOR_SANDBOX" -> "Menunggu sandbox"
    "PREPARING_REPOSITORY" -> "Menyiapkan repo"
    "RUNNING_SETUP_SCRIPT" -> "Setup script"
    "SETTING_UP_GIT_HOOKS" -> "Git hooks"
    "SETTING_UP_SKILLS" -> "Memuat skills"
    "STARTING_CONVERSATION" -> "Menyalakan agent"
    "READY" -> "Siap"
    else -> status.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
}

fun formatCost(cost: Double?): String = "$" + String.format(java.util.Locale.US, "%.2f", cost ?: 0.0)

fun compactNumber(value: Long): String = when {
    value >= 1_000_000_000 -> String.format(java.util.Locale.US, "%.1fB", value / 1_000_000_000.0)
    value >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", value / 1_000_000.0)
    value >= 1_000 -> String.format(java.util.Locale.US, "%.1fK", value / 1_000.0)
    else -> value.toString()
}

fun durationText(sinceMs: Long): String {
    val d = Duration.ofMillis((System.currentTimeMillis() - sinceMs).coerceAtLeast(0))
    return "${d.seconds}s"
}

data class AnsiSpan(val text: String, val color: Int?, val bold: Boolean = false)

/** ANSI colours tuned for the dark surfaces. */
internal val ANSI_NORMAL = listOf(
    0xFF6B7590, 0xFFFB7185, 0xFF34D399, 0xFFFBBF24,
    0xFF60A5FA, 0xFFA78BFA, 0xFF5EEAD4, 0xFFE8ECF8,
).map { it.toInt() }

internal val ANSI_BRIGHT = listOf(
    0xFFA9B2C9, 0xFFFB7185, 0xFF34D399, 0xFFFBBF24,
    0xFF60A5FA, 0xFFA78BFA, 0xFF5EEAD4, 0xFFE8ECF8,
).map { it.toInt() }

/** Dark ANSI colours are unreadable on a light terminal surface; map them to a dark twin. */
private val ANSI_ON_LIGHT = mapOf(
    0xFF6B7590.toInt() to 0xFF5B6475.toInt(),
    0xFFA9B2C9.toInt() to 0xFF374151.toInt(),
    0xFFFB7185.toInt() to 0xFFBE123C.toInt(),
    0xFF34D399.toInt() to 0xFF047857.toInt(),
    0xFFFBBF24.toInt() to 0xFFB45309.toInt(),
    0xFF60A5FA.toInt() to 0xFF1D4ED8.toInt(),
    0xFFA78BFA.toInt() to 0xFF6D28D9.toInt(),
    0xFF5EEAD4.toInt() to 0xFF0F766E.toInt(),
    0xFFE8ECF8.toInt() to 0xFF111827.toInt(),
)

fun adaptAnsiColor(argb: Int, isDark: Boolean): Int = if (isDark) argb else ANSI_ON_LIGHT[argb] ?: argb

private val ansiRe = Regex("\u001B\\[[0-9;]*m")
private val otherAnsiRe = Regex("\u001B\\[[0-9;?]*[A-Za-z]")

/** Parse a small SGR subset into spans; unknown escapes are stripped. */
fun ansiSpans(input: String): List<AnsiSpan> {
    val spans = mutableListOf<AnsiSpan>()
    var color: Int? = null
    var bold = false
    var last = 0
    for (match in ansiRe.findAll(input)) {
        if (match.range.first > last) {
            spans += AnsiSpan(input.substring(last, match.range.first), color, bold)
        }
        val codes = match.value.removePrefix("\u001B[").removeSuffix("m")
            .split(';').mapNotNull { it.toIntOrNull() }
        for (code in codes.ifEmpty { listOf(0) }) {
            when (code) {
                0 -> { color = null; bold = false }
                1 -> bold = true
                22 -> bold = false
                30, 31, 32, 33, 34, 35, 36, 37 -> color = ANSI_NORMAL[code - 30]
                90, 91, 92, 93, 94, 95, 96, 97 -> color = ANSI_BRIGHT[code - 90]
            }
        }
        last = match.range.last + 1
    }
    if (last < input.length) spans += AnsiSpan(input.substring(last), color, bold)
    return spans.map { it.copy(text = otherAnsiRe.replace(it.text, "")) }.filter { it.text.isNotEmpty() }
}

enum class DiffKind { SAME, ADDED, REMOVED }

data class DiffLine(val kind: DiffKind, val text: String)

fun diffPatch(path: String?, lines: List<DiffLine>): String = buildString {
    val name = path?.takeIf { it.isNotBlank() } ?: "file"
    appendLine("--- a/$name")
    appendLine("+++ b/$name")
    for (line in lines) {
        val prefix = when (line.kind) {
            DiffKind.ADDED -> "+"
            DiffKind.REMOVED -> "-"
            DiffKind.SAME -> " "
        }
        appendLine(prefix + line.text)
    }
}

fun diffLines(oldText: String, newText: String): List<DiffLine> {
    val a = oldText.split('\n')
    val b = newText.split('\n')
    if (a.size > 1200 || b.size > 1200) {
        return a.map { DiffLine(DiffKind.REMOVED, it) } + b.map { DiffLine(DiffKind.ADDED, it) }
    }
    val n = a.size
    val m = b.size
    val dp = Array(n + 1) { IntArray(m + 1) }
    for (i in n - 1 downTo 0) {
        for (j in m - 1 downTo 0) {
            dp[i][j] = if (a[i] == b[j]) dp[i + 1][j + 1] + 1 else maxOf(dp[i + 1][j], dp[i][j + 1])
        }
    }
    val out = mutableListOf<DiffLine>()
    var i = 0
    var j = 0
    while (i < n && j < m) {
        when {
            a[i] == b[j] -> { out += DiffLine(DiffKind.SAME, a[i]); i++; j++ }
            dp[i + 1][j] >= dp[i][j + 1] -> { out += DiffLine(DiffKind.REMOVED, a[i]); i++ }
            else -> { out += DiffLine(DiffKind.ADDED, b[j]); j++ }
        }
    }
    while (i < n) { out += DiffLine(DiffKind.REMOVED, a[i]); i++ }
    while (j < m) { out += DiffLine(DiffKind.ADDED, b[j]); j++ }
    return out
}
