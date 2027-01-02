package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.feature.progress.domain.model.BmiBand
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.FatConfidence
import com.fernandocorreia.khepri.feature.progress.domain.model.FatSource
import com.fernandocorreia.khepri.feature.progress.domain.model.Lighting
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoRefusal
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.ScanMethod
import com.fernandocorreia.khepri.feature.progress.domain.model.Span
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.weight
import com.fernandocorreia.khepri.feature.progress.ui.components.weightUnit
import java.text.NumberFormat
import java.util.Locale

@get:StringRes
internal val EquationProfile.label: Int
    get() =
        when (this) {
            EquationProfile.Male -> R.string.progress_equation_male
            EquationProfile.Female -> R.string.progress_equation_female
            EquationProfile.Skip -> R.string.progress_equation_skip
        }

@get:StringRes
internal val PoseState.label: Int
    get() =
        when (this) {
            PoseState.Relaxed -> R.string.progress_posestate_relaxed
            PoseState.Flexed -> R.string.progress_posestate_flexed
        }

@get:StringRes
internal val BmiBand.label: Int
    get() =
        when (this) {
            BmiBand.Underweight -> R.string.bmi_band_underweight
            BmiBand.Healthy -> R.string.bmi_band_healthy
            BmiBand.Overweight -> R.string.bmi_band_overweight
            BmiBand.Obese -> R.string.bmi_band_obese
        }

@get:StringRes
internal val FatConfidence.label: Int
    get() =
        when (this) {
            FatConfidence.Low -> R.string.progress_fat_confidence_low
            FatConfidence.Moderate -> R.string.progress_fat_confidence_moderate
            FatConfidence.ModerateHigh -> R.string.progress_fat_confidence_moderate_high
            FatConfidence.TapeOnly -> R.string.progress_fat_confidence_tape_only
        }

@get:StringRes
internal val FatSource.label: Int
    get() =
        when (this) {
            FatSource.Tape -> R.string.progress_fat_source_tape
            FatSource.Photo -> R.string.progress_fat_source_photo
            FatSource.Hybrid -> R.string.progress_fat_source_hybrid
        }

@get:StringRes
internal val Lighting.label: Int
    get() =
        when (this) {
            Lighting.HarshDownlight -> R.string.progress_light_harsh_downlight
            Lighting.Backlit -> R.string.progress_light_backlit
            Lighting.Dim -> R.string.progress_light_dim
        }

@get:StringRes
internal val ScanMethod.label: Int
    get() =
        when (this) {
            ScanMethod.Dexa -> R.string.progress_scan_dexa
            ScanMethod.BodPod -> R.string.progress_scan_bod_pod
            ScanMethod.Hydrostatic -> R.string.progress_scan_hydrostatic
            ScanMethod.Mri -> R.string.progress_scan_mri
            ScanMethod.Other -> R.string.progress_scan_other
        }

@get:StringRes
internal val PhotoRefusal.label: Int
    get() =
        when (this) {
            PhotoRefusal.TooDark -> R.string.progress_rejected_too_dark
            PhotoRefusal.Overexposed -> R.string.progress_rejected_overexposed
            PhotoRefusal.Blurry -> R.string.progress_rejected_blurry
            PhotoRefusal.LooseClothing -> R.string.progress_rejected_loose_clothing
            PhotoRefusal.TorsoObscured -> R.string.progress_rejected_torso_obscured
            PhotoRefusal.ExtremeAngle -> R.string.progress_rejected_extreme_angle
            PhotoRefusal.MultipleSubjects -> R.string.progress_rejected_multiple_subjects
            PhotoRefusal.NonAdultOrUncertain -> R.string.progress_rejected_non_adult_or_uncertain
            PhotoRefusal.NotBodyPhoto -> R.string.progress_rejected_not_body_photo
            PhotoRefusal.Other -> R.string.progress_rejected_other
        }

/** "18–21%": body fat is only ever shown as a range. */
internal fun Span.percentText(locale: Locale): String =
    "${decimals(whole.first.toDouble(), 0, locale)}–${decimals(whole.last.toDouble(), 0, locale)}%"

/** "76.6–83.4 kg", from kilograms. */
@Composable
internal fun StatsUnits.weightRange(kg: Span): String {
    val locale = appLocale()
    val range = "${decimals(weight(kg.low), 1, locale)}–${decimals(weight(kg.high), 1, locale)}"
    return stringResource(R.string.x_x_4, range, weightUnit())
}

/** The waist to height band as the numbers that bound it: a position, not a verdict. */
@Composable
internal fun waistBand(ratio: Double): String {
    val locale = appLocale()
    val half = decimals(HALF, 2, locale)
    return when {
        ratio < HALF -> stringResource(R.string.progress_whtr_under, half)
        ratio < HIGH -> "$half–${decimals(BELOW_HIGH, 2, locale)}"
        else -> stringResource(R.string.progress_whtr_over, decimals(HIGH, 2, locale))
    }
}

/** Always [digits] after the language's own mark. */
internal fun decimals(value: Double, digits: Int, locale: Locale): String =
    NumberFormat.getNumberInstance(locale)
        .apply {
            minimumFractionDigits = digits
            maximumFractionDigits = digits
        }
        .format(value)

private const val HALF = 0.5
private const val HIGH = 0.6
private const val BELOW_HIGH = 0.59
