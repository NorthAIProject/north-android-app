package com.fernandocorreia.khepri.feature.reviews.ui.weekly

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import kotlinx.coroutines.flow.collectLatest

/**
 * Rows of a lazy list moved by a handle (iOS `onMove`). A row follows the finger from where it was; when its middle
 * passes into another row it takes that place through [onMove], and the list scrolls while it is held at an edge.
 */
internal class RowDrag(val list: LazyListState, private val onMove: (key: Any, before: LazyListItemInfo) -> Unit) {
    /** The row held, and where its top is among the list's rows. */
    var held by mutableStateOf<Any?>(null)
        private set

    private var top by mutableFloatStateOf(0f)

    private fun row(key: Any?): LazyListItemInfo? = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    fun start(key: Any) {
        val row = row(key) ?: return
        top = row.offset.toFloat()
        held = key
    }

    fun dragBy(pixels: Float) {
        top += pixels
        settle()
    }

    fun end(key: Any) {
        if (held == key) held = null
    }

    /** How far the row [key] is drawn from its place: with the finger, but never out of the list. */
    fun shift(key: Any): Float {
        val row = row(key)?.takeIf { key == held } ?: return 0f
        return top - overhang() - row.offset
    }

    private fun settle() {
        val row = row(held) ?: return
        val rows = list.layoutInfo.visibleItemsInfo.filter { it.contentType == ROW }
        // Held past the first or last row in view, it goes on taking that one's place.
        val middle =
            (top + row.size / 2f).coerceIn(rows.first().offset.toFloat(), rows.last().run { offset + size - 1f })
        val under = rows.firstOrNull { it.key != held && middle >= it.offset && middle < it.offset + it.size } ?: return
        // A list keeps its first row in view, so it would follow that one to its new place.
        if (minOf(row.index, under.index) == list.firstVisibleItemIndex) {
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
        onMove(row.key, under)
    }

    /** How far the held row hangs over the list's top (below zero) or bottom. */
    private fun overhang(): Float {
        val size = row(held)?.size ?: return 0f
        val above = top - list.layoutInfo.viewportStartOffset
        val below = top + size - list.layoutInfo.viewportEndOffset
        return if (above < 0) above else maxOf(below, 0f)
    }

    /** Scrolls towards the edge the held row hangs over, faster the further it is, until the list ends. */
    suspend fun followEdge() {
        snapshotFlow { overhang() }
            .collectLatest { over ->
                while (over != 0f) {
                    withFrameNanos {}
                    if (list.scrollBy(over * EDGE_SPEED) == 0f) break
                    settle()
                }
            }
    }

    companion object {
        /** The content type of the rows that change places. */
        const val ROW = "row"
        private const val EDGE_SPEED = 0.15f
    }
}

@Composable
internal fun rememberRowDrag(list: LazyListState, onMove: (key: Any, before: LazyListItemInfo) -> Unit): RowDrag {
    val move by rememberUpdatedState(onMove)
    val drag = remember(list) { RowDrag(list) { key, under -> move(key, under) } }
    LaunchedEffect(drag) { drag.followEdge() }
    return drag
}

/** Draws the held row over the others, where the finger is. */
internal fun Modifier.draggedBy(drag: RowDrag, key: Any): Modifier =
    zIndex(if (drag.held == key) 1f else 0f).graphicsLayer { translationY = drag.shift(key) }

/** Dragging this moves the row [key], at once: the handle is there for nothing else. */
internal fun Modifier.dragHandle(drag: RowDrag, key: Any): Modifier =
    pointerInput(drag, key) {
        try {
            detectVerticalDragGestures(onDragStart = { drag.start(key) }, onDragEnd = { drag.end(key) }) { change, by ->
                change.consume()
                drag.dragBy(by)
            }
        } finally {
            // Cancelled, or the row left the list while it was held.
            drag.end(key)
        }
    }
