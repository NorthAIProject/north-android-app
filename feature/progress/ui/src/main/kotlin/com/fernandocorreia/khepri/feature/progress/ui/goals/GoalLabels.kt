package com.fernandocorreia.khepri.feature.progress.ui.goals

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.feature.progress.domain.model.Goal
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalStatus

/** The status in words; null for one this build does not know. */
@get:StringRes
internal val GoalStatus.label: Int?
    get() =
        when (this) {
            GoalStatus.Active -> R.string.goal_status_active
            GoalStatus.Achieved -> R.string.achieved
            GoalStatus.Paused -> R.string.paused
            GoalStatus.Abandoned -> R.string.abandoned
            GoalStatus.Other -> null
        }

/** An area of life in words; one this build does not know as the server wrote it, with a capital. */
@Composable
internal fun categoryName(category: String): String =
    when (category) {
        "fitness" -> stringResource(R.string.fitness)
        "health" -> stringResource(R.string.health)
        "work" -> stringResource(R.string.work)
        "learning" -> stringResource(R.string.learning)
        "personal" -> stringResource(R.string.personal)
        "other" -> stringResource(R.string.other)
        else -> appLocale().let { locale -> category.replaceFirstChar { it.titlecase(locale) } }
    }

/** "Fitness · 1/2 milestones · by 6 Dec 2026", with what there is. */
@Composable internal fun Goal.caption(): String = caption(R.string.x_x_milestones)

/** The [caption] as TalkBack reads it: "1 of 2 milestones done". */
@Composable internal fun Goal.spokenCaption(): String = caption(R.string.x_of_x_milestones_done)

@Composable
private fun Goal.caption(@StringRes milestones: Int): String =
    listOfNotNull(
            categoryName(category),
            if (milestonesTotal > 0) stringResource(milestones, milestonesDone, milestonesTotal) else null,
            due?.let { stringResource(R.string.by_day, abbreviatedDate(it, appLocale())) },
        )
        .joinToString(" · ")
