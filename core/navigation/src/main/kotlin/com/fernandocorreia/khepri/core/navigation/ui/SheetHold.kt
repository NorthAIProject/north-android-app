package com.fernandocorreia.khepri.core.navigation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** Whether the sheet on screen refuses to be swiped down, tapped away or backed out of. Set through [HoldSheet]. */
@Stable
public class SheetHold internal constructor() {
    internal var held: Boolean by mutableStateOf(false)
}

/** The hold of the sheet this content is drawn in; null outside a sheet. */
internal val LocalSheetHold: ProvidableCompositionLocal<SheetHold?> = staticCompositionLocalOf { null }

/**
 * Keeps the sheet this is drawn in from being swiped down, tapped away or backed out of while [held] (iOS
 * `interactiveDismissDisabled`). Closing it by state, `Navigator.close`, still closes it. Does nothing outside a sheet.
 */
@Composable
public fun HoldSheet(held: Boolean) {
    val hold = LocalSheetHold.current ?: return
    DisposableEffect(hold, held) {
        hold.held = held
        onDispose { hold.held = false }
    }
}
