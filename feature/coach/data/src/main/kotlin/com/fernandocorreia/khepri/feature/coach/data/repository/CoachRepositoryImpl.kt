package com.fernandocorreia.khepri.feature.coach.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.ConversationsApi
import com.fernandocorreia.khepri.core.api.model.DecisionRequestDto
import com.fernandocorreia.khepri.core.api.model.HelpfulRequestDto
import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.database.snapshot.Prune
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.feature.coach.data.local.CacheKeys
import com.fernandocorreia.khepri.feature.coach.data.remote.AttachmentBodies
import com.fernandocorreia.khepri.feature.coach.data.remote.CoachStreams
import com.fernandocorreia.khepri.feature.coach.data.remote.CoachUploadApi
import com.fernandocorreia.khepri.feature.coach.data.remote.replyRequest
import com.fernandocorreia.khepri.feature.coach.data.remote.toAttachment
import com.fernandocorreia.khepri.feature.coach.data.remote.toDetail
import com.fernandocorreia.khepri.feature.coach.data.remote.toMessage
import com.fernandocorreia.khepri.feature.coach.data.remote.toRequest
import com.fernandocorreia.khepri.feature.coach.data.remote.toSummary
import com.fernandocorreia.khepri.feature.coach.data.remote.uploadName
import com.fernandocorreia.khepri.feature.coach.data.remote.uploadType
import com.fernandocorreia.khepri.feature.coach.domain.model.Attachment
import com.fernandocorreia.khepri.feature.coach.domain.model.ChatMessage
import com.fernandocorreia.khepri.feature.coach.domain.model.CoachEvent
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationDetail
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationKind
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary
import com.fernandocorreia.khepri.feature.coach.domain.model.PickedFile
import com.fernandocorreia.khepri.feature.coach.domain.repository.CoachRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import okhttp3.MultipartBody

/**
 * iOS `CoachService`, with the list and each opened thread's newest page cache first on [AccountSnapshots] (iOS keeps
 * neither): a refresh outlives the screen, and one answered after a sign-out or an account switch writes nothing.
 */
internal class CoachRepositoryImpl
@Inject
constructor(
    private val conversationsApi: ConversationsApi,
    private val uploadApi: CoachUploadApi,
    private val streams: CoachStreams,
    private val bodies: AttachmentBodies,
    private val snapshots: AccountSnapshots,
    private val grace: BackgroundGrace,
) : CoachRepository {
    override val conversations: Flow<Cached<List<ConversationSummary>>?> = snapshots.observe(CacheKeys.CONVERSATIONS)

    override suspend fun refreshConversations(): Outcome<Unit> {
        // Filled by the fetch, read by the write after it: threads no longer listed leave the disk with the new list.
        val listed = mutableSetOf<String>()
        return snapshots.refresh(
            CacheKeys.CONVERSATIONS,
            fetch = {
                apiCall(map = { it.also { dto -> listed += CacheKeys.threadKeys(dto) } }) {
                    conversationsApi.listConversations()
                }
            },
            prune = Prune(CacheKeys.THREAD_PREFIX, keep = listed),
        )
    }

    override fun thread(id: String): Flow<Cached<ConversationDetail>?> = snapshots.observe(CacheKeys.thread(id))

    override suspend fun start(kind: ConversationKind): Outcome<ConversationSummary> =
        apiCall(map = { it.toSummary() }) { conversationsApi.startConversation(kind.toRequest()) }

    override suspend fun conversation(id: String, before: String?): Outcome<ConversationDetail> =
        if (before != null) apiCall(map = { it.toDetail() }) { conversationsApi.getConversation(id, before) }
        else newestPage(id)

    /** Fetches and stores the newest page; the page reaches the caller even when the disk refuses it. */
    private suspend fun newestPage(id: String): Outcome<ConversationDetail> {
        var fetched: ConversationDetail? = null
        val stored =
            snapshots.refresh(
                CacheKeys.thread(id),
                fetch = {
                    apiCall(map = { it.also { dto -> fetched = dto.toDetail() } }) {
                        conversationsApi.getConversation(id)
                    }
                },
            )
        val detail = fetched
        return when {
            detail == null -> stored as? Outcome.Err ?: Outcome.Err(AppError.InvalidResponse)
            stored is Outcome.Err && stored.error != AppError.Storage -> stored
            else -> Outcome.Ok(detail)
        }
    }

    override suspend fun delete(id: String): Outcome<Unit> = apiCallUnit {
        conversationsApi.deleteConversation(id)
    }
        .also { if (it is Outcome.Ok) refreshConversations() }

    // Each long call holds a grace, so looking away does not freeze the process under it (iOS BackgroundActivity).
    override fun reply(id: String, text: String, mediaId: String?): Flow<CoachEvent> = flow {
        grace.run("Coach reply") { emitAll(streams.reply(id, replyRequest(text, mediaId))) }
    }

    override fun resume(id: String): Flow<CoachEvent> = flow {
        grace.run("Coach reply") { emitAll(streams.resume(id)) }
    }

    override suspend fun decide(id: String, messageId: String, approve: Boolean): Outcome<Unit> =
        grace.run("Coach approval") {
            apiCallUnit { conversationsApi.decideToolCalls(id, messageId, DecisionRequestDto(approve = approve)) }
        }

    override suspend fun rate(id: String, messageId: String, helpful: Boolean?): Outcome<ChatMessage> =
        apiCall(map = { it.toMessage() }) {
            conversationsApi.rateMessage(id, messageId, HelpfulRequestDto(helpful = helpful))
        }

    override suspend fun upload(id: String, file: PickedFile): Outcome<Attachment> {
        val type = uploadType(file.name, file.mimeType)
        val part = MultipartBody.Part.createFormData(FILE_FIELD, uploadName(file.name, type), bodies.body(file, type))
        return grace.run("Chat attachment") { apiCall(map = { it.toAttachment() }) { uploadApi.upload(id, part) } }
    }

    private companion object {
        const val FILE_FIELD = "file"
    }
}
