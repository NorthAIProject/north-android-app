package com.fernandocorreia.khepri.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/** A meal plan's carb type by the server's id: "Low carb"; one it does not name is a custom share. */
@Composable
public fun carbTypeName(type: String): String =
    stringResource(
        when (type) {
            "no_carb" -> R.string.no_carb
            "low_carb" -> R.string.low_carb
            "mid_carb" -> R.string.mid_carb
            "high_carb" -> R.string.high_carb
            else -> R.string.custom
        }
    )
