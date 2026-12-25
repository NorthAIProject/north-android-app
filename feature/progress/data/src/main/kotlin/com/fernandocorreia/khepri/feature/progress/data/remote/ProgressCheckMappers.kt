package com.fernandocorreia.khepri.feature.progress.data.remote

import com.fernandocorreia.khepri.core.api.model.ProgressAssistDto
import com.fernandocorreia.khepri.core.api.model.ProgressCheckDto
import com.fernandocorreia.khepri.core.api.model.ProgressCheckInputDto
import com.fernandocorreia.khepri.core.api.model.ProgressChecksDto
import com.fernandocorreia.khepri.core.api.model.ProgressComparisonDto
import com.fernandocorreia.khepri.core.api.model.ProgressEstimateDto
import com.fernandocorreia.khepri.core.api.model.ProgressScheduleDto
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckComparison
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPhoto
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoEstimate
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks

private const val ASSISTED = "assisted"
private const val MANUAL = "manual"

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
    providerLabel?.takeIf { available }?.let { PhotoReader(it, ownProvider) }

internal fun ProgressEstimateDto.toEstimate() =
    PhotoEstimate(
        measured(Measure.Waist to waistCm, Measure.Hips to hipsCm, Measure.Chest to chestCm),
        confidence.toClarity(),
        notes,
    )

internal fun CheckDraft.toInput() =
    ProgressCheckInputDto(
        measuredOn = measuredOn,
        weightKg = number(Measure.Weight),
        waistCm = number(Measure.Waist),
        hipsCm = number(Measure.Hips),
        chestCm = number(Measure.Chest),
        thighCm = number(Measure.Thigh),
        armCm = number(Measure.Arm),
        source = if (assist == null) MANUAL else ASSISTED,
        assistConfidence = assist?.clarity?.name?.lowercase(),
        assistNotes = assist?.notes,
    )

internal val Pose.wire: String
    get() = name.lowercase()

internal val Cadence.wire: String
    get() = name.lowercase()
