package com.fernandocorreia.khepri.feature.training.ui.root

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.tour.TourStep
import com.fernandocorreia.khepri.core.navigation.tour.tourAnchor
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.training.domain.model.Plan
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.model.Week
import com.fernandocorreia.khepri.feature.training.ui.R as TrainingR
import com.fernandocorreia.khepri.feature.training.ui.components.SessionRow

/** This week, then the plan: why it suits the person, each day, and where it no longer fits what they asked for. */
@Composable
internal fun PlanOverview(
    plan: Plan,
    training: Training,
    onEvent: (TrainingEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val week = training.week
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl)) {
        if (week != null) WeekSection(week, training::isFollowed, onEvent)
        PlanHeader(plan)
        GroupedSection(header = stringResource(if (week == null) R.string.days_2 else R.string.plan_days)) {
            plan.days.forEachIndexed { index, day ->
                SessionRow(
                    weekday = day.weekday,
                    status = day.status,
                    detail = day.focus,
                    startTime = day.startTime,
                    exerciseCount = day.exercises.size,
                    onClick = { onEvent(TrainingEvent.OpenDay(index)) },
                    modifier = Modifier.testTag("plan-day-$index"),
                )
            }
        }
        if (plan.problems.isNotEmpty()) Problems(plan.problems)
    }
}

/** The server schedules the week, so a short one set on the web or by the coach shows here unchanged. */
@Composable
private fun WeekSection(week: Week, isFollowed: (String) -> Boolean, onEvent: (TrainingEvent) -> Unit) {
    GroupedSection(
        modifier = Modifier.testTag("training-week"),
        header = stringResource(R.string.this_week_2),
        footer = stringResource(R.string.changed_from_your_usual_week_next_week).takeIf { week.custom },
    ) {
        if (week.sessions.isEmpty()) {
            GroupedRow {
                Text(
                    stringResource(R.string.a_rest_week_nothing_is_scheduled),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhepriTheme.colors.mutedForeground,
                )
            }
        }
        week.sessions.forEachIndexed { index, session ->
            SessionRow(
                weekday = session.weekday,
                status = session.status,
                detail = if (isFollowed(session.planId)) session.focus else "${session.focus} · ${session.planName}",
                startTime = session.startTime,
                exerciseCount = session.exerciseCount,
                onClick = { onEvent(TrainingEvent.OpenSession(session)) },
                modifier = Modifier.testTag("week-session-$index"),
            )
        }
        NavigationRow(
            stringResource(R.string.change_this_week),
            onClick = { onEvent(TrainingEvent.EditWeek) },
            modifier = Modifier.testTag("change-week"),
            icon = painterResource(TrainingR.drawable.ic_calendar),
            chevron = false,
            tint = KhepriTheme.colors.signal,
        )
    }
}

@Composable
private fun PlanHeader(plan: Plan) {
    SurfaceCard(Modifier.tourAnchor(TourStep.Training), contentPadding = KhepriTheme.spacing.lg) {
        Text(
            plan.name,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.testTag("plan-name").semantics { heading() },
        )
        Text(
            // An imported plan has no end.
            if (plan.weeksTotal > 0) stringResource(R.string.x_weeks_x_days_a_week, plan.weeksTotal, plan.days.size)
            else stringResource(R.string.x_days_a_week, plan.days.size),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
            modifier = Modifier.padding(top = KhepriTheme.spacing.sm),
        )
        if (plan.rationale.isNotEmpty()) {
            Text(
                plan.rationale,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = KhepriTheme.spacing.sm),
            )
        }
    }
}

@Composable
private fun Problems(problems: List<String>) {
    GroupedSection(
        header = stringResource(R.string.worth_a_look),
        footer = stringResource(R.string.where_the_plan_no_longer_matches_what),
    ) {
        problems.forEach { problem ->
            GroupedRow {
                Icon(
                    painterResource(TrainingR.drawable.ic_warning),
                    contentDescription = null,
                    tint = KhepriTheme.colors.signal,
                    modifier = Modifier.size(20.dp),
                )
                Text(problem, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }
    }
}
