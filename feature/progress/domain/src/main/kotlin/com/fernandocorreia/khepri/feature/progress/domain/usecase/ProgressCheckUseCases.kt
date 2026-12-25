package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.GraceNames
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoEstimate
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.repository.ProgressCheckRepository
import javax.inject.Inject

class LoadProgressChecks @Inject constructor(private val repository: ProgressCheckRepository) {
    suspend operator fun invoke(): Outcome<ProgressChecks> = repository.checks()
}

class LoadPhotoReader @Inject constructor(private val repository: ProgressCheckRepository) {
    suspend operator fun invoke(): Outcome<PhotoReader?> = repository.reader()
}

/**
 * Saves a check with its photos, whose files are let go once it is in. A weight given for today becomes the current
 * one, which other screens show.
 */
class SaveProgressCheck
@Inject
constructor(
    private val repository: ProgressCheckRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
    private val grace: BackgroundGrace,
    private val files: CheckPhotoFiles,
) {
    suspend operator fun invoke(draft: CheckDraft, photos: Map<Pose, PickedFile>): Outcome<Unit> = writes.run {
        grace
            .run(GraceNames.PROGRESS_CHECK) { repository.save(draft, photos) }
            .also {
                if (it is Outcome.Ok) {
                    files.letGo(photos.values)
                    bus.changed(DataScope.Profile)
                }
            }
    }
}

/** Reads the photos of a form. Nothing is stored, so closing the form cancels it. */
class EstimateFromPhotos
@Inject
constructor(private val repository: ProgressCheckRepository, private val grace: BackgroundGrace) {
    suspend operator fun invoke(photos: Map<Pose, PickedFile>): Outcome<PhotoEstimate> =
        grace.run(GraceNames.PROGRESS_CHECK) { repository.estimate(photos) }
}

/** Has the first and latest photos compared. Only the screen that asks shows the answer, and it reads it again. */
class CompareProgressChecks
@Inject
constructor(
    private val repository: ProgressCheckRepository,
    private val writes: AccountWrites,
    private val grace: BackgroundGrace,
) {
    suspend operator fun invoke(): Outcome<Unit> = writes.run {
        grace.run(GraceNames.PROGRESS_CHECK) { repository.compare() }
    }
}

class DeleteProgressCheck
@Inject
constructor(
    private val repository: ProgressCheckRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(id: String): Outcome<ProgressChecks> = writes.run {
        repository.delete(id).also { if (it is Outcome.Ok) bus.changed(DataScope.Profile) }
    }
}

/** Sets how often a check is asked for; no other screen shows it. */
class SetCheckReminder
@Inject
constructor(private val repository: ProgressCheckRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(cadence: Cadence?): Outcome<CheckReminder> = writes.run { repository.remind(cadence) }
}
