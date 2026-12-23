package com.fernandocorreia.khepri.feature.workout.ui.entry

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.workout.ui.components.MOST_RESERVE
import com.fernandocorreia.khepri.feature.workout.ui.components.reserveText

/** Skip, then 0 to 5+. Seven choices do not fit side by side in every language, so they wrap. */
@Composable
internal fun ReserveChoices(rir: Int?, onChoose: (Int?) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
    ) {
        Choice(stringResource(R.string.skip), rir == null, { onChoose(null) }, "set-rir-skip")
        for (value in 0..MOST_RESERVE) {
            Choice(reserveText(value), rir == value, { onChoose(value) }, "set-rir-$value")
        }
    }
}

@Composable
private fun Choice(text: String, selected: Boolean, onClick: () -> Unit, tag: String) {
    val colors = KhepriTheme.colors
    val shape = RoundedCornerShape(KhepriTheme.radii.medium)
    Box(
        Modifier.defaultMinSize(minWidth = 40.dp, minHeight = 48.dp)
            .clip(shape)
            .background(if (selected) colors.signal else colors.surface)
            .border(1.dp, if (selected) colors.signal else colors.hairline, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) colors.primaryForeground else colors.foreground,
        )
    }
}
