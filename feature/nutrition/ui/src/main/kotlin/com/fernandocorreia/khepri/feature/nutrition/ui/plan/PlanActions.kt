package com.fernandocorreia.khepri.feature.nutrition.ui.plan

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.nutrition.ui.components.RowAction

/** Offers a meal or a food without counting it, or counts it again. */
@Composable
@ReadOnlyComposable
internal fun optionalAction(isOptional: Boolean, @StringRes count: Int, tag: String, onPick: () -> Unit): RowAction =
    RowAction(
        stringResource(if (isOptional) count else R.string.optional),
        if (isOptional) R.drawable.ic_check_circle else R.drawable.ic_circle,
        tag,
        onPick = onPick,
    )

@Composable
@ReadOnlyComposable
internal fun removeAction(@StringRes label: Int, tag: String, onPick: () -> Unit): RowAction =
    RowAction(stringResource(label), R.drawable.ic_delete, tag, destructive = true, onPick = onPick)
