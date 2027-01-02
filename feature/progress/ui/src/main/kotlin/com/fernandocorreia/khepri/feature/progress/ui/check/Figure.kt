package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.oneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyComposition
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits

/** A number of a check's composition in words; the [isShort] ones are worth a place on the page of all checks. */
internal data class Figure(@param:StringRes val label: Int, val value: String, val note: String?, val isShort: Boolean)

/** Everything but the body fat itself. What the server could not work out is left out. */
@Composable
internal fun BodyComposition.figures(units: StatsUnits): List<Figure> {
    val locale = appLocale()
    return listOfNotNull(
        bmi?.let { bmi ->
            // The star leads to the note under the numbers.
            val band = bmiBand?.let { "${stringResource(it.label)}*" }
            Figure(R.string.progress_bmi, oneDecimal(bmi), band, isShort = true)
        },
        waistToHeight?.let { Figure(R.string.progress_whtr, decimals(it, 2, locale), waistBand(it), isShort = true) },
        leanKg?.let {
            val note = stringResource(R.string.progress_lean_note)
            Figure(R.string.progress_lean, units.weightRange(it), note, isShort = false)
        },
        ffmi?.let {
            val range = "${decimals(it.low, 1, locale)}–${decimals(it.high, 1, locale)}"
            Figure(R.string.progress_ffmi, range, stringResource(R.string.progress_ffmi_note), isShort = false)
        },
    )
}
