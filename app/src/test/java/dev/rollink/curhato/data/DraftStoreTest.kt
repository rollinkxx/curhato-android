package dev.rollink.curhato.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DraftStoreTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val store get() = context.getSharedPreferences("curhato-drafts", Context.MODE_PRIVATE)

    @Before
    fun clearDrafts() {
        store.edit().clear().commit()
    }

    @Test
    fun draftsAreIndependentPerConversation() {
        DraftStore.save(context, "conversation-a", "draft A")
        DraftStore.save(context, "conversation-b", "draft B")

        assertEquals("draft A", DraftStore.load(context, "conversation-a"))
        assertEquals("draft B", DraftStore.load(context, "conversation-b"))
    }

    @Test
    fun blankDraftRemovesOnlyItsConversationEntry() {
        DraftStore.save(context, "conversation-a", "keep me")
        DraftStore.save(context, "conversation-b", "remove me")

        DraftStore.save(context, "conversation-b", "  \n  ")

        assertEquals("keep me", DraftStore.load(context, "conversation-a"))
        assertEquals("", DraftStore.load(context, "conversation-b"))
    }

    @Test
    fun draftIsBoundedToFourThousandCharacters() {
        val oversized = "x".repeat(4_500)

        DraftStore.save(context, "conversation-a", oversized)

        assertEquals(4_000, DraftStore.load(context, "conversation-a").length)
    }

    @Test
    fun clearAllRemovesEveryConversationDraft() {
        DraftStore.save(context, "conversation-a", "A")
        DraftStore.save(context, "conversation-b", "B")

        DraftStore.clearAll(context)

        assertTrue(DraftStore.load(context, "conversation-a").isEmpty())
        assertTrue(DraftStore.load(context, "conversation-b").isEmpty())
    }
}
