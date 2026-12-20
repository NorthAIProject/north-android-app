package com.fernandocorreia.khepri.core.testing

import com.fernandocorreia.khepri.core.common.review.ReviewRecord
import com.fernandocorreia.khepri.core.common.review.ReviewStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** A [ReviewStore] in memory; [stored] is the record as written. */
public class FakeReviewStore(initial: ReviewRecord = ReviewRecord()) : ReviewStore {
    public val stored: MutableStateFlow<ReviewRecord> = MutableStateFlow(initial)
    override val record: Flow<ReviewRecord> = stored

    override suspend fun update(change: (ReviewRecord) -> ReviewRecord): ReviewRecord {
        stored.value = change(stored.value)
        return stored.value
    }
}
