package com.fernandocorreia.khepri.feature.progress.ui.horizon

import androidx.compose.runtime.Immutable
import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastOf
import com.fernandocorreia.khepri.feature.progress.domain.model.Horizon
import com.fernandocorreia.khepri.feature.progress.domain.model.HorizonDay
import com.fernandocorreia.khepri.feature.progress.domain.model.WhatIf
import com.fernandocorreia.khepri.feature.progress.ui.block.StatsBlock

/**
 * The forecast, the [whatIf] asked for last and the day looked at. While [loading] behind a forecast on screen, the
 * what-if can be ahead of it.
 */
@Immutable
data class HorizonUiState(
    val horizon: StatsBlock<Horizon> = StatsBlock(),
    val whatIf: WhatIf = WhatIf(),
    val dayIndex: Int = 0,
    val loading: Boolean = false,
) {
    /** The day looked at; the last there is when another forecast has fewer. */
    val day: HorizonDay?
        get() = horizon.value?.days?.let { it.getOrNull(dayIndex) ?: it.lastOrNull() }
}

sealed interface HorizonEvent {
    /** The slider is on another day, counted along the forecast's own. */
    data class LookAt(val index: Int) : HorizonEvent

    /** Time off from today; the same number again takes it back. */
    data class TakeWeeksOff(val weeks: Int) : HorizonEvent

    data object ToggleLighterWeek : HorizonEvent

    data object ToggleExtraSession : HorizonEvent

    data object PlainForecast : HorizonEvent

    data class OpenLift(val lift: ForecastOf.Lift) : HorizonEvent

    /** Try Again, with nothing shown. */
    data object Retry : HorizonEvent

    /** Out of the app, with its [picture] when one could be drawn. */
    class Share(val picture: ByteArray?) : HorizonEvent

    data object Done : HorizonEvent
}

/** The system share sheet, for the picture at [uri], or the same in words. */
data class ShareHorizon(val uri: String?)
