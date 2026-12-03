package dev.rollink.curhato.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EventCursorTest {
    private fun event(id: String, timestamp: String): JsonObject =
        Json.parseToJsonElement("""{"id":"$id","timestamp":"$timestamp"}""").jsonObject

    @Test
    fun `different raw events with identical timestamp survive cursor reload`() {
        val timestamp = "2026-01-01T00:00:00.123Z"
        val first = event("evt-first", timestamp)
        val second = event("evt-second", timestamp)
        val initial = EventCursor(eventTime(timestamp), setOf("evt-first"))

        val fresh = eventsAfterCursor(listOf(first, second), initial)
        assertEquals(listOf("evt-second"), fresh.mapNotNull(::rawEventId))

        val persisted = advanceEventCursor(initial, fresh)
        assertEquals(initial.timestampMillis, persisted.timestampMillis)
        assertEquals(setOf("evt-first", "evt-second"), persisted.eventIdsAtTimestamp)

        // A process restart reloads the persisted timestamp and boundary IDs.
        val reloaded = EventCursor(persisted.timestampMillis, persisted.eventIdsAtTimestamp.toSet())
        assertTrue(eventsAfterCursor(listOf(first, second), reloaded).isEmpty())
    }

    @Test
    fun `sub-millisecond raw timestamps collapsed to one epoch millisecond do not skip later ID`() {
        val first = event("evt-1", "2026-01-01T00:00:00.123100Z")
        val second = event("evt-2", "2026-01-01T00:00:00.123900Z")
        val firstTime = eventTime(first["timestamp"]!!.toString().trim('"'))
        val secondTime = eventTime(second["timestamp"]!!.toString().trim('"'))
        assertEquals(firstTime, secondTime)

        val cursor = EventCursor(firstTime, setOf("evt-1"))
        val fresh = eventsAfterCursor(listOf(first, second), cursor)

        assertEquals(listOf("evt-2"), fresh.mapNotNull(::rawEventId))
        assertEquals(setOf("evt-1", "evt-2"), advanceEventCursor(cursor, fresh).eventIdsAtTimestamp)
    }

    @Test
    fun `advancing to a later timestamp replaces the old boundary ID set`() {
        val earlier = event("old", "2026-01-01T00:00:00Z")
        val laterA = event("new-a", "2026-01-01T00:00:01Z")
        val laterB = event("new-b", "2026-01-01T00:00:01Z")
        val cursor = EventCursor(eventTime("2026-01-01T00:00:00Z"), setOf("old"))

        val fresh = eventsAfterCursor(listOf(earlier, laterA, laterB), cursor)
        val next = advanceEventCursor(cursor, fresh)

        assertEquals(eventTime("2026-01-01T00:00:01Z"), next.timestampMillis)
        assertEquals(setOf("new-a", "new-b"), next.eventIdsAtTimestamp)
        assertTrue(eventsAfterCursor(listOf(earlier, laterA, laterB), next).isEmpty())
    }

    @Test
    fun `merging equal timestamp snapshots unions boundary IDs`() {
        val timestamp = eventTime("2026-01-01T00:00:00Z")
        val merged = mergeEventCursors(
            EventCursor(timestamp, setOf("evt-a")),
            EventCursor(timestamp, setOf("evt-b")),
        )

        assertEquals(setOf("evt-a", "evt-b"), merged.eventIdsAtTimestamp)
    }
}
