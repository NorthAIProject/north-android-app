package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** iOS `DatePicker(.date)`: the [label] and the [date]; a tap opens the Material calendar. */
@Composable
public fun DateRow(label: String, date: LocalDate, onOpen: () -> Unit, tag: String, modifier: Modifier = Modifier) {
    NavigationRow(
        label,
        onClick = onOpen,
        value = abbreviatedDate(date, appLocale()),
        chevron = false,
        modifier = modifier.testTag(tag),
    )
}

/**
 * The Material calendar on [date], from [earliest] to [latest]; OK sends the picked day. A [date] outside them, a
 * deadline that has passed say, is not chosen: the calendar opens at the nearest day there is.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun DateDialog(
    date: LocalDate,
    latest: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    earliest: LocalDate = EARLIEST,
) {
    val offered =
        remember(earliest, latest) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    utcTimeMillis in earliest.utcMillis()..latest.utcMillis()

                override fun isSelectableYear(year: Int) = year in earliest.year..latest.year
            }
        }
    val nearest = date.coerceIn(earliest, latest)
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = date.takeIf { it == nearest }?.utcMillis(),
            initialDisplayedMonthMillis = nearest.utcMillis(),
            yearRange = earliest.year..latest.year,
            selectableDates = offered,
        )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        confirmButton = {
            TextButton(
                onClick = { onPick(state.day() ?: date) },
                enabled = state.selectedDateMillis != null,
                modifier = Modifier.testTag("date-dialog-ok"),
            ) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) {
        DatePicker(state, Modifier.verticalScroll(rememberScrollState()))
    }
}

/** The calendar counts its days in UTC, whatever the zone. */
private fun LocalDate.utcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

@OptIn(ExperimentalMaterial3Api::class)
private fun DatePickerState.day(): LocalDate? = selectedDateMillis?.let {
    Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
}

private val EARLIEST = LocalDate.of(2000, 1, 1)
