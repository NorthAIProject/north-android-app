package com.fernandocorreia.khepri.core.charts

import java.time.LocalDate

/** One value on one day. */
public data class TrendPoint(val at: LocalDate, val value: Double)
