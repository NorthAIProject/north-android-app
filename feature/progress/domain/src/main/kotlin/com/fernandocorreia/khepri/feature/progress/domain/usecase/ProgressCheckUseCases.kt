package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.GraceNames
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.NewCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingAnswer
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingSetup
import com.fernandocorreia.khepri.feature.progress.domain.photo.CopySize
import com.fernandocorreia.khepri.feature.progress.domain.photo.MaskedPhoto
import com.fernandocorreia.khepri.feature.progress.domain.photo.PhotoCopies
import com.fernandocorreia.khepri.feature.progress.domain.photo.PhotoCopy
import com.fernandocorreia.khepri.feature.progress.domain.repository.CheckPersonRepository
import com.fernandocorreia.khepri.feature.progress.domain.repository.ProgressCheckRepository
import javax.inject.Inject

class LoadProgressChecks @Inject constructor(private val repository: ProgressCheckRepository) {
    suspend operator fun invoke(): Outcome<ProgressChecks> = repository.checks()

    /** As far back as the server goes, for trends and to find one check. */
    suspend fun all(): Outcome<ProgressChecks> = repository.checks(MOST)

    private companion object {
        const val MOST = 52
    }
}

class LoadPhotoReader @Inject constructor(private val repository: ProgressCheckRepository) {
    suspend operator fun invoke(): Outcome<PhotoReader?> = repository.reader()
}

class LoadCheckPerson @Inject constructor(private val repository: CheckPersonRepository) {
    suspend operator fun invoke(): Outcome<CheckPerson> = repository.person()
}

/**
 * Saves a check with the photos to keep, their faces hidden, and then lets every [chosen] file go, kept or not. A
 * weight given for today becomes the current one, which other screens show. The answer is the check's id.
 */
class SaveProgressCheck
@Inject
constructor(
    private val repository: ProgressCheckRepository,
    private val copies: PhotoCopies,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
    private val grace: BackgroundGrace,
    private val files: CheckPhotoFiles,
) {
    suspend operator fun invoke(
        check: NewCheck,
        keep: Map<Pose, MaskedPhoto>,
        chosen: Collection<PickedFile>,
    ): Outcome<String> = writes.run {
        grace
            .run(GraceNames.PROGRESS_CHECK) {
                copies.of(keep, CopySize.Keep) { repository.save(check, it) }
            }
            .also {
                if (it is Outcome.Ok) {
                    files.letGo(chosen)
                    bus.changed(DataScope.Profile)
                }
            }
    }
}

/** Has photos read for a body fat range, their faces hidden. Nothing is stored, so closing the form cancels it. */
class ReadBodyFat
@Inject
constructor(
    private val repository: ProgressCheckRepository,
    private val copies: PhotoCopies,
    private val grace: BackgroundGrace,
) {
    suspend operator fun invoke(setup: ReadingSetup, photos: Map<Pose, MaskedPhoto>): Outcome<ReadingAnswer> =
        grace.run(GraceNames.PROGRESS_CHECK) {
            copies.of(photos, CopySize.Read) { repository.read(setup, it) }
        }
}

/** All the copies or none: a photo that cannot be read any more is never left out without a word. */
private suspend fun <T> PhotoCopies.of(
    photos: Map<Pose, MaskedPhoto>,
    size: CopySize,
    send: suspend (Map<Pose, PhotoCopy>) -> Outcome<T>,
): Outcome<T> {
    val made = photos.mapValues { (_, photo) -> copy(photo, size) }
    val ready = made.mapNotNull { (pose, copy) -> copy?.let { pose to it } }.toMap()
    return if (ready.size == photos.size) send(ready) else Outcome.Err(AppError.InvalidResponse)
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

/** Every kept photo, also those of checks too old for the page. A screen showing one reads its checks again. */
class DeleteCheckPhotos
@Inject
constructor(
    private val repository: ProgressCheckRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(): Outcome<ProgressChecks> = writes.run {
        repository.deletePhotos().also { if (it is Outcome.Ok) bus.changed(DataScope.Profile) }
    }
}

/** Sets how often a check is asked for; no other screen shows it. */
class SetCheckReminder
@Inject
constructor(private val repository: ProgressCheckRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(cadence: Cadence?): Outcome<CheckReminder> = writes.run { repository.remind(cadence) }
}
