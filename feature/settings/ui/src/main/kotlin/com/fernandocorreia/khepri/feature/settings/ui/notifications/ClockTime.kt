package com.fernandocorreia.khepri.feature.settings.ui.notifications

import java.time.LocalTime
import java.util.Locale

/** iOS `ClockTime`: quiet hours are "HH:MM" on the wire and a time of day in the picker. */
internal object ClockTime {
    /**
     * "22:00" → 22:00. A part that is missing or out of range reads as 0. (iOS rolls such a part over instead; the
     * server only ever sends valid times, so the two never differ in practice.)
     */
    fun clockTimeOf(wire: String): LocalTime {
        val parts = wire.split(":").map { it.trim().toIntOrNull() }
        val hour = parts.getOrNull(0)?.takeIf { it in 0..MAX_HOUR } ?: 0
        val minute = parts.getOrNull(1)?.takeIf { it in 0..MAX_MINUTE } ?: 0
        return LocalTime.of(hour, minute)
    }

    /** Always Latin digits: the server reads "07:05", whatever the app's language. */
    fun wire(time: LocalTime): String = String.format(Locale.ROOT, "%02d:%02d", time.hour, time.minute)

    private const val MAX_HOUR = 23
    private const val MAX_MINUTE = 59
}
