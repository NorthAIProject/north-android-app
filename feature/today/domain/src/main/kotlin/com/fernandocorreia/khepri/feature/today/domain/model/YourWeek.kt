package com.fernandocorreia.khepri.feature.today.domain.model

import com.fernandocorreia.khepri.core.model.AreaDay

/** The last seven days in small, from the recap Today's card opens. */
data class YourWeek(val days: List<AreaDay>, val activeDays: Int, val workouts: Int, val checkIns: Int)
