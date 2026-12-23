package com.fernandocorreia.khepri.feature.training.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingNotice
import com.fernandocorreia.khepri.feature.training.ui.R as TrainingR

/** What the last change to the plan left to say, read out when it appears. */
@Composable
internal fun NoticeLine(notice: TrainingNotice, modifier: Modifier = Modifier) {
    // Nothing is said about a sign-out: the screen is going away.
    if ((notice as? TrainingNotice.Failed)?.error is AppError.SignedOut) return
    GroupedSection(modifier.testTag("training-notice")) {
        GroupedRow(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            Icon(
                painterResource(TrainingR.drawable.ic_sync),
                contentDescription = null,
                tint = KhepriTheme.colors.signal,
                modifier = Modifier.size(20.dp),
            )
            Text(
                when (notice) {
                    TrainingNotice.ChangedElsewhere -> stringResource(R.string.this_plan_changed_on_another_device)
                    is TrainingNotice.Failed -> notice.error.description()
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
