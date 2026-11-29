package dev.rollink.curhato

import dev.rollink.curhato.data.OpenHandsApi
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Optional live contract check. Skipped unless OPENHANDS_API_KEY is exported.
 * It only reads data: profile, conversations, events, files, models, repos.
 */
class LiveApiTest {
    @Test
    fun `real OpenHands endpoints deserialize`() = runBlocking {
        val token = System.getenv("OPENHANDS_API_KEY")
        assumeTrue("OPENHANDS_API_KEY tidak diset", !token.isNullOrBlank())
        val api = OpenHandsApi()

        val me = api.me(token!!)
        assertNotNull("profile id", me.id)

        val page = api.listConversations(token)
        assertTrue("conversation list", page.items.isNotEmpty())
        val conversation = page.items.first { it.sandboxStatus == "RUNNING" }
        val detail = api.conversation(token, conversation.id)
        assertEquals(conversation.id, detail?.id)

        val events = api.events(token, conversation.id)
        assertNotNull("event page", events.items)

        val files = api.files(token, conversation.id)
        assertTrue("workspace files", files.isNotEmpty())

        val models = api.models(token)
        assertTrue("models", models.isNotEmpty())

        val repos = api.repositories(token, "")
        assertTrue("repositories", repos.isNotEmpty())
        val branches = api.branches(token, repos.first().fullName, "")
        assertNotNull("branches", branches)
    }
}
