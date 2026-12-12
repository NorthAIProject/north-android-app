package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.compose.runtime.Immutable
import com.fernandocorreia.khepri.core.ui.ActionState
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * What the open sheet needs beside the day: which card is open, the fast write's state with the preset being started
 * ([startingHours], while a start runs), and the zone the sleep window's times are read in.
 */
@Immutable
data class DaySheet(
    val openCard: DayCardKind? = null,
    val fastAction: ActionState = ActionState.Idle,
    val startingHours: Int? = null,
    val zone: ZoneId = ZoneOffset.UTC,
)
