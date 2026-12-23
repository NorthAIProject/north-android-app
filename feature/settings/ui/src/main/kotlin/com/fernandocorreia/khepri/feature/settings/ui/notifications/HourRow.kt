package com.fernandocorreia.khepri.feature.settings.ui.notifications

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.fernandocorreia.khepri.core.ui.MenuRow
import com.fernandocorreia.khepri.core.ui.timeOfDay
import java.time.LocalTime

/** A whole local hour, 0 to 23, labelled as the app writes a time ("08:00", "8:00 AM"). iOS `HourPicker`. */
@Composable
internal fun HourRow(
    label: String,
    hour: Int,
    open: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val hours = HOURS.map { it to timeOfDay(LocalTime.of(it, 0)) }
    MenuRow(
        label = label,
        value = hours.getOrNull(hour)?.second.orEmpty(),
        options = hours,
        chosen = hour,
        open = open,
        onOpen = onOpen,
        onDismiss = onDismiss,
        onPick = onPick,
        tag = tag,
        modifier = modifier,
    )
}

private val HOURS = 0..23
