package dev.rollink.curhato.ui

data class AttachmentDraft(val uri: String, val dataUri: String)

data class ComposerDraft(
    val text: String = "",
    val attachments: List<AttachmentDraft> = emptyList(),
    val processing: Boolean = false,
    val error: String? = null,
) {
    fun canSend(sending: Boolean = false): Boolean =
        !sending && !processing && (text.isNotBlank() || attachments.isNotEmpty())

    fun withAttachment(attachment: AttachmentDraft): ComposerDraft =
        if (attachments.size >= MAX_ATTACHMENTS) {
            copy(error = "Maksimal 4 gambar.")
        } else {
            copy(attachments = attachments + attachment, error = null)
        }

    fun withAttachments(items: List<AttachmentDraft>): ComposerDraft {
        val remaining = (MAX_ATTACHMENTS - attachments.size).coerceAtLeast(0)
        val unique = items.filterNot { candidate -> attachments.any { it.uri == candidate.uri } }
        val accepted = unique.take(remaining)
        val ignored = items.size - accepted.size
        return copy(
            attachments = attachments + accepted,
            error = if (ignored > 0) "Maksimal 4 gambar; $ignored diabaikan." else null,
        )
    }

    fun withoutAttachment(uri: String): ComposerDraft =
        copy(attachments = attachments.filterNot { it.uri == uri })

    fun cleared(): ComposerDraft = ComposerDraft()

    private companion object {
        const val MAX_ATTACHMENTS = 4
    }
}
