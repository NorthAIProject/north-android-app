package com.fernandocorreia.khepri.feature.crews.ui.components

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.fernandocorreia.khepri.core.ui.appLocale
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** When a message was sent, as somebody reading it at [now] needs it: the time, with the day unless that is today. */
@Composable
internal fun messageTime(at: Instant, now: ZonedDateTime): String =
    timeOn(if (at.atZone(now.zone).toLocalDate() == now.toLocalDate()) "" else "dMMM", at, now)

/** A time within the next week or so: "Wed 18:00". */
@Composable internal fun weekdayAndTime(at: Instant, now: ZonedDateTime): String = timeOn("EEE", at, now)

@Composable
private fun timeOn(day: String, at: Instant, now: ZonedDateTime): String {
    val locale = appLocale()
    val time = if (DateFormat.is24HourFormat(LocalContext.current)) "Hm" else "hm"
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, day + time), locale)
        .format(at.atZone(now.zone))
}
