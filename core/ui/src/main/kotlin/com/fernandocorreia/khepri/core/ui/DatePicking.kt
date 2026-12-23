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

/** The Material calendar on [date], from [earliestYear] to [latest]; OK sends the picked day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun DateDialog(
    date: LocalDate,
    latest: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    earliestYear: Int = EARLIEST_YEAR,
) {
    val upToLatest =
        remember(latest) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= latest.utcMillis()

                override fun isSelectableYear(year: Int) = year <= latest.year
            }
        }
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = date.utcMillis(),
            yearRange = earliestYear..latest.year,
            selectableDates = upToLatest,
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

private const val EARLIEST_YEAR = 2000
