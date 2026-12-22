package com.fernandocorreia.khepri.feature.planimport.domain.usecase

import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.GraceNames
import com.fernandocorreia.khepri.core.common.PhotoCaptures
import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.feature.planimport.domain.model.MAX_PLAN_BYTES
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanReading
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanSource
import com.fernandocorreia.khepri.feature.planimport.domain.repository.PlanImportRepository
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Reads the plans out of what the person picked. Nothing is stored; what the phone prepared for the upload is deleted
 * however it ends.
 */
class ReadPlan
@Inject
constructor(
    private val files: PickedFiles,
    private val captures: PhotoCaptures,
    private val repository: PlanImportRepository,
    private val grace: BackgroundGrace,
) {
    suspend operator fun invoke(source: PlanSource, expecting: PlanKind): PlanReading =
        try {
            grace.run(GraceNames.PLAN_READ) { read(source, expecting) }
        } finally {
            if (source.kind == PlanSource.Kind.Capture) withContext(NonCancellable) { captures.discard(source.uri) }
        }

    private suspend fun read(source: PlanSource, expecting: PlanKind): PlanReading {
        val photo = source.kind != PlanSource.Kind.File
        val file = files.read(source.uri, photo) ?: return PlanReading.Unreadable(photo)
        return try {
            if (file.size > MAX_PLAN_BYTES) PlanReading.TooLarge
            else
                when (val parsed = repository.parse(file, expecting)) {
                    is Outcome.Ok -> PlanReading.Found(parsed.value)
                    is Outcome.Err -> PlanReading.Failed(parsed.error)
                }
        } finally {
            withContext(NonCancellable) { files.release(file) }
        }
    }
}
