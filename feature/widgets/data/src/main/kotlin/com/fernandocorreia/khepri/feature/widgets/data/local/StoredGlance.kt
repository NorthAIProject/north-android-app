package com.fernandocorreia.khepri.feature.widgets.data.local

import com.fernandocorreia.khepri.core.common.DayNumbers
import com.fernandocorreia.khepri.core.common.GlanceSession
import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import com.fernandocorreia.khepri.feature.widgets.domain.model.HeldMood
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.serialization.Serializable

/** [Glance] on disk, without anything `CLAUDE.md` keeps off it. */
@Serializable
internal data class StoredGlance(
    val date: String,
    val streak: Int,
    val isCheckedIn: Boolean,
    val waterMl: Int,
    val waterTargetMl: Int,
    val session: StoredSession? = null,
    val isSessionKnown: Boolean = true,
)

@Serializable
internal data class StoredSession(
    val focus: String,
    val isDone: Boolean,
    val seconds: Long? = null,
    val weekday: Int? = null,
    val time: String? = null,
    val isToday: Boolean = false,
)

@Serializable internal data class StoredMood(val mood: Int, val picked: Long)

internal fun Glance.toStored() =
    StoredGlance(
        date.toString(),
        day.streak,
        day.isCheckedIn,
        day.waterMl,
        day.waterTargetMl,
        session?.toStored(),
        isSessionKnown,
    )

private fun GlanceSession.toStored() =
    when (this) {
        is GlanceSession.Done -> StoredSession(focus, isDone = true, seconds = length?.seconds)
        is GlanceSession.Planned ->
            StoredSession(
                focus,
                isDone = false,
                weekday = weekday?.value,
                time = time?.toString(),
                isToday = isToday,
            )
    }

internal fun StoredGlance.toGlance() =
    Glance(
        LocalDate.parse(date),
        DayNumbers(streak, isCheckedIn, waterMl, waterTargetMl),
        session?.toSession(),
        isSessionKnown,
    )

private fun StoredSession.toSession(): GlanceSession =
    if (isDone) GlanceSession.Done(focus, seconds?.let(Duration::ofSeconds))
    else GlanceSession.Planned(focus, weekday?.let(DayOfWeek::of), time?.let(LocalTime::parse), isToday)

internal fun HeldMood.toStored() = StoredMood(mood, picked.toEpochMilli())

internal fun StoredMood.toHeld() = HeldMood(mood, Instant.ofEpochMilli(picked))
