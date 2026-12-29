package com.fernandocorreia.khepri.feature.today.ui.today

import androidx.compose.runtime.Composable
import com.fernandocorreia.khepri.feature.today.ui.components.FirstWeekCard
import com.fernandocorreia.khepri.feature.today.ui.components.LighterDayCard
import com.fernandocorreia.khepri.feature.today.ui.components.NewsCard
import com.fernandocorreia.khepri.feature.today.ui.components.OutreachCard
import com.fernandocorreia.khepri.feature.today.ui.components.RecoveryCard

/** The first week's card, while there is one. */
@Composable
internal fun FirstWeekPart(cards: CardsState, onEvent: (TodayEvent) -> Unit) {
    cards.firstWeek
        ?.takeIf { it.showsCard }
        ?.let { week ->
            FirstWeekCard(
                week,
                sending = TodayCard.FirstWeek in cards.sending,
                error = cards.errors[TodayCard.FirstWeek],
                onDone = { onEvent(TodayEvent.MarkFirstWeekDone) },
                onReview = { onEvent(TodayEvent.OpenFirstWeekReview) },
            )
        }
}

/** What the coach has to say about today: its message, and the lighter day unless the message is about that. */
@Composable
internal fun CoachParts(cards: CardsState, onEvent: (TodayEvent) -> Unit) {
    cards.outreach?.let { message ->
        OutreachCard(
            message,
            sending = TodayCard.Outreach in cards.sending,
            error = cards.errors[TodayCard.Outreach],
            onAnswer = { onEvent(TodayEvent.AnswerOutreach(it)) },
        )
    }
    cards.shownLighterDay?.let { day ->
        LighterDayCard(
            day,
            sending = TodayCard.LighterDay in cards.sending,
            error = cards.errors[TodayCard.LighterDay],
            onChoose = { onEvent(TodayEvent.ChooseLighter(it)) },
        )
    }
}

/** Today's recovery against the usual; nothing without readings. */
@Composable
internal fun RecoveryPart(cards: CardsState) {
    cards.recovery?.let { RecoveryCard(it) }
}

@Composable
internal fun NewsPart(cards: CardsState) {
    if (cards.news.isNotEmpty()) NewsCard(cards.news)
}
