package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.clearAndSetSemantics

/** For what an overlay in the same window covers: TalkBack, the keyboard and switch access do not reach it. */
public fun Modifier.coveredByOverlay(): Modifier =
    clearAndSetSemantics {}.focusProperties { onEnter = { cancelFocusChange() } }.focusGroup()
