package com.fernandocorreia.khepri.core.navigation.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/** Whether the sheet around this is held, provided by [BottomSheetSceneStrategy]; null outside a sheet. */
internal val LocalSheetHold: ProvidableCompositionLocal<MutableState<Boolean>?> = staticCompositionLocalOf { null }

/**
 * While [held], the navigation sheet this is drawn in stays: a swipe, a scrim tap and Back do not close it (iOS
 * `interactiveDismissDisabled`), and Back calls [onBack] instead, which can ask first or do nothing. Popping its route
 * still closes it.
 */
@Composable
public fun HoldSheet(held: Boolean, onBack: () -> Unit = {}) {
    val hold = LocalSheetHold.current
    DisposableEffect(hold, held) {
        hold?.value = held
        onDispose { hold?.value = false }
    }
    BackHandler(enabled = held, onBack = onBack)
}
