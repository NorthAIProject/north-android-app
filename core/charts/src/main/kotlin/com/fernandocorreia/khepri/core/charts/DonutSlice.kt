package com.fernandocorreia.khepri.core.charts

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** One part of a [DonutChart]; the caller lists its name and number beside a mark of the same [color]. */
@Immutable public data class DonutSlice(val value: Double, val color: Color)
