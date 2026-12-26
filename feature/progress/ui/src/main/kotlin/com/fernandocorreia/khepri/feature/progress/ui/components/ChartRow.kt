package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow

/** The one row of a section that is a chart. The [content] fills the modifier it is given, [height] tall. */
@Composable
internal fun ChartRow(height: Dp = 180.dp, content: @Composable (Modifier) -> Unit) {
    GroupedRow {
        Column(Modifier.weight(1f).padding(vertical = KhepriTheme.spacing.sm)) {
            content(Modifier.fillMaxWidth().height(height))
        }
    }
}

/**
 * What a chart says to somebody who cannot see it: every slot's [labels] with its value, in order. Past
 * [MOST_SPOKEN_SLOTS] nobody listens to the end, so it is the [title] alone; the page says the rest in words.
 */
internal fun spokenSeries(title: String, labels: List<String>, values: List<String?>): String {
    val read = labels.zip(values).mapNotNull { (label, value) -> value?.let { "$label: $it" } }
    return if (read.isEmpty() || read.size > MOST_SPOKEN_SLOTS) title else read.joinToString(", ", prefix = "$title. ")
}

private const val MOST_SPOKEN_SLOTS = 31
