package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.BodyCompositionDto
import com.fernandocorreia.khepri.core.api.model.BodyFatRangeDto
import com.fernandocorreia.khepri.core.api.model.BodyScansDto
import com.fernandocorreia.khepri.core.api.model.CalculatorDto
import com.fernandocorreia.khepri.core.api.model.PhotoEstimateDto
import com.fernandocorreia.khepri.core.api.model.ValueRangeDto
import com.fernandocorreia.khepri.feature.progress.domain.model.AgeGate
import com.fernandocorreia.khepri.feature.progress.domain.model.BmiBand
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyComposition
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyFat
import com.fernandocorreia.khepri.feature.progress.domain.model.BodyScan
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.FatConfidence
import com.fernandocorreia.khepri.feature.progress.domain.model.FatSource
import com.fernandocorreia.khepri.feature.progress.domain.model.Lighting
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReading
import com.fernandocorreia.khepri.feature.progress.domain.model.PoseState
import com.fernandocorreia.khepri.feature.progress.domain.model.ScanMethod
import com.fernandocorreia.khepri.feature.progress.domain.model.Span

private const val ADULT = 18

/** The server's words are open: one this build does not know is null, and the page then says nothing about it. */
internal fun BodyCompositionDto.toComposition() =
    BodyComposition(
        bmi = bmi,
        bmiBand = BmiBand.entries.named(bmiBand),
        waistToHeight = waistToHeight,
        tapePct = tapePct,
        bodyFat = bodyFat?.toBodyFat(),
        leanKg = leanKg?.toSpan(),
        ffmi = ffmi?.toSpan(),
        targetPct = targetPct?.toSpan(),
        ageGate = unavailable.toAgeGate(),
    )

private fun BodyFatRangeDto.toBodyFat() =
    BodyFat(
        Span(low, high),
        FatSource.entries.named(source),
        FatConfidence.entries.named(confidence),
        when (agreement) {
            "agrees" -> true
            "differs" -> false
            else -> null
        },
    )

private fun ValueRangeDto.toSpan() = Span(low, high)

internal fun PhotoEstimateDto.toReading() =
    PhotoReading(
        id = id,
        range = Span(low, high),
        lighting = Lighting.entries.named(lighting),
        cues = visualCues,
        doubts = uncertaintyFactors,
        provider = providerLabel,
    )

internal fun BodyScansDto.toScans(): List<BodyScan> = scans.map {
    BodyScan(it.id, it.scannedOn, ScanMethod.entries.named(it.method) ?: ScanMethod.Other, it.bodyFatPct)
}

/** Nothing on file means no date of birth either, so there is no body fat to work out. */
internal fun CalculatorDto.toCheckPerson(): CheckPerson {
    val body = biometrics ?: return CheckPerson(ageGate = AgeGate.BirthDate)
    return CheckPerson(
        weightKg = body.weightKg.takeIf { it > 0 },
        heightCm = body.heightCm.takeIf { it > 0 },
        profile = body.sex.toProfile(),
        ageGate = AgeGate.Under18.takeIf { body.ageYears < ADULT },
    )
}

internal fun String?.toProfile(): EquationProfile? = EquationProfile.entries.named(this)

internal fun String?.toPoseState(): PoseState? = PoseState.entries.named(this)

private fun String?.toAgeGate(): AgeGate? =
    when (this) {
        "birth_date" -> AgeGate.BirthDate
        "under_18" -> AgeGate.Under18
        else -> null
    }

private fun <T : Enum<T>> List<T>.named(word: String?): T? = firstOrNull { it.wire == word }

/** The server's word for a value: `ModerateHigh` is `moderate_high`. */
internal val Enum<*>.wire: String
    get() = name.replace(WORD_START, "_$0").lowercase()

private val WORD_START = Regex("(?<=.)[A-Z]")
