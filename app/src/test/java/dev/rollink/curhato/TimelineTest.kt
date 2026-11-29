package dev.rollink.curhato

import dev.rollink.curhato.data.ActionItem
import dev.rollink.curhato.data.ActionStatus
import dev.rollink.curhato.data.DiffKind
import dev.rollink.curhato.data.MessageItem
import dev.rollink.curhato.data.Role
import dev.rollink.curhato.data.StatusItem
import dev.rollink.curhato.data.ansiSpans
import dev.rollink.curhato.data.assertSafePath
import dev.rollink.curhato.data.buildFileTree
import dev.rollink.curhato.data.diffLines
import dev.rollink.curhato.data.mergeTimeline
import dev.rollink.curhato.data.normalizeEvents
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

private fun event(json: String): JsonObject = Json.parseToJsonElement(json).jsonObject

class TimelineTest {
    @Test
    fun `user and assistant messages are normalized`() {
        val items = normalizeEvents(
            listOf(
                event(
                    """{"id":"m1","timestamp":"2026-01-01T00:00:00Z","kind":"MessageEvent","llm_message":{"role":"user","content":[{"type":"text","text":"hello"}]}}""",
                ),
                event(
                    """{"id":"m2","timestamp":"2026-01-01T00:00:01Z","kind":"MessageEvent","llm_message":{"role":"assistant","content":[{"type":"text","text":"working"}]}}""",
                ),
            ),
        )
        assertEquals(2, items.size)
        assertEquals("hello", (items[0] as MessageItem).text)
        assertEquals(Role.USER, (items[0] as MessageItem).role)
        assertEquals(Role.AGENT, (items[1] as MessageItem).role)
    }

    @Test
    fun `observation folds into its action by tool call id`() {
        val items = normalizeEvents(
            listOf(
                event(
                    """{"id":"a1","timestamp":"2026-01-01T00:00:00Z","kind":"ActionEvent","tool_call_id":"t1","tool_name":"terminal","action":{"kind":"TerminalAction","command":"ls"}}""",
                ),
                event(
                    """{"id":"o1","timestamp":"2026-01-01T00:00:01Z","kind":"ObservationEvent","tool_call_id":"t1","observation":{"kind":"TerminalObservation","content":[{"type":"text","text":"a.txt"}],"is_error":false}}""",
                ),
            ),
        )
        assertEquals(1, items.size)
        val action = items[0] as ActionItem
        assertEquals(ActionStatus.DONE, action.status)
        assertEquals("a.txt", action.observationText)
        assertEquals("ls", action.action?.get("command")?.toString()?.trim('"'))
    }

    @Test
    fun `failed observation marks action as error`() {
        val items = normalizeEvents(
            listOf(
                event(
                    """{"id":"a1","timestamp":"2026-01-01T00:00:00Z","kind":"ActionEvent","tool_call_id":"t1","action":{"kind":"TerminalAction"}}""",
                ),
                event(
                    """{"id":"o1","timestamp":"2026-01-01T00:00:01Z","kind":"ObservationEvent","tool_call_id":"t1","observation":{"is_error":true,"content":[{"type":"text","text":"boom"}]}}""",
                ),
            ),
        )
        val action = items[0] as ActionItem
        assertEquals(ActionStatus.ERROR, action.status)
        assertTrue(action.isError)
    }

    @Test
    fun `security analysis attaches risk to action`() {
        val items = normalizeEvents(
            listOf(
                event(
                    """{"id":"a1","timestamp":"2026-01-01T00:00:00Z","kind":"ActionEvent","tool_call_id":"t1","action":{"kind":"TerminalAction"}}""",
                ),
                event(
                    """{"id":"s1","timestamp":"2026-01-01T00:00:01Z","kind":"SecurityAnalysisEvent","risks":{"a1":"HIGH"}}""",
                ),
            ),
        )
        assertEquals("HIGH", (items[0] as ActionItem).risk)
    }

    @Test
    fun `execution status becomes a status item`() {
        val items = normalizeEvents(
            listOf(
                event(
                    """{"id":"s1","timestamp":"2026-01-01T00:00:00Z","kind":"ConversationStateUpdateEvent","key":"execution_status","value":"running"}""",
                ),
            ),
        )
        assertEquals(1, items.size)
        assertEquals("running", (items[0] as StatusItem).status)
    }

    @Test
    fun `merge dedupes by tool call and sorts`() {
        val first = normalizeEvents(
            listOf(
                event(
                    """{"id":"a1","timestamp":"2026-01-01T00:00:00Z","kind":"ActionEvent","tool_call_id":"t1","action":{"kind":"TerminalAction"}}""",
                ),
            ),
        )
        val second = normalizeEvents(
            listOf(
                event(
                    """{"id":"o1","timestamp":"2026-01-01T00:00:01Z","kind":"ObservationEvent","tool_call_id":"t1","observation":{"content":[{"type":"text","text":"done"}]}}""",
                ),
                event(
                    """{"id":"m1","timestamp":"2026-01-01T00:00:02Z","kind":"MessageEvent","llm_message":{"role":"assistant","content":[{"type":"text","text":"ok"}]}}""",
                ),
            ),
        )
        val merged = mergeTimeline(first, second)
        assertEquals(2, merged.size)
        assertEquals("done", (merged[0] as ActionItem).observationText)
        assertTrue(merged[1] is MessageItem)
    }
}

class PathGuardTest {
    @Test
    fun `valid relative path is normalized`() {
        assertEquals("src/main/App.kt", assertSafePath("./src//main/App.kt"))
    }

    @Test
    fun `traversal is rejected`() {
        listOf("../etc/passwd", "src/../../etc/passwd", "/etc/passwd", "C:\\secret", "a\\b").forEach { path ->
            try {
                assertSafePath(path)
                fail("should reject $path")
            } catch (_: IllegalArgumentException) {
                // expected
            }
        }
    }
}

class FileTreeTest {
    @Test
    fun `tree nests and dedupes paths`() {
        val tree = buildFileTree(
            listOf("a/b.txt", "a/c.txt", "a/b.txt", "d.txt"),
        )
        assertEquals(2, tree.size)
        val a = tree.first { it.name == "a" }
        assertTrue(a.isDirectory)
        assertEquals(2, a.children.size)
        assertTrue(tree.any { it.name == "d.txt" && !it.isDirectory })
    }
}

class FormatTest {
    @Test
    fun `ansi escapes are parsed into colored spans`() {
        val spans = ansiSpans("\u001B[31mred\u001B[0m plain")
        assertEquals("red", spans.first().text)
        assertNotNull(spans.first().color)
        assertTrue(spans.last().text.contains("plain"))
    }

    @Test
    fun `diff keeps equal lines and marks changes`() {
        val diff = diffLines("a\nb", "a\nc")
        assertTrue(diff.any { it.kind == DiffKind.SAME && it.text == "a" })
        assertTrue(diff.any { it.kind == DiffKind.REMOVED && it.text == "b" })
        assertTrue(diff.any { it.kind == DiffKind.ADDED && it.text == "c" })
    }
}
