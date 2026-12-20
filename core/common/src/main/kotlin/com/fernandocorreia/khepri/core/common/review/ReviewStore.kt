package com.fernandocorreia.khepri.core.common.review

import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** What [ReviewPrompter] keeps on this device. It outlives every account, as iOS `UserDefaults`. */
public data class ReviewRecord(
    val enabled: Boolean = true,
    val firstSeenAt: Instant? = null,
    val successCount: Int = 0,
    val lastCountedDay: LocalDate? = null,
    val lastPromptAt: Instant? = null,
    val milestones: Set<String> = emptySet(),
)

/** The device's [ReviewRecord]. Never throws. */
public interface ReviewStore {
    /** The stored record; a file that cannot be read reads as switched off, so nothing asks. */
    public val record: Flow<ReviewRecord>

    /** Applies [change] atomically and returns what was stored, or null when the file cannot be written. */
    public suspend fun update(change: (ReviewRecord) -> ReviewRecord): ReviewRecord?
}
