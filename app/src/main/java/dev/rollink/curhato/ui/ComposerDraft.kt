package dev.rollink.curhato.ui

data class AttachmentDraft(val uri: String, val dataUri: String)

data class ComposerDraft(
    val text: String = "",
    val attachments: List<AttachmentDraft> = emptyList(),
    val processing: Boolean = false,
    val error: String? = null,
) {
    fun canSend(): Boolean =
        !processing && (text.isNotBlank() || attachments.isNotEmpty())

    fun withAttachment(attachment: AttachmentDraft): ComposerDraft =
        if (attachments.size >= MAX_ATTACHMENTS) {
            copy(error = "Maksimal 4 gambar.")
        } else {
            copy(attachments = attachments + attachment, error = null)
        }

    fun withoutAttachment(uri: String): ComposerDraft =
        copy(attachments = attachments.filterNot { it.uri == uri })

    fun cleared(): ComposerDraft = ComposerDraft()

    private companion object {
        const val MAX_ATTACHMENTS = 4
    }
}
