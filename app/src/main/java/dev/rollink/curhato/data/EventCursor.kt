package dev.rollink.curhato.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * A timestamp high-water mark plus every stable raw event ID observed at that
 * exact millisecond. IDs are taken before timeline normalization so folded or
 * skipped event kinds still contribute to the cursor boundary.
 */
data class EventCursor(
    val timestampMillis: Long,
    val eventIdsAtTimestamp: Set<String> = emptySet(),
)

internal fun rawEventId(event: JsonObject): String? =
    event["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

private fun rawEventTime(event: JsonObject): Long =
    event["timestamp"]?.jsonPrimitive?.contentOrNull?.let(::eventTime) ?: 0L

/** Returns raw events strictly newer than the cursor, plus unseen IDs at its boundary. */
fun eventsAfterCursor(items: List<JsonObject>, cursor: EventCursor): List<JsonObject> =
    items.filter { event ->
        val id = rawEventId(event) ?: return@filter false
        val timestamp = rawEventTime(event)
        timestamp > 0L && (
            timestamp > cursor.timestampMillis ||
                (timestamp == cursor.timestampMillis && id !in cursor.eventIdsAtTimestamp)
            )
    }

/** Advances the high-water mark and records IDs for every fresh event at its boundary. */
fun advanceEventCursor(cursor: EventCursor, fresh: List<JsonObject>): EventCursor {
    val valid = fresh.filter { rawEventId(it) != null && rawEventTime(it) > 0L }
    val latest = valid.maxOfOrNull(::rawEventTime) ?: return cursor
    if (latest < cursor.timestampMillis) return cursor

    val idsAtLatest = valid.asSequence()
        .filter { rawEventTime(it) == latest }
        .mapNotNull(::rawEventId)
        .toSet()
    return if (latest > cursor.timestampMillis) {
        EventCursor(latest, idsAtLatest)
    } else {
        cursor.copy(eventIdsAtTimestamp = cursor.eventIdsAtTimestamp + idsAtLatest)
    }
}

/** Merges concurrent service/worker snapshots without losing IDs at an equal boundary. */
fun mergeEventCursors(first: EventCursor, second: EventCursor): EventCursor = when {
    first.timestampMillis > second.timestampMillis -> first
    second.timestampMillis > first.timestampMillis -> second
    else -> first.copy(eventIdsAtTimestamp = first.eventIdsAtTimestamp + second.eventIdsAtTimestamp)
}
