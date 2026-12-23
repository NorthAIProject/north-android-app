package com.fernandocorreia.khepri.feature.checkins.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha

/** Dims a row that is on its way out, until the server has answered. */
internal fun Modifier.busy(isBusy: Boolean): Modifier = if (isBusy) alpha(BUSY_ALPHA) else this

private const val BUSY_ALPHA = 0.5f
