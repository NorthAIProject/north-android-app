package com.fernandocorreia.khepri.feature.progress.ui.insights

import com.fernandocorreia.khepri.core.navigation.Route

sealed interface InsightsEvent {
    /** The screen appeared, or its tab was tapped again. A load already running is joined. */
    data object Reload : InsightsEvent

    /** Pulled to refresh. */
    data object Refresh : InsightsEvent

    data object RetrySummary : InsightsEvent

    data object RetryHealth : InsightsEvent

    /** The menu of windows, opened or closed. */
    data class Choose(val open: Boolean) : InsightsEvent

    data class PickRange(val key: String) : InsightsEvent

    data class Open(val route: Route) : InsightsEvent
}
