package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** What stands for a part of a screen while it is read for the first time. */
@Composable
public fun Waiting(tag: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(KhepriTheme.spacing.xxl), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.testTag(tag), color = KhepriTheme.colors.signal)
    }
}

@Preview
@Composable
private fun WaitingPreview() {
    KhepriTheme { Waiting("preview") }
}
