package com.fernandocorreia.khepri.feature.widgets.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.common.DayAtAGlance
import com.fernandocorreia.khepri.core.common.DayNumbers
import com.fernandocorreia.khepri.core.common.QuickCheckIn
import com.fernandocorreia.khepri.core.common.QuickCheckInSource
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.widgets.domain.model.HeldMood
import com.fernandocorreia.khepri.feature.widgets.domain.model.QuickChoice
import com.fernandocorreia.khepri.feature.widgets.domain.model.TapState
import com.fernandocorreia.khepri.feature.widgets.domain.repository.WidgetRepository
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** The Today widget's button and the launcher's shortcut (iOS `LogWaterIntent`). */
class LogGlass
@Inject
constructor(
    private val day: DayAtAGlance,
    private val repository: WidgetRepository,
    private val taps: WidgetTaps,
) {
    suspend operator fun invoke(ml: Int = GLASS_ML): TapState =
        taps.save(TapState.GlassNotSaved) {
            day.logWater(ml).also { answer ->
                if (answer is Outcome.Ok) repository.show { it.copy(waterMl = it.waterMl + ml) }
            }
        }

    companion object {
        const val GLASS_ML = 250
    }
}

/** The first tap of a check-in (iOS `PickCheckInMoodIntent`). Answers when it lapses, or null when it was not held. */
class PickMood
@Inject
constructor(
    private val repository: WidgetRepository,
    private val taps: WidgetTaps,
    @AccountClock private val clock: Clock,
) {
    suspend operator fun invoke(choice: QuickChoice): Instant? {
        var picked: HeldMood? = null
        taps.save(TapState.CheckInNotSaved) {
            val mood = HeldMood(choice.value, clock.instant())
            repository.hold(mood)
            picked = mood
            Outcome.Ok(Unit)
        }
        return picked?.lapses(clock.zone)
    }
}

/**
 * The second tap (iOS `FileQuickCheckInIntent`). A mood that lapsed files nothing, and the widget asks for it again.
 * One that did not save stays held, so the same tap can be made again.
 */
class FileCheckIn
@Inject
constructor(
    private val checkIn: QuickCheckIn,
    private val repository: WidgetRepository,
    private val taps: WidgetTaps,
    @AccountClock private val clock: Clock,
) {
    suspend operator fun invoke(energy: QuickChoice) =
        taps.save(TapState.CheckInNotSaved) {
            val held = repository.mood().first()
            if (held?.isHeld(clock.instant(), clock.zone) == true) file(held.mood, energy.value)
            else Outcome.Ok(repository.hold(null))
        }

    private suspend fun file(mood: Int, energy: Int): Outcome<Unit> =
        when (val answer = checkIn.file(mood, energy, QuickCheckInSource.Widget)) {
            is Outcome.Err -> answer
            is Outcome.Ok -> {
                repository.show { it.copy(streak = answer.value.streak, isCheckedIn = true) }
                Outcome.Ok(repository.hold(null))
            }
        }
}

/** Back to the mood (iOS `CancelQuickCheckInIntent`). */
class LetGoOfMood @Inject constructor(private val repository: WidgetRepository, private val taps: WidgetTaps) {
    suspend operator fun invoke() = taps.save(TapState.CheckInNotSaved) { Outcome.Ok(repository.hold(null)) }
}

/**
 * What was shown has had its time. Lets go of a mood that is no longer held and of a day that is over, and answers
 * whether there is nothing of today to show until it is read again.
 */
class LapseShown
@Inject
constructor(
    private val repository: WidgetRepository,
    private val refresh: RefreshGlance,
    @AccountClock private val clock: Clock,
) {
    suspend operator fun invoke(): Boolean {
        val mood = repository.mood().first()
        if (mood != null && !mood.isHeld(clock.instant(), clock.zone)) repository.hold(null)
        return refresh.letGoOfYesterday()
    }
}

/** What the server just said, until everything is read again. */
private suspend fun WidgetRepository.show(change: (DayNumbers) -> DayNumbers) {
    glance().first()?.let { keep(it.copy(day = change(it.day))) }
}
