package com.fernandocorreia.khepri.feature.progress.ui.check.result

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.feature.progress.domain.model.Span
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.TargetScale
import com.fernandocorreia.khepri.feature.progress.domain.model.weightAt
import com.fernandocorreia.khepri.feature.progress.ui.check.decimals
import com.fernandocorreia.khepri.feature.progress.ui.check.weightRange
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import kotlin.math.roundToInt

/** What the same lean mass would weigh with another share of fat. It opens where the person is, not on a goal. */
@Composable
internal fun TargetSection(
    id: String,
    target: TargetScale,
    leanKg: Span?,
    units: StatsUnits,
    modifier: Modifier = Modifier,
) {
    if (leanKg == null) return
    var pct by rememberSaveable(id, target.start) { mutableIntStateOf(target.start) }
    val isLow = target.isLow(pct)
    GroupedSection(
        modifier.testTag("progress-target"),
        footer = stringResource(if (isLow) R.string.progress_target_low else R.string.progress_target_note),
    ) {
        ControlRow {
            Column {
                val at = "${decimals(pct.toDouble(), 0, appLocale())}%"
                val label = stringResource(R.string.progress_target_at, at)
                val weight = units.weightRange(leanKg.weightAt(pct))
                Column(Modifier.clearAndSetSemantics {}) {
                    BodyText(label, quiet = true)
                    Text(weight, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"))
                }
                TargetSlider(
                    pct,
                    target.range,
                    onPick = { pct = it },
                    Modifier.testTag("progress-target-slider").semantics {
                        contentDescription = label
                        stateDescription = weight
                    },
                )
            }
        }
    }
}

/** A whole percent at a time, each one felt. */
@Composable
private fun TargetSlider(pct: Int, range: IntRange, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val slider =
        remember(range) {
            SliderState(
                steps = (range.last - range.first - 1).coerceAtLeast(0),
                trackRange = range.first.toFloat()..range.last.toFloat(),
            )
        }
    slider.value = pct.toFloat()
    Slider(
        state = slider,
        onValueChange = {
            val picked = it.roundToInt()
            if (picked != pct) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onPick(picked)
            }
        },
        modifier = modifier,
        colors =
            SliderDefaults.colors(
                thumbColor = KhepriTheme.colors.signal,
                activeTrackColor = KhepriTheme.colors.signal,
                inactiveTrackColor = KhepriTheme.colors.muted,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
    )
}
