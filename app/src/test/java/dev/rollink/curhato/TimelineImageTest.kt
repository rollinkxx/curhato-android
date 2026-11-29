package dev.rollink.curhato

import dev.rollink.curhato.data.MessageItem
import dev.rollink.curhato.data.normalizeEvents
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineImageTest {
    private fun message(content: String) = Json.parseToJsonElement(
        """{"id":"1","timestamp":"2026-11-29T17:00:00","kind":"MessageEvent","llm_message":{"role":"user","content":$content}}""",
    ).jsonObject

    @Test
    fun `text and image are both kept`() {
        val item = normalizeEvents(
            listOf(
                message(
                    """[{"type":"text","text":"lihat"},{"type":"image","image_urls":["data:image/png;base64,AA"]}]""",
                ),
            ),
        ).filterIsInstance<MessageItem>().single()
        assertEquals("lihat", item.text)
        assertEquals(listOf("data:image/png;base64,AA"), item.images)
    }

    @Test
    fun `image-only message is not dropped`() {
        val item = normalizeEvents(
            listOf(message("""[{"type":"image","image_urls":["https://example.com/a.png"]}]""")),
        ).filterIsInstance<MessageItem>().single()
        assertEquals("", item.text)
        assertEquals(listOf("https://example.com/a.png"), item.images)
    }
}
