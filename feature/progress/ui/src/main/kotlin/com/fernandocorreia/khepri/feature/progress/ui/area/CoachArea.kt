package com.fernandocorreia.khepri.feature.progress.ui.area

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.progress.domain.model.CoachPage
import com.fernandocorreia.khepri.feature.progress.ui.components.Figure
import com.fernandocorreia.khepri.feature.progress.ui.components.FigureGrid
import com.fernandocorreia.khepri.feature.progress.ui.components.NO_VALUE
import com.fernandocorreia.khepri.feature.progress.ui.components.SeriesSection
import com.fernandocorreia.khepri.feature.progress.ui.insights.Highlights

@Composable
internal fun CoachArea(page: CoachPage) {
    val ratings = page.ratings
    val notes =
        listOfNotNull(
            ratings?.let { stringResource(R.string.of_the_x_replies_you_rated, it.rated) },
            if (page.isCut) stringResource(R.string.counted_from_your_most_recent_messages) else null,
        )
    GroupedSection(footer = notes.takeIf { it.isNotEmpty() }?.joinToString("\n")) {
        FigureGrid(
            listOf(
                Figure(stringResource(R.string.you_2), wholeNumber(page.yourMessages.toDouble())),
                Figure(stringResource(R.string.coach), wholeNumber(page.coachReplies.toDouble())),
                Figure(
                    stringResource(R.string.helpful),
                    ratings?.let { stringResource(R.string.x_x_10, it.helpfulPct) } ?: NO_VALUE,
                ),
            )
        )
    }
    SeriesSection(stringResource(R.string.messages), page.messages)
    Highlights(page.highlights)
}
