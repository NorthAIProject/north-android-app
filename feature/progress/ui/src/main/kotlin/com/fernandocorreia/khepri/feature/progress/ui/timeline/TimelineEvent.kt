package com.fernandocorreia.khepri.feature.progress.ui.timeline

sealed interface TimelineEvent {
    /** The page appeared. A load already running is joined. */
    data object Reload : TimelineEvent

    /** Pulled to refresh. */
    data object Refresh : TimelineEvent

    data object Retry : TimelineEvent

    data object Back : TimelineEvent

    /** Shows one kind of entry, or everything when null. */
    data class PickKind(val kind: String?) : TimelineEvent
}
