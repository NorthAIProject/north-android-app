package com.fernandocorreia.khepri.feature.crews.ui.space

import java.time.Duration
import java.time.Instant

/** For how long a crew keeps quiet. */
sealed interface Mute {
    /** The one that is on already, kept as it is. */
    data class Current(val until: Instant) : Mute

    data object Off : Mute

    data class For(val time: Duration) : Mute

    fun until(now: Instant): Instant? =
        when (this) {
            is Current -> until
            Off -> null
            is For -> now + time
        }

    companion object {
        val Hour: Mute = For(Duration.ofHours(1))
        val Day: Mute = For(Duration.ofDays(1))
        val Week: Mute = For(Duration.ofDays(7))

        fun initial(mutedUntil: Instant?, now: Instant): Mute =
            mutedUntil?.takeIf { it.isAfter(now) }?.let(::Current) ?: Off

        /** One that is on comes first, so saving something else does not lift it. */
        fun choices(mutedUntil: Instant?, now: Instant): List<Mute> =
            listOfNotNull(initial(mutedUntil, now).takeIf { it != Off }, Off, Hour, Day, Week)
    }
}
