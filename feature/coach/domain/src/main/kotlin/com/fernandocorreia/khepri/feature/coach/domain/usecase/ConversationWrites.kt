package com.fernandocorreia.khepri.feature.coach.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.coach.domain.model.Attachment
import com.fernandocorreia.khepri.feature.coach.domain.model.ChatMessage
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary
import com.fernandocorreia.khepri.feature.coach.domain.model.PickedFile
import com.fernandocorreia.khepri.feature.coach.domain.model.ReplyRecovery
import com.fernandocorreia.khepri.feature.coach.domain.repository.CoachRepository
import com.fernandocorreia.khepri.feature.coach.domain.repository.PickedFiles
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

class StartConversation
@Inject
constructor(private val repository: CoachRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(kind: ConversationKind): Outcome<ConversationSummary> = writes.run {
        repository.start(kind)
    }
}

class DeleteConversation
@Inject
constructor(private val repository: CoachRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(id: String): Outcome<Unit> = writes.run { repository.delete(id) }
}

/**
 * Allow or Not Now on a turn that stopped to ask. An approved call may have changed anything (a plan, a meal, a log),
 * so every screen reloads, as iOS `dataChanged()`: also when the answer was cut or is a 409, since the tools may be
 * running on the server all the same.
 */
class DecideApproval
@Inject
constructor(
    private val repository: CoachRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(id: String, messageId: String, approve: Boolean): Outcome<Unit> = writes.run {
        repository.decide(id, messageId, approve).also { if (approve && it.mayHaveRun()) bus.changedEverything() }
    }
}

class RateMessage @Inject constructor(private val repository: CoachRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(id: String, messageId: String, helpful: Boolean?): Outcome<ChatMessage> = writes.run {
        repository.rate(id, messageId, helpful)
    }
}

/** Uploads [PickedFile] for the next message; a photo prepared for it is deleted once the upload ends. */
class UploadAttachment
@Inject
constructor(
    private val repository: CoachRepository,
    private val files: PickedFiles,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(id: String, file: PickedFile): Outcome<Attachment> = writes.run {
        try {
            repository.upload(id, file)
        } finally {
            withContext(NonCancellable) { files.release(file) }
        }
    }
}

private fun Outcome<Unit>.mayHaveRun(): Boolean =
    this is Outcome.Ok ||
        (this is Outcome.Err &&
            (error is AppError.Conflict || ReplyRecovery.isInterruption(error, stoppedByPerson = false)))

internal fun DataChangeBus.changedEverything() = DataScope.entries.forEach(::changed)
