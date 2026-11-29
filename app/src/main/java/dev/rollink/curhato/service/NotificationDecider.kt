package dev.rollink.curhato.service

import dev.rollink.curhato.data.ErrorItem
import dev.rollink.curhato.data.MessageItem
import dev.rollink.curhato.data.Role
import dev.rollink.curhato.data.StatusItem
import dev.rollink.curhato.data.TimelineItem

data class NotificationDecision(
    val text: String,
    val done: Boolean,
)

fun decideNotification(items: List<TimelineItem>): NotificationDecision? {
    val error = items.filterIsInstance<ErrorItem>().lastOrNull()
    if (error != null) return NotificationDecision(error.detail, done = true)
    val agent = items.filterIsInstance<MessageItem>().lastOrNull { it.role == Role.AGENT }
    if (agent != null) return NotificationDecision(agent.text, done = false)
    val status = items.filterIsInstance<StatusItem>().lastOrNull()?.status
    return when (status) {
        "finished" -> NotificationDecision("Agent selesai.", done = true)
        "error" -> NotificationDecision("Agent mengalami error.", done = true)
        else -> null
    }
}
