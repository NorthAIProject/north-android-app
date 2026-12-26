package com.fernandocorreia.khepri.feature.reviews.ui.weekly

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.IconLine
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.Segment
import com.fernandocorreia.khepri.core.ui.Segments
import com.fernandocorreia.khepri.core.ui.markdown.parseMarkdown
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeekVolume
import com.fernandocorreia.khepri.feature.reviews.domain.model.WeeklyReview
import com.fernandocorreia.khepri.feature.reviews.ui.reports.detail.Blocks

@Composable
private fun StepPage(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl),
        content = content,
    )
}

/** What was chosen for the week that happened, and the coach's report on it. */
@Composable
internal fun WeekThatHappened(review: WeeklyReview, modifier: Modifier = Modifier) {
    StepPage(modifier.testTag("weekly-week")) {
        val chosen = review.last?.priorities.orEmpty()
        if (chosen.isNotEmpty()) {
            GroupedSection(header = stringResource(R.string.you_chose)) {
                chosen.forEach { GroupedRow { Text(it, style = MaterialTheme.typography.bodyLarge) } }
            }
        }
        SurfaceCard {
            val report = review.report
            if (report == null) {
                Quiet(
                    stringResource(R.string.your_weekly_report_is_being_written_you),
                    Modifier.testTag("weekly-report-being-written"),
                )
            } else {
                SelectionContainer(Modifier.testTag("weekly-report")) {
                    Blocks(remember(report) { parseMarkdown(report) })
                }
            }
        }
    }
}

@Composable
internal fun PrioritiesStep(
    priorities: List<String>,
    onEvent: (WeeklyReviewEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    StepPage(modifier.testTag("weekly-priorities")) {
        GroupedSection(footer = stringResource(R.string.up_to_three_things_this_week_is_for_your)) {
            priorities.forEachIndexed { place, priority ->
                val isLast = place == priorities.lastIndex
                ControlRow {
                    KhepriTextField(
                        value = priority,
                        onValueChange = { onEvent(WeeklyReviewEvent.Prioritize(place, it)) },
                        label = stringResource(R.string.priority_x, place + 1),
                        keyboardOptions =
                            KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = if (isLast) ImeAction.Done else ImeAction.Next,
                            ),
                        modifier = Modifier.testTag("weekly-priority-${place + 1}"),
                    )
                }
            }
        }
    }
}

private val WeekVolume.label: Int
    @StringRes
    get() =
        when (this) {
            WeekVolume.Hold -> R.string.hold
            WeekVolume.Build -> R.string.build
            WeekVolume.Deload -> R.string.deload
        }

private val WeekVolume.explanation: Int
    @StringRes
    get() =
        when (this) {
            WeekVolume.Hold -> R.string.train_the_plan_as_written
            WeekVolume.Build -> R.string.one_extra_set_on_each_days_first_two
            WeekVolume.Deload -> R.string.about_60_of_the_sets_to_recover
        }

/** The forecast's word for a lighter week is shown over the choice, which stays the person's. */
@Composable
internal fun TrainingStep(
    volume: WeekVolume,
    lighterWeekReason: String?,
    saved: Boolean,
    onEvent: (WeeklyReviewEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    StepPage(modifier.testTag("weekly-training")) {
        lighterWeekReason?.let { reason ->
            SurfaceCard(Modifier.semantics(mergeDescendants = true) {}.testTag("weekly-suggestion")) {
                Text(
                    stringResource(R.string.a_lighter_week_is_worth_considering),
                    style = MaterialTheme.typography.titleSmall,
                    color = KhepriTheme.colors.agent,
                )
                Quiet(reason, Modifier.padding(top = 4.dp))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md)) {
            Segments(
                WeekVolume.entries.map {
                    Segment(it, stringResource(it.label), "weekly-volume-${it.name.lowercase()}")
                },
                volume,
                { onEvent(WeeklyReviewEvent.PickVolume(it)) },
            )
            Text(
                stringResource(volume.explanation),
                style = MaterialTheme.typography.bodyLarge,
                modifier =
                    Modifier.padding(horizontal = KhepriTheme.spacing.sm)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .testTag("weekly-explanation"),
            )
            Quiet(
                stringResource(R.string.only_for_the_week_being_planned_the_week),
                Modifier.padding(horizontal = KhepriTheme.spacing.sm),
            )
        }
        if (saved) {
            IconLine(
                stringResource(R.string.saved_your_goals_coach_and_training_plan),
                R.drawable.ic_check_circle,
                KhepriTheme.colors.signal,
                Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                    .testTag("weekly-saved"),
                MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun Quiet(text: String, modifier: Modifier = Modifier, color: Color = KhepriTheme.colors.mutedForeground) {
    Text(text, modifier, color, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Normal)
}
