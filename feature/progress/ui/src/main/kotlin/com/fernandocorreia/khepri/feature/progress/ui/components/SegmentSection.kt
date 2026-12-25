package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.charts.DonutChart
import com.fernandocorreia.khepri.core.charts.DonutSlice
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.progress.domain.model.Segment

/** The parts of a whole as a ring, each named with its count under it. Nothing when every part is zero. */
@Composable
internal fun SegmentSection(title: String, segments: List<Segment>, modifier: Modifier = Modifier) {
    if (segments.none { it.value > 0 }) return
    val colors = segmentColors()
    GroupedSection(modifier, header = title) {
        GroupedRow(Modifier.clearAndSetSemantics {}) {
            DonutChart(
                segments.mapIndexed { index, segment ->
                    DonutSlice(segment.value.toDouble(), colors[index % colors.size])
                },
                description = title,
                modifier = Modifier.fillMaxWidth().height(180.dp).padding(vertical = KhepriTheme.spacing.sm),
            )
        }
        segments.forEachIndexed { index, segment ->
            ValueRow(
                segment.label,
                wholeNumber(segment.value.toDouble()),
                leading = { Swatch(colors[index % colors.size]) },
            )
        }
    }
}

/** Neighbours in a ring tell apart by lightness as well as hue. */
@Composable
private fun segmentColors() =
    with(KhepriTheme.colors) { listOf(signal, dayWater, dayExercise, daySleep, dayFat, dayStand, mutedForeground) }
