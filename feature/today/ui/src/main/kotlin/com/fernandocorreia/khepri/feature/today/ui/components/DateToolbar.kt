package com.fernandocorreia.khepri.feature.today.ui.components

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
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
 * iOS `TodayScreen`'s title and toolbar: "Today", or the stepped-to day ("Wed 25 Nov"), with previous and next, and
 * Today while on another day; "+" opens Quick Add. Next always steps on, into future days too, as iOS.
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
) {
    val locale = appLocale()
    val title =
        if (isToday) stringResource(R.string.today)
        else DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEdMMM"), locale).format(date)
    // Large text leaves a date no room beside the buttons: it goes over them.
    FlowRow(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
        horizontalArrangement = Arrangement.End,
        itemVerticalAlignment = Alignment.CenterVertically,
        maxItemsInEachRow = if (isLargeText() && !isToday) 1 else 2,
    ) {
        ShrinkingText(
            title,
            MaterialTheme.typography.headlineMedium,
            Modifier.weight(1f),
            fontWeight = FontWeight.Bold,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Step(TodayR.drawable.ic_chevron_left, R.string.previous_day, "day-previous", onPrevious)
            if (!isToday) {
                TextButton(onClick = onToday, modifier = Modifier.testTag("day-today")) {
                    Text(stringResource(R.string.today), color = KhepriTheme.colors.signal)
                }
            }
            Step(TodayR.drawable.ic_chevron_right, R.string.next_day, "day-next", onNext)
            Step(R.drawable.ic_add, R.string.add_to_your_day, "day-add", onAdd)
        }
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
