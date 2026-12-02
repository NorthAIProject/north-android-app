package com.fernandocorreia.khepri.core.charts

import java.time.Instant

/** One value at one moment: a reading where it was taken, a daily total where its day starts. */
public data class TrendPoint(val at: Instant, val value: Double)
