package dev.rollink.curhato.ui

data class TimelineWindow(
    val hasOlder: Boolean,
    val itemCount: Int,
    val streaming: Boolean,
) {
    val lastItemIndex: Int
        get() = if (itemCount <= 0) {
            0
        } else {
            (if (hasOlder) 1 else 0) + itemCount + (if (streaming) 1 else 0)
        }
}

fun isNearBottom(lastVisibleIndex: Int, totalItems: Int, threshold: Int = 2): Boolean =
    totalItems <= 0 || lastVisibleIndex >= totalItems - 1 - threshold
