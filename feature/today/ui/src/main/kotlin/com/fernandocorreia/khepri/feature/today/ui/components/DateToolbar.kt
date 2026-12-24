package com.fernandocorreia.khepri.feature.today.ui.components

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.feature.today.ui.R as TodayR
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * iOS `TodayScreen`'s title and toolbar: "Today", or the stepped-to day ("Wed 25 Nov"), with previous and next, the
 * [bell], and "+" for Quick Add. Next always steps on, into future days too, as iOS. On another day the way back to
 * today is under the title: beside the arrows it would push them along, and a second tap on one would land on it.
 */
@Composable
fun DateToolbar(
    date: LocalDate,
    isToday: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    bell: @Composable () -> Unit = {},
) {
    val locale = appLocale()
    val title =
        if (isToday) stringResource(R.string.today)
        else DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEdMMM"), locale).format(date)
    // Large text leaves a date no room beside the buttons: it takes the line under them, and Today its place.
    val isUnder = isLargeText() && !isToday
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { if (isUnder) BackToToday(onToday) else Title(title) }
            Step(TodayR.drawable.ic_chevron_left, R.string.previous_day, "day-previous", onPrevious)
            Step(TodayR.drawable.ic_chevron_right, R.string.next_day, "day-next", onNext)
            bell()
            Step(R.drawable.ic_add, R.string.add_to_your_day, "day-add", onAdd)
        }
        if (isUnder) Title(title) else if (!isToday) BackToToday(onToday)
    }
}

@Composable
private fun Title(title: String) {
    ShrinkingText(
        title,
        MaterialTheme.typography.headlineMedium,
        Modifier.padding(horizontal = 16.dp),
        fontWeight = FontWeight.Bold,
    )
}

/** Its text starts where the title does. */
@Composable
private fun BackToToday(onToday: () -> Unit) {
    TextButton(onClick = onToday, modifier = Modifier.padding(start = 4.dp).testTag("day-today")) {
        Text(stringResource(R.string.today), color = KhepriTheme.colors.signal)
    }
}

@Composable
private fun Step(@DrawableRes icon: Int, @StringRes label: Int, tag: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.testTag(tag)) {
        Icon(painterResource(icon), stringResource(label))
    }
}

@Preview
@Composable
private fun DateToolbarPreview() {
    KhepriTheme {
        DateToolbar(LocalDate.of(2026, 11, 25), isToday = false, onPrevious = {}, onNext = {}, onToday = {}, onAdd = {})
    }
}
