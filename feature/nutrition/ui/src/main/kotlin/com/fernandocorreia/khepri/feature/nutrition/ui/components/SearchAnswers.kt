package com.fernandocorreia.khepri.feature.nutrition.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R

@Composable
internal fun NothingFound(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.nothing_matches_yet),
        style = MaterialTheme.typography.bodyMedium,
        color = KhepriTheme.colors.mutedForeground,
        modifier =
            modifier
                .padding(horizontal = KhepriTheme.spacing.lg)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("foods-empty"),
    )
}

@Preview
@Composable
private fun NothingFoundPreview() {
    KhepriTheme { NothingFound() }
}
