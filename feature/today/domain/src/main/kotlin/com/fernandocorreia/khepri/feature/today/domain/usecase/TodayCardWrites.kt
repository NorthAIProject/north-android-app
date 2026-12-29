package com.fernandocorreia.khepri.feature.today.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.BodyEntry
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeek
import com.fernandocorreia.khepri.feature.today.domain.model.LighterDay
import com.fernandocorreia.khepri.feature.today.domain.model.Outreach
import com.fernandocorreia.khepri.feature.today.domain.repository.BodyRepository
import com.fernandocorreia.khepri.feature.today.domain.repository.TodayCardsRepository
import javax.inject.Inject

private suspend fun <T> AccountWrites.announced(
    bus: DataChangeBus,
    vararg scopes: DataScope,
    write: suspend () -> Outcome<T>,
): Outcome<T> = run { write().also { if (it is Outcome.Ok) scopes.forEach(bus::changed) } }

/** The day's small thing is done. */
class MarkFirstWeekDay
@Inject
constructor(
    private val repository: TodayCardsRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(): Outcome<FirstWeek> =
        writes.announced(bus, DataScope.Day) { repository.markDayDone() }
}

/** Ends the first week, which writes its review. */
class FinishFirstWeek
@Inject
constructor(
    private val repository: TodayCardsRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(): Outcome<FirstWeek> = writes.announced(bus, DataScope.Day) { repository.finishWeek() }
}

/** Answers the coach's message. An answer can move a session or make the day lighter, so Training reloads too. */
class AnswerOutreach
@Inject
constructor(
    private val repository: TodayCardsRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(id: String, action: String): Outcome<Outreach> =
        writes.announced(bus, DataScope.Training, DataScope.Day) { repository.answer(id, action) }
}

/** Takes the lighter day, or keeps the plan. */
class ChooseLighterDay
@Inject
constructor(
    private val repository: TodayCardsRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(lighter: Boolean): Outcome<LighterDay> =
        writes.announced(bus, DataScope.Training, DataScope.Day) { repository.chooseLighter(lighter) }
}

/** Saves one thing of the body sheet. A target weight is on Body and Goal as well, which reloads with Nutrition. */
class LogBody
@Inject
constructor(
    private val repository: BodyRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(entry: BodyEntry): Outcome<Unit> {
        val scopes =
            if (entry is BodyEntry.TargetWeight) arrayOf(DataScope.Nutrition, DataScope.Day) else arrayOf(DataScope.Day)
        return writes.announced(bus, *scopes) { repository.log(entry) }
    }
}
