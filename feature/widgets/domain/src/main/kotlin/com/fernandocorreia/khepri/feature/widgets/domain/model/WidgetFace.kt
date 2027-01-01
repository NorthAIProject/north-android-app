package com.fernandocorreia.khepri.feature.widgets.domain.model

/** What a widget shows. */
sealed interface WidgetFace {
    /** Nobody is signed in, or the account is not set up yet: the app is where to go on. */
    data object SignIn : WidgetFace

    /** There is nothing of today to show, and older numbers would pass for today's. */
    data object Unreachable : WidgetFace

    /** [mood] is the one the first tap picked, while it is held. */
    data class Day(val glance: Glance, val mood: Int? = null, val tap: TapState = TapState.Idle) : WidgetFace
}

/** What became of the last tap on a widget. */
enum class TapState {
    Idle,
    Saving,

    /**
     * Until the next tap, or until the numbers are read again, and only on the widget that was tapped. The server may
     * have it all the same, so nothing tries again by itself.
     */
    GlassNotSaved,
    CheckInNotSaved;

    val isFailure: Boolean
        get() = this == GlassNotSaved || this == CheckInNotSaved
}
