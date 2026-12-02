package com.fernandocorreia.khepri.feature.checkins.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R

/** The scale's top value: every picker runs 1 to 5. */
internal const val SCALE_TOP = 5

/**
 * iOS `ScalePicker`: 1 to 5 as a row of numbers, quicker to hit than a slider, and exact. Used for mood and energy;
 * each number is tagged `<tag>-<n>`. The title sits on a 48 dp line, as [OptionalScale]'s does for its Clear, so every
 * scale keeps one rhythm.
 */
@Composable
fun ScalePicker(title: String, value: Int, onChange: (Int) -> Unit, tag: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
        Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
        }
        ScaleRow(title, value, onPick = onChange, tag = tag)
    }
}

/** The five numbers as one selectable group; the row says what is picked, or "None". */
@Composable
internal fun ScaleRow(
    title: String,
    selected: Int?,
    onPick: (Int) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val colors = KhepriTheme.colors
    val none = stringResource(R.string.none)
    SingleChoiceSegmentedButtonRow(
        modifier.fillMaxWidth().semantics { stateDescription = selected?.toString() ?: none }
    ) {
        for (n in 1..SCALE_TOP) {
            SegmentedButton(
                selected = n == selected,
                onClick = { onPick(n) },
                shape = SegmentedButtonDefaults.itemShape(index = n - 1, count = SCALE_TOP),
                modifier =
                    Modifier.heightIn(min = 48.dp).testTag("$tag-$n").semantics { contentDescription = "$title, $n" },
                colors =
                    SegmentedButtonDefaults.colors(
                        activeContainerColor = colors.signal,
                        activeContentColor = colors.primaryForeground,
                        activeBorderColor = colors.signal,
                        inactiveContainerColor = colors.card,
                        inactiveContentColor = colors.cardForeground,
                        inactiveBorderColor = colors.border,
                    ),
                icon = {},
            ) {
                Text(n.toString(), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Preview
@Composable
private fun ScalePickerPreview() {
    KhepriTheme { ScalePicker("Mood", value = 3, onChange = {}, tag = "check-in-mood") }
}
