package com.fernandocorreia.khepri.feature.coach.data.local

import com.fernandocorreia.khepri.core.api.model.ConversationDetailDto
import com.fernandocorreia.khepri.core.api.model.ConversationListDto
import com.fernandocorreia.khepri.core.database.snapshot.Snapshot
import com.fernandocorreia.khepri.feature.coach.data.remote.toConversations
import com.fernandocorreia.khepri.feature.coach.data.remote.toDetail
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationDetail
import com.fernandocorreia.khepri.feature.coach.domain.model.ConversationSummary

/** The coach's snapshots: the list, and the newest page of each opened thread still in it. */
internal object CacheKeys {
    const val THREAD_PREFIX = "coach.thread:"

    val CONVERSATIONS: Snapshot<ConversationListDto, List<ConversationSummary>> =
        Snapshot("coach.conversations", ConversationListDto.serializer(), ConversationListDto::toConversations)

    fun thread(id: String): Snapshot<ConversationDetailDto, ConversationDetail> =
        Snapshot(THREAD_PREFIX + id, ConversationDetailDto.serializer(), ConversationDetailDto::toDetail)

    /** The thread keys of every conversation in [list]: the ones a list refresh keeps on disk. */
    fun threadKeys(list: ConversationListDto): Set<String> =
        list.conversations.mapTo(mutableSetOf()) { thread(it.id).key }
}
