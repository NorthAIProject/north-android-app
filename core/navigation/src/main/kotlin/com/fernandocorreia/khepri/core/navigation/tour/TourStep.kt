package com.fernandocorreia.khepri.core.navigation.tour

import com.fernandocorreia.khepri.core.navigation.AppTab

/** iOS `TourStep`: one stop on the guided tour, the tab it shows, in order. */
public enum class TourStep(public val tab: AppTab) {
    Today(AppTab.Today),
    Coach(AppTab.Coach),
    Training(AppTab.Training),
}

/** Whether the tour has been finished or skipped on this device. */
public interface TourFlagStore {
    /** False when the flag cannot be read: showing the tour again is better than never showing it. Never throws. */
    public suspend fun finished(): Boolean

    /** Best effort; never throws. */
    public suspend fun setFinished(value: Boolean)
}
