package com.fernandocorreia.khepri.core.navigation.tour

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo

/** Where each step's anchor is on screen, in window coordinates; iOS `TourAnchorKey`. */
@Stable
public class TourAnchors {
    private val entries = mutableStateMapOf<TourStep, Entry>()

    /** The anchor's bounds in the window, or null when no screen on display marks [step]. */
    public operator fun get(step: TourStep): Rect? = entries[step]?.bounds

    internal fun put(step: TourStep, owner: Any, bounds: Rect) {
        val old = entries[step]
        if (old == null || old.owner !== owner || old.bounds != bounds) entries[step] = Entry(owner, bounds)
    }

    /** Only the anchor that set [step] removes it, so one leaving does not take away the one replacing it. */
    internal fun remove(step: TourStep, owner: Any) {
        if (entries[step]?.owner === owner) entries.remove(step)
    }

    private class Entry(val owner: Any, val bounds: Rect)
}

/** Provided by the tabs; null elsewhere, where [tourAnchor] does nothing. */
public val LocalTourAnchors: ProvidableCompositionLocal<TourAnchors?> = staticCompositionLocalOf { null }

/** Marks this element as what the tour lights up for [step] (iOS `anchorGuidedTour`). */
public fun Modifier.tourAnchor(step: TourStep): Modifier = this then TourAnchorElement(step)

private data class TourAnchorElement(val step: TourStep) : ModifierNodeElement<TourAnchorNode>() {
    override fun create(): TourAnchorNode = TourAnchorNode(step)

    override fun update(node: TourAnchorNode) {
        if (node.step != step) {
            node.forget()
            node.step = step
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "tourAnchor"
        properties["step"] = step
    }
}

private class TourAnchorNode(var step: TourStep) :
    Modifier.Node(), GlobalPositionAwareModifierNode, CompositionLocalConsumerModifierNode {
    /** The registry last written to, so the anchor leaves the one it is in. */
    private var anchors: TourAnchors? = null

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (!coordinates.isAttached) return
        val now = currentValueOf(LocalTourAnchors)
        if (now !== anchors) forget()
        anchors = now
        now?.put(step, this, coordinates.boundsInWindow())
    }

    override fun onDetach() {
        forget()
    }

    fun forget() {
        anchors?.remove(step, this)
    }
}
