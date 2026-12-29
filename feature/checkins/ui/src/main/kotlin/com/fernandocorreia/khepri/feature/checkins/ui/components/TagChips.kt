package com.fernandocorreia.khepri.feature.checkins.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R

private const val CHIP_FILL_ALPHA = 0.12f

/**
 * iOS `CheckInTagChips`: a check-in's tags as small capsules that wrap onto more lines, read as one "Tags: ..." line.
 */
@Composable
fun TagChips(tags: List<String>, modifier: Modifier = Modifier) {
    val signal = KhepriTheme.colors.signal
    val label = stringResource(R.string.tags_x, tags.joinToString(", "))
    FlowRow(
        modifier.clearAndSetSemantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tags.forEach { tag ->
            Text(
                tag,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = KhepriTheme.colors.signalText,
                modifier =
                    Modifier.background(signal.copy(alpha = CHIP_FILL_ALPHA), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Preview
@Composable
private fun TagChipsPreview() {
    KhepriTheme { TagChips(listOf("travel", "race week", "long-run")) }
}
