package com.fernandocorreia.khepri.feature.today.ui.body

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.today.domain.model.SoreArea

/** Body regions, head to foot, with the server's keys. */
internal enum class BodyRegion(val key: String, @StringRes val label: Int) {
    Neck("neck", R.string.neck),
    Shoulders("shoulders", R.string.shoulders),
    Chest("chest", R.string.chest),
    UpperBack("upper_back", R.string.upper_back),
    LowerBack("lower_back", R.string.lower_back),
    Abs("abs", R.string.abs),
    Biceps("biceps", R.string.biceps),
    Triceps("triceps", R.string.triceps),
    Forearms("forearms", R.string.forearms),
    Hips("hips", R.string.hips),
    Glutes("glutes", R.string.glutes),
    Quads("quads", R.string.quads),
    Hamstrings("hamstrings", R.string.hamstrings),
    Knees("knees", R.string.knees),
    Calves("calves", R.string.calves),
    Feet("feet", R.string.feet),
}

/** One this build does not know as the server wrote it. */
@Composable
internal fun regionName(key: String): String =
    BodyRegion.entries.find { it.key == key }?.let { stringResource(it.label) } ?: key

private const val SORE = 2
private const val PAINFUL = 3

internal val Severities = 1..PAINFUL

@Composable
internal fun severityName(severity: Int): String =
    stringResource(
        when (severity) {
            PAINFUL -> R.string.painful
            SORE -> R.string.sore
            else -> R.string.stiff
        }
    )

/** "Quads · Sore". */
@Composable
internal fun soreText(area: SoreArea): String = "${regionName(area.region)} · ${severityName(area.severity)}"
