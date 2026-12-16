package com.fernandocorreia.khepri.core.navigation.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.withFrameNanos
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Slides the sheet away and returns once it is hidden, whatever takes it meanwhile. A drag, a scrim tap or Back
 * pre-empts [SheetState.hide] (it throws `CancellationException` with the caller still active); the sheet is then
 * hidden again on the next frame, after the finger has let go, until it is. Throws only when the caller's own scope is
 * cancelled, so whoever removes the sheet after this call always gets to.
 */
@OptIn(ExperimentalMaterial3Api::class)
public suspend fun SheetState.hideFully() {
    while (true) {
        try {
            hide()
            return
        } catch (expected: CancellationException) {
            currentCoroutineContext().ensureActive()
            if (!isVisible && targetValue == SheetValue.Hidden) return
            withFrameNanos {}
        }
    }
}
