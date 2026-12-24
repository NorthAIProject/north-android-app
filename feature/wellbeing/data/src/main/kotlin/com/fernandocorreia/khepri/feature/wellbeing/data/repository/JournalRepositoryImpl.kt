package com.fernandocorreia.khepri.feature.wellbeing.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.MindApi
import com.fernandocorreia.khepri.core.api.model.JournalDto
import com.fernandocorreia.khepri.core.api.model.JournalRequestDto
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Journal
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.JournalEntry
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.MoodTrend
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.JournalRepository
import javax.inject.Inject

/** iOS `JournalService`. */
internal class JournalRepositoryImpl @Inject constructor(private val api: MindApi) : JournalRepository {
    override suspend fun journal(): Outcome<Journal> = apiCall(map = { it.toJournal() }) { api.getJournal() }

    override suspend fun write(content: String, mood: Int?): Outcome<Unit> =
        apiCall(map = {}) { api.writeJournal(JournalRequestDto(content, mood)) }

    private fun JournalDto.toJournal() =
        Journal(
            propertyEntries.map { JournalEntry(it.id, it.content, it.mood, it.createdAt) },
            MoodTrend(trend.averageMood, trend.averageEnergy, trend.count),
        )
}
