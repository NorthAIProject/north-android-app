package com.fernandocorreia.khepri.feature.coach.domain.usecase

import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationDetail
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary
import com.fernandocorreia.khepri.feature.coach.domain.model.ExerciseSummary
import com.fernandocorreia.khepri.feature.coach.domain.model.PickedFile
import com.fernandocorreia.khepri.feature.coach.domain.repository.CoachRepository
import com.fernandocorreia.khepri.feature.coach.domain.repository.ExerciseCatalog
import com.fernandocorreia.khepri.feature.coach.domain.repository.PickedFiles
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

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
    suspend operator fun invoke(slug: String): Outcome<ExerciseSummary> = catalog.exercise(slug)
}

/** What the person picked, read off the main thread; null when it cannot be read. */
class ReadPickedFile @Inject constructor(private val files: PickedFiles) {
    suspend operator fun invoke(uri: String, photo: Boolean): PickedFile? = files.read(uri, photo)

    /** Lets go of a file read but not uploaded (removed meanwhile, or too large): a prepared photo leaves the cache. */
    suspend fun release(file: PickedFile) {
        files.release(file)
    }
}
