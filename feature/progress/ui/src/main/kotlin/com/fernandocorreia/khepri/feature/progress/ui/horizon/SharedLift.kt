package com.fernandocorreia.khepri.feature.progress.ui.horizon

import com.fernandocorreia.khepri.feature.progress.domain.model.ForecastOf
import com.fernandocorreia.khepri.feature.progress.domain.model.Horizon
import com.fernandocorreia.khepri.feature.progress.domain.model.RangeBar

/** A lift on the shared picture: its range on the furthest day there is one for. */
internal data class SharedLift(
    val name: String,
    val low: Double,
    val high: Double,
    val unit: String,
    val weeks: Int,
    val bar: RangeBar,
    val trackRecord: String?,
)

/**
 * What a forecast is shared with: the first lifts that have a range. Body weight and waist are never on it, and a
 * what-if is not a forecast, so it has none.
 */
internal fun Horizon.sharedLifts(): List<SharedLift> =
    if (!isReady || !whatIf.isPlain) emptyList()
    else
        forecasts
            .mapNotNull { forecast ->
                val lift = forecast.of as? ForecastOf.Lift
                val far = forecast.points.lastOrNull()?.takeIf { forecast.isReady && it.offsetDays > 0 }
                val bar = far?.let { forecast.bar(it.offsetDays) }
                if (lift == null || far == null || bar == null) null
                else
                    SharedLift(
                        lift.name,
                        far.low,
                        far.high,
                        forecast.unit,
                        weeks = (far.offsetDays / DAYS_A_WEEK).coerceAtLeast(1),
                        bar,
                        forecast.trackRecord,
                    )
            }
            .take(MOST_LIFTS)

private const val MOST_LIFTS = 3
