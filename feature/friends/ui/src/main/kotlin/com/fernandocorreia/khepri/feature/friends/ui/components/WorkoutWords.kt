package com.fernandocorreia.khepri.feature.friends.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.dayAndMonth
import com.fernandocorreia.khepri.core.ui.groupedText
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.core.ui.wholeNumber
import com.fernandocorreia.khepri.feature.friends.domain.model.CardExercise
import com.fernandocorreia.khepri.feature.friends.domain.model.WorkoutCard
import java.text.DecimalFormatSymbols
import java.time.ZoneId
import kotlin.math.roundToLong

/** Time, sets, volume, then distance: "60 min · 9 sets · 3,201 kg". A part that is zero is left out. */
@Composable
@ReadOnlyComposable
internal fun statsText(card: WorkoutCard): String =
    listOfNotNull(
            card.minutes.takeIf { it > 0 }?.let { groupedText(R.string.x_min, it) },
            setsText(card.sets),
            volumeText(card.volumeKg),
            card.meters
                ?.takeIf { it > 0 }
                ?.let {
                    stringResource(R.string.x_km, upToOneDecimal(it / METERS_PER_KM, appLocale()))
                },
        )
        .joinToString(SEPARATOR)

/** The line under an exercise: "4 sets · 1,600 kg · 100 kg × 5". */
@Composable
@ReadOnlyComposable
internal fun detailText(exercise: CardExercise): String =
    listOfNotNull(setsText(exercise.sets), volumeText(exercise.volumeKg), exercise.best?.let { bestText(it) })
        .joinToString(SEPARATOR)

/** The server writes the heaviest set with a point; the reader's decimal mark replaces it: "22,5 kg × 8". */
@Composable
@ReadOnlyComposable
internal fun bestText(best: String): String {
    val mark = DecimalFormatSymbols.getInstance(appLocale()).decimalSeparator
    return POINT.replace(best) { it.groupValues[1] + mark }
}

/** The line above a card: its name and the day it ended. */
@Composable
@ReadOnlyComposable
internal fun titleLine(card: WorkoutCard, zone: ZoneId): String =
    card.name + SEPARATOR + dayAndMonth(card.endedAt.atZone(zone).toLocalDate(), appLocale())

/** A session without sets says nothing of them. */
@Composable
@ReadOnlyComposable
private fun setsText(sets: Int): String? = if (sets < 1) null else pluralStringResource(R.plurals.x_sets, sets, sets)

@Composable
@ReadOnlyComposable
private fun volumeText(kg: Double): String? =
    if (kg <= 0) null else stringResource(R.string.x_kg, wholeNumber(kg.roundToLong().toDouble()))

internal const val SEPARATOR = " · "
private const val METERS_PER_KM = 1000
private val POINT = Regex("(\\d)\\.(?=\\d)")
