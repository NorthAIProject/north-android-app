package com.fernandocorreia.khepri.feature.progress.ui.area

import com.fernandocorreia.khepri.core.navigation.Route

sealed interface AreaEvent {
    /** The page appeared. A load already running is joined. */
    data object Reload : AreaEvent

    /** Pulled to refresh. */
    data object Refresh : AreaEvent

    /** Try Again for the whole page. */
    data object Retry : AreaEvent

    /** Try Again for the part of the page that loads on its own. */
    data object RetryPart : AreaEvent

    data object Back : AreaEvent

    data class Open(val route: Route) : AreaEvent
}
