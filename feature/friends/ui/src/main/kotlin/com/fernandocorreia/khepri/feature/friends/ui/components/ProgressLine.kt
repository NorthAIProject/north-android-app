package com.fernandocorreia.khepri.feature.friends.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** How far along, from 0 to 1. The line under it says it in numbers, so TalkBack skips it. */
@Composable
internal fun ProgressLine(progress: Float, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { progress },
        modifier = modifier.fillMaxWidth().clearAndSetSemantics {},
        color = KhepriTheme.colors.signal,
        trackColor = KhepriTheme.colors.muted,
        drawStopIndicator = {},
    )
}

@Preview
@Composable
private fun ProgressLinePreview() {
    KhepriTheme { ProgressLine(0.4f) }
}
