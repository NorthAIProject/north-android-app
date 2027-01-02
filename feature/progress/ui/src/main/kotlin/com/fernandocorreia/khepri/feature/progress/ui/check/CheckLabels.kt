package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.Clarity
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.components.lengthUnit
import com.fernandocorreia.khepri.feature.progress.ui.components.weightUnit

@get:StringRes
internal val Measure.label: Int
    get() =
        when (this) {
            Measure.Height -> R.string.progress_m_height
            Measure.Weight -> R.string.weight
            Measure.Waist -> R.string.waist
            Measure.NarrowWaist -> R.string.progress_m_waist_narrow
            Measure.Neck -> R.string.progress_m_neck
            Measure.Hips -> R.string.hips
            Measure.Chest -> R.string.chest
            Measure.Thigh -> R.string.thigh
            Measure.Arm -> R.string.arm
        }

@get:StringRes
internal val Pose.label: Int
    get() =
        when (this) {
            Pose.Front -> R.string.front_2
            Pose.Side -> R.string.side
            Pose.Back -> R.string.pose_back
        }

/** Null is no reminder. */
@get:StringRes
internal val Cadence?.label: Int
    get() =
        when (this) {
            Cadence.Weekly -> R.string.weekly
            Cadence.Biweekly -> R.string.every_2_weeks
            Cadence.Monthly -> R.string.monthly
            null -> R.string.off
        }

/** How sure a model was of what it saw. */
@get:StringRes
internal val Clarity.confidence: Int
    get() =
        when (this) {
            Clarity.High -> R.string.high_confidence
            Clarity.Medium -> R.string.medium_confidence
            Clarity.Low -> R.string.low_confidence
        }

/** "kg", "in". */
@Composable
internal fun Measure.unit(units: StatsUnits): String =
    if (this == Measure.Weight) units.weightUnit() else units.lengthUnit()

/** "82.5 kg", "33.1 in": [value] is in [units] already. */
@Composable
internal fun Measure.text(value: Double, units: StatsUnits): String =
    stringResource(R.string.x_x_4, upToOneDecimal(value, appLocale()), unit(units))

/** "+0.4", with a true minus the other way. */
@Composable
internal fun changeText(change: Double): String =
    if (change > 0) "+${upToOneDecimal(change, appLocale())}" else "−${upToOneDecimal(-change, appLocale())}"

/** "Waist (cm)": the name of a field, and the unit it is typed in. */
internal fun withUnit(name: String, unit: String): String = "$name ($unit)"
