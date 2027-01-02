package com.fernandocorreia.khepri.feature.progress.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.Cadence
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckReminder
import com.fernandocorreia.khepri.feature.progress.domain.model.NewCheck
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.Pose
import com.fernandocorreia.khepri.feature.progress.domain.model.ProgressChecks
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingAnswer
import com.fernandocorreia.khepri.feature.progress.domain.model.ReadingSetup
import com.fernandocorreia.khepri.feature.progress.domain.photo.PhotoCopy

interface ProgressCheckRepository {
    /** The newest checks: [most] of them, or as many as the server thinks enough. */
    suspend fun checks(most: Int? = null): Outcome<ProgressChecks>

    /** Who would read photos; null when nobody can. */
    suspend fun reader(): Outcome<PhotoReader?>

    /** Saves a check with the photos to keep; the answer is its id. */
    suspend fun save(check: NewCheck, photos: Map<Pose, PhotoCopy>): Outcome<String>

    /** Has the photos read for a body fat range. The photos are not stored. */
    suspend fun read(setup: ReadingSetup, photos: Map<Pose, PhotoCopy>): Outcome<ReadingAnswer>

    /** Compares the first and latest checks with photos, in place of the last comparison. */
    suspend fun compare(): Outcome<Unit>

    /** Deletes a check and its photos; the answer is what is left. */
    suspend fun delete(id: String): Outcome<ProgressChecks>

    /** Deletes every kept photo and what was written about them. The numbers stay. */
    suspend fun deletePhotos(): Outcome<ProgressChecks>

    /** Null turns the reminder off. */
    suspend fun remind(cadence: Cadence?): Outcome<CheckReminder>
}
