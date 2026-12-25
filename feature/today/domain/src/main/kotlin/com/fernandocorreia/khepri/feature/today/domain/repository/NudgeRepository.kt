package com.fernandocorreia.khepri.feature.today.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.today.domain.model.Nudge
import com.fernandocorreia.khepri.feature.today.domain.model.Nudges

/** The bell (iOS `NudgesService`). One dismissed elsewhere answers `NotFound`. */
interface NudgeRepository {
    suspend fun nudges(): Outcome<Nudges>

    /** Follows it from the bell: marks it read and answers where it leads. */
    suspend fun open(id: String): Outcome<Nudge>

    /** Marks it read without following it. */
    suspend fun read(id: String): Outcome<Unit>

    suspend fun dismiss(id: String): Outcome<Unit>
}
