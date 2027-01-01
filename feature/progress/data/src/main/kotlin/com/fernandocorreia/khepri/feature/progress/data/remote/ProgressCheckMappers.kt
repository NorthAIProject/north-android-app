package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.BodyFatResultDto
import com.fernandocorreia.khepri.core.api.model.BodyFatSetupDto
import com.fernandocorreia.khepri.core.api.model.ProgressAssistDto
import com.fernandocorreia.khepri.core.api.model.ProgressCheckDto
import com.fernandocorreia.khepri.core.api.model.ProgressCheckInputDto
import com.fernandocorreia.khepri.core.api.model.ProgressChecksDto
import com.fernandocorreia.khepri.core.api.model.ProgressComparisonDto
import com.fernandocorreia.khepri.core.api.model.ProgressScheduleDto
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckComparison
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPhoto
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.NewCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoRefusal
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingAnswer
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingSetup

private const val ASSISTED = "assisted"

internal fun ProgressChecksDto.toChecks() =
    ProgressChecks(checks.map { it.toCheck() }, schedule.toReminder(), comparison?.toComparison(), canCompare)

private fun ProgressCheckDto.toCheck() =
    ProgressCheck(
        id = id,
        measuredOn = measuredOn,
        values =
            measured(
                Measure.Weight to weightKg,
                Measure.Waist to waistCm,
                Measure.NarrowWaist to waistNarrowCm,
                Measure.Neck to neckCm,
                Measure.Hips to hipsCm,
                Measure.Chest to chestCm,
                Measure.Thigh to thighCm,
                Measure.Arm to armCm,
            ),
        weightCarried = weightCarried,
        assisted = source == ASSISTED,
        photos =
            photos
                .mapNotNull { photo ->
                    val pose = Pose.entries.firstOrNull { it.wire == photo.pose }
                    pose?.let { it to CheckPhoto(photo.url, photo.mediaId) }
                }
                .toMap(),
        profile = equationProfile.toProfile(),
        pose = poseState.toPoseState(),
        composition = composition?.toComposition(),
        reading = photoEstimate?.toReading(),
        // The server's own words, so a method or a model this build does not know breaks the trend too.
        basis = listOfNotNull(composition?.bodyFat?.source, photoEstimate?.model).joinToString(" ").ifEmpty { null },
    )

private fun measured(vararg values: Pair<Measure, Double?>): Map<Measure, Double> = buildMap {
    for ((measure, value) in values) if (value != null) put(measure, value)
}

private fun ProgressComparisonDto.toComparison() =
    CheckComparison(
        from = fromOn,
        to = toOn,
        summary = summary,
        clarity = confidence.toClarity(),
        limits = limits?.takeIf(String::isNotBlank),
        provider = providerLabel,
        stale = stale,
    )

internal fun ProgressScheduleDto.toReminder() =
    CheckReminder(Cadence.entries.firstOrNull { it.wire == cadence }, nextDueOn, due)

/** Photos are sent to nobody the person was not told of, so a reader without a name is none. */
internal fun ProgressAssistDto.toReader(): PhotoReader? =
    providerLabel?.takeIf { available && it.isNotBlank() }?.let { PhotoReader(it, ownProvider, bodyFat == true) }

/** An estimate is one to save with the check; without one the photos were refused, whatever the status is called. */
internal fun BodyFatResultDto.toAnswer(): ReadingAnswer =
    estimate?.let { ReadingAnswer.Read(it.id) }
        ?: ReadingAnswer.Refused(rejectionReasons.map { it.toRefusal() }.toSet(), retakeTips)

private fun String.toRefusal() = PhotoRefusal.entries.firstOrNull { it.wire == this } ?: PhotoRefusal.Other

/** Named one by one: no tape measurement may reach the model. */
internal fun ReadingSetup.toDto() = BodyFatSetupDto(heightCm, weightKg, profile?.wire, pose.wire)

/** Nothing on the form is filled in from a photo, so the list of such fields is always there, and always empty. */
internal fun NewCheck.toInput() =
    ProgressCheckInputDto(
        measuredOn = measuredOn,
        weightKg = values[Measure.Weight],
        waistCm = values[Measure.Waist],
        hipsCm = values[Measure.Hips],
        chestCm = values[Measure.Chest],
        thighCm = values[Measure.Thigh],
        armCm = values[Measure.Arm],
        neckCm = values[Measure.Neck],
        waistNarrowCm = values[Measure.NarrowWaist],
        heightCm = values[Measure.Height],
        equationProfile = profile?.wire,
        poseState = pose?.wire,
        estimatedFields = emptyList(),
        photoEstimateId = readingId,
    )
