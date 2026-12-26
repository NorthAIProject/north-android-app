package com.fernandocorreia.khepri.feature.progress.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.Goal
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalChange
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDetail
import com.fernandocorreia.khepri.feature.progress.domain.model.GoalDraft

/** The account's goals, live: the coach and the web change them too. */
interface GoalRepository {
    suspend fun goals(): Outcome<List<Goal>>

    suspend fun goal(id: String): Outcome<GoalDetail>

    suspend fun create(draft: GoalDraft): Outcome<Unit>

    suspend fun update(id: String, draft: GoalDraft): Outcome<Unit>

    /** Only the change itself: most of them answer with less than the whole goal. */
    suspend fun change(id: String, change: GoalChange): Outcome<Unit>

    suspend fun delete(id: String): Outcome<Unit>
}
