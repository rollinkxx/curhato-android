package dev.rollink.curhato.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CacheStoreTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val root: File get() = File(context.filesDir, "curhato-cache")

    @Before
    fun cleanCache() {
        root.deleteRecursively()
    }

    @Test
    fun `clear removes only this user files`() {
        val alice = CacheStore(context, "alice")
        val bob = CacheStore(context, "bob")
        alice.saveConversations(ConversationPage(nextPageId = "alice"))
        bob.saveConversations(ConversationPage(nextPageId = "bob"))

        alice.clear()

        assertNull(alice.loadConversations())
        assertEquals("bob", bob.loadConversations()?.nextPageId)
    }

    @Test
    fun `sanitized user keys do not collide`() {
        val slash = CacheStore(context, "a/b")
        val question = CacheStore(context, "a?b")
        slash.saveConversations(ConversationPage(nextPageId = "slash"))
        question.saveConversations(ConversationPage(nextPageId = "question"))

        assertEquals("slash", slash.loadConversations()?.nextPageId)
        assertEquals("question", question.loadConversations()?.nextPageId)
        slash.clear()
        assertEquals("question", question.loadConversations()?.nextPageId)
    }

    @Test
    fun `conversation identifiers that sanitize alike do not collide`() {
        val store = CacheStore(context, "events")
        store.saveEvents("a/b", EventPage(nextPageId = "slash"))
        store.saveEvents("a?b", EventPage(nextPageId = "question"))

        assertEquals("slash", store.loadEvents("a/b")?.nextPageId)
        assertEquals("question", store.loadEvents("a?b")?.nextPageId)
    }

    @Test
    fun `expired cache is discarded and invalid cache is removed`() {
        val store = CacheStore(context, "ttl")
        store.saveConversations(ConversationPage(nextPageId = "old"))
        val saved = File(root, "u-${digest("ttl")}-conversations.json")
        saved.setLastModified(System.currentTimeMillis() - 8L * 24 * 60 * 60 * 1000)

        assertNull(store.loadConversations())
        assertTrue(!saved.exists())

        saved.writeText("not json")
        assertNull(store.loadConversations())
        assertTrue(!saved.exists())
    }

    @Test
    fun `oldest file is evicted deterministically when per-user file limit exceeded`() {
        val store = CacheStore(context, "bounded")
        root.mkdirs()
        val prefix = "u-${digest("bounded")}-"
        val baseTime = System.currentTimeMillis() - 60_000
        repeat(200) { index ->
            File(root, "${prefix}old-$index.json").apply {
                writeText("x")
                setLastModified(baseTime + index)
            }
        }
        File(root, "other-user-keep.json").writeText("keep")

        store.saveConversations(ConversationPage(nextPageId = "new"))

        assertTrue(!File(root, "${prefix}old-0.json").exists())
        assertTrue(File(root, "${prefix}old-199.json").exists())
        assertTrue(File(root, "other-user-keep.json").exists())
        assertEquals(200, root.listFiles()!!.count { it.name.startsWith(prefix) })
    }

    @Test
    fun `oversized old file is evicted before it can be loaded`() {
        val store = CacheStore(context, "bytes")
        root.mkdirs()
        val oversized = File(root, "u-${digest("bytes")}-legacy.json")
        oversized.createNewFile()
        RandomAccessFile(oversized, "rw").use { it.setLength(20L * 1024 * 1024 + 1) }
        oversized.setLastModified(System.currentTimeMillis() - 60_000)

        assertNull(store.loadConversations())
        assertTrue(!oversized.exists())
    }

    private fun digest(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
}
