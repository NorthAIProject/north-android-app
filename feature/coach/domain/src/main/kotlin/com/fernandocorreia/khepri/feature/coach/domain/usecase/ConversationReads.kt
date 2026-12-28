package com.fernandocorreia.khepri.feature.coach.domain.usecase

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.common.ExerciseCatalog
import com.fernandocorreia.khepri.core.common.PhotoCaptures
import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.model.ExerciseDetail
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationDetail
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary
import com.fernandocorreia.khepri.feature.coach.domain.repository.CoachRepository
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class ObserveConversations @Inject constructor(private val repository: CoachRepository) {
    operator fun invoke(): Flow<Cached<List<ConversationSummary>>?> = repository.conversations
}

class RefreshConversations @Inject constructor(private val repository: CoachRepository) {
    suspend operator fun invoke(): Outcome<Unit> = repository.refreshConversations()
}

class ObserveThread @Inject constructor(private val repository: CoachRepository) {
    operator fun invoke(id: String): Flow<Cached<ConversationDetail>?> = repository.thread(id)
}

/** The newest page when [before] is null (it is stored), else the page before that cursor. */
class LoadConversation @Inject constructor(private val repository: CoachRepository) {
    suspend operator fun invoke(id: String, before: String? = null): Outcome<ConversationDetail> =
        repository.conversation(id, before)
}

/** An exercise a reply names, for its card. */
class LookUpExercise @Inject constructor(private val catalog: ExerciseCatalog) {
    suspend operator fun invoke(slug: String): Outcome<ExerciseDetail> = catalog.exercise(slug)
}

/** Gives the camera app somewhere to write a photo for the coach, which [ReadPickedFile] deletes once read. */
class TakeCoachPhoto @Inject constructor(private val captures: PhotoCaptures) {
    /** Null when the phone has no room for one. */
    suspend fun start(): String? = captures.create()

    /** No photo was taken after all. */
    suspend fun giveUp(uri: String) = captures.discard(uri)
}

/** What the person picked or photographed, read off the main thread; null when it cannot be read. */
class ReadPickedFile @Inject constructor(private val files: PickedFiles, private val captures: PhotoCaptures) {
    suspend operator fun invoke(uri: String, photo: Boolean): PickedFile? =
        try {
            files.read(uri, photo)
        } finally {
            // Only a capture is deleted; a file the person picked is not one.
            withContext(NonCancellable) { captures.discard(uri) }
        }

    /** Lets go of a file read but not uploaded (removed meanwhile, or too large): a prepared photo leaves the cache. */
    suspend fun release(file: PickedFile) {
        files.release(file)
    }
}
