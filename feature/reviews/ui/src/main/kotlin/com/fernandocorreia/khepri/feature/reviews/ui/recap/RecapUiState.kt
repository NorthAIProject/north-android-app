package com.fernandocorreia.khepri.feature.reviews.ui.recap

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.core.ui.PageState
import com.fernandocorreia.khepri.feature.reviews.domain.model.Recap
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapRange
import java.time.ZoneId
import java.time.ZoneOffset

/** What became of the post of each range, and the ranges whose post friends will not see until the person answers. */
data class RecapUiState(
    val range: RecapRange = RecapRange.Week,
    val page: PageState<Recap> = PageState(),
    val posts: Map<RecapRange, RecapPost> = emptyMap(),
    val asking: Set<RecapRange> = emptySet(),
    val zone: ZoneId = ZoneOffset.UTC,
) {
    val recap: Recap?
        get() = (page.content as? Loadable.Content)?.value

    val post: RecapPost
        get() = posts[range] ?: RecapPost.None

    /** One post at a time, whichever range it is of. */
    val isPosting: Boolean
        get() = RecapPost.Running in posts.values

    /** The person is asked to share training, which friends need to see the post. */
    val isAsking: Boolean
        get() = range in asking
}

/** The recap's way to the friends feed. */
sealed interface RecapPost {
    data object None : RecapPost

    data object Running : RecapPost

    data object Posted : RecapPost

    /** Posted, and nobody else sees it: training is not shared. */
    data object Hidden : RecapPost

    data class Failed(val error: AppError) : RecapPost
}

sealed interface RecapEvent {
    data class Pick(val range: RecapRange) : RecapEvent

    /** Out of the app, with its [picture] when one could be drawn. */
    class Share(val picture: ByteArray?) : RecapEvent

    data object Post : RecapEvent

    data object ShareTrainingAndPost : RecapEvent

    data object NotNow : RecapEvent

    data object Retry : RecapEvent

    data object Done : RecapEvent
}

/** The system share sheet, for the picture at [uri] and the recap in words, or the words alone. */
data class ShareRecap(val uri: String?)
