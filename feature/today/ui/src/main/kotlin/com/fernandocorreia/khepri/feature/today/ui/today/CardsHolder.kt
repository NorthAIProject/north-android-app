package com.fernandocorreia.khepri.feature.today.ui.today

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.Recovery
import com.fernandocorreia.khepri.core.ui.shown
import com.fernandocorreia.khepri.feature.today.domain.model.FirstWeek
import com.fernandocorreia.khepri.feature.today.domain.model.Headline
import com.fernandocorreia.khepri.feature.today.domain.model.LighterDay
import com.fernandocorreia.khepri.feature.today.domain.model.Outreach
import com.fernandocorreia.khepri.feature.today.domain.usecase.AnswerOutreach
import com.fernandocorreia.khepri.feature.today.domain.usecase.ChooseLighterDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.MarkFirstWeekDay
import com.fernandocorreia.khepri.feature.today.domain.usecase.TodayCardReads
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/** The cards of Today that are read live. The first three can be answered. */
enum class TodayCard {
    FirstWeek,
    Outreach,
    LighterDay,
    Recovery,
    News,
}

/** What the live cards show; null or empty is no card. A card in [sending] waits for its answer to be taken. */
data class CardsState(
    val firstWeek: FirstWeek? = null,
    val outreach: Outreach? = null,
    val lighterDay: LighterDay? = null,
    val recovery: Recovery? = null,
    val news: List<Headline> = emptyList(),
    val sending: Set<TodayCard> = emptySet(),
    val errors: Map<TodayCard, AppError> = emptyMap(),
) {
    /** The lighter day, unless the coach's message already offers the same answers. */
    val shownLighterDay: LighterDay?
        get() = lighterDay.takeUnless { outreach?.coversRecovery == true }
}

/**
 * Today's live cards, held by the screen only. They appear together once all have answered, or after [PATIENCE_MS] with
 * what there is. A failed read keeps a card. An answer is shown from its own response, so a read of that card from
 * before it is dropped. Confined to the main thread, as [scope] is.
 */
class CardsHolder
private constructor(
    private val reads: TodayCardReads,
    private val markDay: MarkFirstWeekDay,
    private val answerOutreach: AnswerOutreach,
    private val chooseLighterDay: ChooseLighterDay,
    private val scope: CoroutineScope,
) {
    class Factory
    @Inject
    constructor(
        private val reads: TodayCardReads,
        private val markDay: MarkFirstWeekDay,
        private val answerOutreach: AnswerOutreach,
        private val chooseLighterDay: ChooseLighterDay,
    ) {
        fun create(scope: CoroutineScope): CardsHolder =
            CardsHolder(reads, markDay, answerOutreach, chooseLighterDay, scope)
    }

    private val mutable = MutableStateFlow(CardsState())
    val state: StateFlow<CardsState> = mutable.asStateFlow()

    /** What is known, on screen or not yet. */
    private var known = CardsState()
    private var day: LocalDate? = null
    private var isShown = false
    private var patience: Job? = null
    private var round: Job? = null
    private val reading = mutableMapOf<TodayCard, Job>()

    /** Reads every card but one being answered. On another day than the last, the old day's cards go first. */
    fun refresh(today: LocalDate) {
        if (today != day) startDay(today)
        change { copy(errors = emptyMap()) }
        round?.cancel()
        val jobs = (TodayCard.entries - known.sending).map(::read)
        if (isShown) return
        round = scope.launch {
            jobs.joinAll()
            show()
        }
        if (patience?.isActive != true) {
            patience = scope.launch {
                delay(PATIENCE_MS)
                show()
            }
        }
    }

    /** Refreshes only if the day has turned: an answer names no day, so the old day's cards must not take one. */
    fun turnTo(today: LocalDate) {
        if (day != null && today != day) refresh(today)
    }

    fun markDone() {
        val week = known.firstWeek ?: return
        if (week.isUnderWay && !week.doneToday) send(TodayCard.FirstWeek, { markDay() }) { copy(firstWeek = it) }
    }

    fun answer(action: String) {
        val message = known.outreach?.takeIf { action in it.actions } ?: return
        send(TodayCard.Outreach, { answerOutreach(message.id, action) }) { copy(outreach = it) }
    }

    fun chooseLighter(lighter: Boolean) {
        if (known.lighterDay == null) return
        send(TodayCard.LighterDay, { chooseLighterDay(lighter) }) { copy(lighterDay = it) }
    }

    private fun startDay(today: LocalDate) {
        day = today
        reading.values.forEach(Job::cancel)
        reading.clear()
        patience?.cancel()
        isShown = false
        known = CardsState()
        mutable.value = known
    }

    private fun read(card: TodayCard): Job {
        reading[card]?.cancel()
        val job = scope.launch {
            when (card) {
                TodayCard.FirstWeek -> take(reads.firstWeek()) { copy(firstWeek = it) }
                TodayCard.Outreach -> take(reads.outreach()) { copy(outreach = it) }
                TodayCard.LighterDay -> take(reads.lighterDay()) { copy(lighterDay = it) }
                TodayCard.Recovery -> take(reads.recovery()) { copy(recovery = it) }
                TodayCard.News -> take(reads.news()) { copy(news = it) }
            }
        }
        reading[card] = job
        return job
    }

    private fun <T> take(outcome: Outcome<T>, put: CardsState.(T) -> CardsState) {
        if (outcome is Outcome.Ok) change { put(outcome.value) }
    }

    /** One answer at a time on a card. A refused one is told, and the card is read again for what is true now. */
    private fun <T> send(card: TodayCard, write: suspend () -> Outcome<T>, put: CardsState.(T) -> CardsState) {
        if (card in known.sending) return
        reading.remove(card)?.cancel()
        val asked = day
        change { copy(sending = sending + card, errors = errors - card) }
        scope.launch {
            val outcome = write()
            if (asked != day) return@launch
            change { copy(sending = sending - card) }
            when (outcome) {
                is Outcome.Ok -> change { put(outcome.value) }
                is Outcome.Err ->
                    outcome.error.shown()?.let { error ->
                        change { copy(errors = errors + (card to error)) }
                        read(card)
                    }
            }
        }
    }

    private fun show() {
        patience?.cancel()
        isShown = true
        mutable.value = known
    }

    private fun change(edit: CardsState.() -> CardsState) {
        known = known.edit()
        if (isShown) mutable.value = known
    }

    private companion object {
        const val PATIENCE_MS = 2_000L
    }
}
