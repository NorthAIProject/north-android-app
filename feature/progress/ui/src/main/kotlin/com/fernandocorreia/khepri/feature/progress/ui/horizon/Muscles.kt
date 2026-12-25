package com.fernandocorreia.khepri.feature.progress.ui.horizon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.muscleName
import com.fernandocorreia.khepri.feature.progress.domain.model.Horizon
import com.fernandocorreia.khepri.feature.progress.domain.model.HorizonDay
import com.fernandocorreia.khepri.feature.progress.ui.components.BodyText
import com.fernandocorreia.khepri.feature.progress.ui.components.MeterBar
import com.fernandocorreia.khepri.feature.progress.ui.components.QuietText
import com.fernandocorreia.khepri.feature.progress.ui.components.StatsSection
import kotlin.math.roundToInt

/** How tired each muscle would be on [day], what iOS colours its figure with: a bar each, in an order that stays. */
@Composable
internal fun Muscles(horizon: Horizon, day: HorizonDay, modifier: Modifier = Modifier) {
    val columns = if (LocalDensity.current.fontScale >= LARGE_TEXT) 1 else 2
    val muscles = remember(horizon) { horizon.muscles }
    StatsSection(title = null, modifier = modifier.testTag("horizon-muscles")) {
        QuietText(note(horizon, day))
        muscles.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(KhepriTheme.spacing.lg)) {
                row.forEach { Muscle(it, day.fatigue[it] ?: 0.0, Modifier.weight(1f)) }
                if (row.size < columns) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Muscle(id: String, tired: Double, modifier: Modifier = Modifier) {
    val name = muscleName(id)
    val share = stringResource(R.string.x_x_10, (tired * PERCENT).roundToInt())
    Column(
        modifier.clearAndSetSemantics {
            contentDescription = name
            stateDescription = share
        },
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs),
    ) {
        BodyText(name)
        MeterBar(tired, color = KhepriTheme.colors.foreground)
    }
}

@Composable
private fun note(horizon: Horizon, day: HorizonDay): String {
    val untrained = day.untrained.take(MOST_NAMED).map { muscleName(it) }
    return when {
        !horizon.hasPlan -> stringResource(R.string.you_follow_no_plan_so_this_shows)
        untrained.isEmpty() -> stringResource(R.string.how_tired_each_muscle_would_be_that)
        else -> stringResource(R.string.untrained_for_over_two_weeks_by_then_x, untrained.joinToString())
    }
}

private const val LARGE_TEXT = 1.5f
private const val PERCENT = 100
private const val MOST_NAMED = 3
