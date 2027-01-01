package com.fernandocorreia.khepri.feature.widgets.domain

import com.fernandocorreia.khepri.core.common.DayAtAGlance
import com.fernandocorreia.khepri.core.common.DayNumbers
import com.fernandocorreia.khepri.core.common.GlanceSession
import com.fernandocorreia.khepri.core.common.QuickCheckIn
import com.fernandocorreia.khepri.core.common.QuickCheckInEnd
import com.fernandocorreia.khepri.core.common.QuickCheckInSource
import com.fernandocorreia.khepri.core.common.SessionAtAGlance
import com.fernandocorreia.khepri.core.common.SessionOutlook
import com.fernandocorreia.khepri.core.common.SessionReading
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.widgets.domain.model.Glance
import com.fernandocorreia.khepri.feature.widgets.domain.model.HeldMood
import com.fernandocorreia.khepri.feature.widgets.domain.repository.WidgetRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

internal val OFFLINE = Outcome.Err(AppError.Network(interrupted = false))

internal class FakeSession(outlook: SessionOutlook = SessionOutlook.SignedIn) : SessionReading {
    override val outlook = MutableStateFlow(outlook)
}

internal class FakeWidgets(glance: Glance? = null) : WidgetRepository {
    val glance = MutableStateFlow(glance)
    val mood = MutableStateFlow<HeldMood?>(null)

    override fun glance() = glance

    var full = false

    override suspend fun keep(glance: Glance): Outcome<Unit> {
        if (full) return Outcome.Err(AppError.Storage)
        this.glance.value = glance
        return Outcome.Ok(Unit)
    }

    override suspend fun forgetDay() {
        glance.value = null
    }

    override fun mood() = mood

    override suspend fun hold(mood: HeldMood?) {
        this.mood.value = mood
    }
}

internal class FakeDay(var numbers: Outcome<DayNumbers> = OFFLINE) : DayAtAGlance {
    val logged = mutableListOf<Int>()
    var answer: Outcome<Unit> = Outcome.Ok(Unit)
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun read() = numbers

    override suspend fun logWater(ml: Int): Outcome<Unit> {
        logged += ml
        gate?.await()
        return answer
    }
}

internal class FakeTraining(var session: Outcome<GlanceSession?> = Outcome.Ok(null)) : SessionAtAGlance {
    override suspend fun read() = session
}

internal class FakeCheckIns(var answer: Outcome<QuickCheckInEnd>) : QuickCheckIn {
    val filed = mutableListOf<Triple<Int, Int, QuickCheckInSource>>()

    override suspend fun file(mood: Int, energy: Int, from: QuickCheckInSource): Outcome<QuickCheckInEnd> {
        filed += Triple(mood, energy, from)
        return answer
    }
}

internal class TestClock(var now: Instant, private val zone: ZoneId) : Clock() {
    override fun getZone() = zone

    override fun withZone(zone: ZoneId) = TestClock(now, zone)

    override fun instant() = now
}

internal val TODAY: LocalDate = LocalDate.of(2026, 9, 23)

internal fun glance(date: LocalDate = TODAY, water: Int = 1250) = Glance(date, DayNumbers(6, false, water, 2500), null)
