package com.fernandocorreia.khepri.feature.progress.ui.check.result

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.feature.progress.domain.model.AgeGate
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyFat
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReading
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.Span
import com.fernandocorreia.khepri.feature.progress.ui.check.decimals
import com.fernandocorreia.khepri.feature.progress.ui.check.label
import com.fernandocorreia.khepri.feature.progress.ui.check.percentText
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import kotlin.math.roundToInt

/** The range and what it rests on, or why there is none. */
@Composable
internal fun FatSection(check: ProgressCheck, onOpenBodyAndGoal: () -> Unit, modifier: Modifier = Modifier) {
    val fat = check.composition?.bodyFat
    GroupedSection(modifier.testTag("progress-fat"), header = stringResource(R.string.progress_fat_title)) {
        if (fat == null) {
            Missing(check, onOpenBodyAndGoal)
            return@GroupedSection
        }
        // Alone, the tape is the range; its own number is only worth a mark beside the photos.
        val reading = check.reading
        val tape = check.composition?.tapePct.takeIf { reading != null }
        GroupedRow {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
                Text(
                    fat.range.percentText(appLocale()),
                    style = MaterialTheme.typography.displaySmall,
                    modifier = Modifier.testTag("progress-range"),
                )
                fat.confidence?.let { QuietText(stringResource(it.label)) }
                FatScale(fat.range, tape, differs = fat.agrees == false)
                if (tape != null) Legend(fat.range, tape)
                fat.source?.let { QuietText(stringResource(it.label)) }
            }
        }
        if (reading != null && tape != null) Agreement(fat, tape, reading)
    }
}

@Composable
private fun Missing(check: ProgressCheck, onOpenBodyAndGoal: () -> Unit) {
    val gate = check.composition?.ageGate
    val why =
        when {
            gate == AgeGate.Under18 -> R.string.progress_age_under_18
            gate == AgeGate.BirthDate -> R.string.progress_age_birth_date
            check.profile == EquationProfile.Skip -> R.string.progress_fat_none_skip
            else -> R.string.progress_fat_none
        }
    GroupedRow { BodyText(stringResource(why), Modifier.testTag("progress-fat-missing"), quiet = true) }
    if (gate == AgeGate.BirthDate) {
        NavigationRow(stringResource(R.string.progress_age_birth_date_link), onClick = onOpenBodyAndGoal)
    }
}

/** Whether the two point the same way; when they do not, both are named, for the range covers both. */
@Composable
private fun Agreement(fat: BodyFat, tape: Double, reading: PhotoReading) {
    when (fat.agrees) {
        true -> GroupedRow { BodyText(stringResource(R.string.progress_fat_agrees)) }
        false ->
            GroupedRow(Modifier.testTag("progress-conflict")) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
                    IconLine(
                        stringResource(R.string.progress_fat_differs),
                        R.drawable.ic_warning,
                        KhepriTheme.colors.warning,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    val locale = appLocale()
                    BodyText(
                        stringResource(
                            R.string.progress_fat_differs_body,
                            tapeText(tape),
                            reading.range.percentText(locale),
                        )
                    )
                }
            }
        null -> Unit
    }
}

@Composable
private fun Legend(range: Span, tape: Double) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg)) {
        QuietText(stringResource(R.string.progress_fat_legend_range, range.percentText(appLocale())))
        QuietText(stringResource(R.string.progress_fat_legend_tape, tapeText(tape)))
    }
}

/** The tape's own answer, where it stands beside the photos'. */
@Composable private fun tapeText(pct: Double): String = "${decimals(pct.roundToInt().toDouble(), 0, appLocale())}%"

/** Where the range lies on one scale that is the same for everyone, and the [tape]'s mark on it. */
@Composable
private fun FatScale(range: Span, tape: Double?, differs: Boolean) {
    val track = KhepriTheme.colors.muted
    val band = if (differs) KhepriTheme.colors.warning else KhepriTheme.colors.signal
    val mark = KhepriTheme.colors.foreground
    val most = if (range.high > USUAL_MOST) WIDE_MOST else USUAL_MOST
    // The words around it say all of this.
    Canvas(Modifier.fillMaxWidth().height(20.dp).clearAndSetSemantics {}) {
        fun at(pct: Double) = (pct / most).toFloat().coerceIn(0f, 1f) * size.width
        val thick = 10.dp.toPx()
        val top = (size.height - thick) / 2
        val round = CornerRadius(thick / 2)
        drawRoundRect(track, Offset(0f, top), Size(size.width, thick), round)
        val wide = (at(range.high) - at(range.low)).coerceAtLeast(thick)
        drawRoundRect(band, Offset(at(range.low), top), Size(wide, thick), round)
        if (tape != null) {
            val tick = 3.dp.toPx()
            drawRoundRect(mark, Offset(at(tape) - tick / 2, 0f), Size(tick, size.height), CornerRadius(tick / 2))
        }
    }
}

private const val USUAL_MOST = 50.0
private const val WIDE_MOST = 70.0
