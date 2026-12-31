package com.fernandocorreia.khepri.feature.crews.ui.chat

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/** How far from the newest message still counts as being at it. */
private val TOLERANCE = 40.dp

/** The end of a channel, as far as following it goes. */
internal data class ChannelEnd(val seq: Long, val isMine: Boolean, val outgoing: Int) {
    /**
     * Somebody at the newest message goes on to the next one, and somebody reading history stays where they are, unless
     * what came is their own.
     */
    fun follows(before: ChannelEnd, wasAtEnd: Boolean): Boolean =
        outgoing > before.outgoing || seq > before.seq && (wasAtEnd || isMine)
}

/** For a list laid out in reverse, the newest message first. */
internal fun LazyListState.isAtEnd(tolerance: Int): Boolean =
    firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset <= tolerance

@Composable internal fun endTolerance(): Int = with(LocalDensity.current) { TOLERANCE.roundToPx() }

/** Keeps [list] at the [end] of the channel. */
@Composable
internal fun FollowEnd(list: LazyListState, end: ChannelEnd) {
    val tolerance = endTolerance()
    val last = remember { arrayOf(end) }
    // After the new rows are known and before they are laid out: the list still says where it was.
    SideEffect {
        if (end.follows(last[0], list.isAtEnd(tolerance))) list.requestScrollToItem(0)
        last[0] = end
    }
}
