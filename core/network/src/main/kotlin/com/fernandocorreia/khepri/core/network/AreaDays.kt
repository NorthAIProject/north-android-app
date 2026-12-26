package com.fernandocorreia.khepri.core.network

import com.fernandocorreia.khepri.core.api.model.RecapDayDto
import com.fernandocorreia.khepri.core.model.AreaDay

public fun RecapDayDto.toAreaDay(): AreaDay =
    AreaDay(date, trained = workouts + sets > 0, ate = foodLogs > 0, checkedIn = checkIns > 0)
