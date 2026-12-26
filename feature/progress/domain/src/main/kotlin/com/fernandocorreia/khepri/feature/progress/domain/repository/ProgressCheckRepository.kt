package com.fernandocorreia.khepri.feature.progress.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoEstimate
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks

interface ProgressCheckRepository {
    suspend fun checks(): Outcome<ProgressChecks>

    /** Who would read photos; null when nobody can, which leaves the numbers to be typed. */
    suspend fun reader(): Outcome<PhotoReader?>

    suspend fun save(draft: CheckDraft, photos: Map<Pose, PickedFile>): Outcome<Unit>

    /** Reads waist, hips and chest off the photos. Nothing is stored. */
    suspend fun estimate(photos: Map<Pose, PickedFile>): Outcome<PhotoEstimate>

    /** Compares the first and latest checks with photos, in place of the last comparison. */
    suspend fun compare(): Outcome<Unit>

    /** Deletes a check and its photos; the answer is what is left. */
    suspend fun delete(id: String): Outcome<ProgressChecks>

    /** Null turns the reminder off. */
    suspend fun remind(cadence: Cadence?): Outcome<CheckReminder>
}
