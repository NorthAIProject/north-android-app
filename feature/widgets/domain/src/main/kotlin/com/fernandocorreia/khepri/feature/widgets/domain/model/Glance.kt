package com.fernandocorreia.khepri.feature.widgets.domain.model

import com.fernandocorreia.khepri.core.common.DayNumbers
import com.fernandocorreia.khepri.core.common.GlanceSession
import java.time.LocalDate

/** What the widgets show of [date], a day of the account's (iOS `Glance`). */
data class Glance(val date: LocalDate, val day: DayNumbers, val session: GlanceSession?) {
    /** How full the glass is, 0 to 1. */
    val waterFraction: Float
        get() = if (day.waterTargetMl > 0) (day.waterMl.toFloat() / day.waterTargetMl).coerceIn(0f, 1f) else 0f
}
