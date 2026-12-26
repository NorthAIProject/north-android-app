package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.upToOneDecimal
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.Clarity
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.ui.components.lengthText
import com.fernandocorreia.khepri.feature.progress.ui.components.weightText

@get:StringRes
internal val Measure.label: Int
    get() =
        when (this) {
            Measure.Weight -> R.string.weight
            Measure.Waist -> R.string.waist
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

/** "82.5 kg", "84 cm": a check is always metric, as on iOS. */
@Composable
internal fun Measure.text(value: Double): String =
    if (this == Measure.Weight) StatsUnits.Metric.weightText(value) else StatsUnits.Metric.lengthText(value)

/** "+0.4", with a true minus the other way. */
@Composable
internal fun changeText(change: Double): String =
    if (change > 0) "+${upToOneDecimal(change, appLocale())}" else "−${upToOneDecimal(-change, appLocale())}"
