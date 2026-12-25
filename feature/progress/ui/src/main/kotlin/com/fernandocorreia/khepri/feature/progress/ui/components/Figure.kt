package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.runtime.Immutable

/** A headline number of a page, with a line under it when it needs one. */
@Immutable internal data class Figure(val label: String, val value: String, val note: String? = null)
