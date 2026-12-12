package com.fernandocorreia.khepri.feature.onboarding.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R

/** The server's word on a field, under it; read out when it appears. Nothing when [message] is null. */
@Composable
internal fun FieldError(message: String?, modifier: Modifier = Modifier) {
    if (message == null) return
    Row(
        modifier =
            modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }.testTag("field-error"),
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_error),
            contentDescription = null,
            tint = KhepriTheme.colors.destructive,
            modifier = Modifier.size(18.dp),
        )
        Text(message, style = MaterialTheme.typography.bodyMedium, color = KhepriTheme.colors.destructive)
    }
}
