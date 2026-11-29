package dev.rollink.curhato

import dev.rollink.curhato.data.InitialMessage
import dev.rollink.curhato.data.TextPart
import dev.rollink.curhato.data.OpenHandsApi
import dev.rollink.curhato.data.ImagePart
import dev.rollink.curhato.data.SendMessageBody
import dev.rollink.curhato.data.StartConversationBody
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModeTest {
    @Test
    fun `launch form defaults to plan`() {
        assertEquals("plan", LaunchForm().agentType)
    }

    @Test
    fun `plan and code modes are serialized in the create body`() {
        val json = OpenHandsApi.defaultJson()
        fun body(mode: String) = StartConversationBody(
            initialMessage = InitialMessage(content = listOf(TextPart("explore"))),
            agentType = mode,
        )
        assertTrue(json.encodeToString(body("plan")).contains("\"agent_type\":\"plan\""))
        assertTrue(json.encodeToString(body("default")).contains("\"agent_type\":\"default\""))
    }

    @Test
    fun `image content is serialized as image_urls`() {
        val json = OpenHandsApi.defaultJson()
        val text = json.encodeToString(
            SendMessageBody(
                content = listOf(
                    TextPart("lihat ini"),
                    ImagePart(listOf("data:image/jpeg;base64,AA")),
                ),
            ),
        )
        assertTrue(text.contains("\"type\":\"text\""))
        assertTrue(text.contains("\"type\":\"image\""))
        assertTrue(text.contains("\"image_urls\""))
    }
}
