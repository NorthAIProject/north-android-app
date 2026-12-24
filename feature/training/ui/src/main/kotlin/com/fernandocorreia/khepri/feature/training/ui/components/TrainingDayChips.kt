package com.fernandocorreia.khepri.feature.training.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.fernandocorreia.khepri.core.ui.WeekdayChips
import com.fernandocorreia.khepri.feature.training.domain.model.WEEKDAYS

/** The days a week trains, by the names the server gives them. One of [locked] has been trained, and stays. */
@Composable
internal fun TrainingDayChips(
    selected: Set<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    locked: Set<String> = emptySet(),
) {
    WeekdayChips(
        selected.mapNotNull(::dayOf).toSet(),
        onToggle = { onToggle(WEEKDAYS[it.ordinal]) },
        modifier = modifier,
        locked = locked.mapNotNull(::dayOf).toSet(),
    )
}
