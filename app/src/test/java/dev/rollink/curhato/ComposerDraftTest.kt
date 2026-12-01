package dev.rollink.curhato

import dev.rollink.curhato.ui.AttachmentDraft
import dev.rollink.curhato.ui.ComposerDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposerDraftTest {
    private fun image(n: Int) = AttachmentDraft("content://image/$n", "data:image/jpeg;base64,AA")

    @Test
    fun `empty draft cannot send`() {
        assertFalse(ComposerDraft().canSend())
    }

    @Test
    fun `text or image enables send`() {
        assertTrue(ComposerDraft(text = "halo").canSend())
        assertTrue(ComposerDraft(attachments = listOf(image(1))).canSend())
    }

    @Test
    fun `processing blocks send`() {
        assertFalse(ComposerDraft(text = "halo", processing = true).canSend())
    }

    @Test
    fun `an in-flight send blocks a second submit`() {
        assertFalse(ComposerDraft(text = "halo").canSend(sending = true))
        assertTrue(ComposerDraft(text = "halo").canSend(sending = false))
    }

    @Test
    fun `fifth image is rejected with an error`() {
        val four = (1..4).fold(ComposerDraft()) { draft, n -> draft.withAttachment(image(n)) }
        assertEquals(4, four.attachments.size)
        val fifth = four.withAttachment(image(5))
        assertEquals(4, fifth.attachments.size)
        assertEquals("Maksimal 4 gambar.", fifth.error)
    }

    @Test
    fun `batch attachments are added up to four`() {
        val two = ComposerDraft().withAttachments(listOf(image(1), image(2)))
        assertEquals(2, two.attachments.size)
        assertTrue(two.canSend())
        val full = ComposerDraft(attachments = (1..3).map(::image))
            .withAttachments(listOf(image(4), image(5)))
        assertEquals(4, full.attachments.size)
        assertEquals("Maksimal 4 gambar; 1 diabaikan.", full.error)
    }

    @Test
    fun `batch ignores duplicate uri`() {
        val draft = ComposerDraft(attachments = listOf(image(1)))
            .withAttachments(listOf(image(1), image(2)))
        assertEquals(2, draft.attachments.size)
    }

    @Test
    fun `remove attachment by uri`() {
        val draft = ComposerDraft(attachments = listOf(image(1), image(2)))
        assertEquals(1, draft.withoutAttachment("content://image/1").attachments.size)
    }

    @Test
    fun `clear resets text attachments and error`() {
        val cleared = ComposerDraft(
            text = "halo",
            attachments = listOf(image(1)),
            processing = true,
            error = "gagal",
        ).cleared()
        assertEquals(ComposerDraft(), cleared)
    }
}
