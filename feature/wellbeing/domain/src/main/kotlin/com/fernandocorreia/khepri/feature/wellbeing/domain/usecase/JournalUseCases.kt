package com.fernandocorreia.khepri.feature.wellbeing.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Journal
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.JournalRepository
import javax.inject.Inject

class LoadJournal @Inject constructor(private val repository: JournalRepository) {
    suspend operator fun invoke(): Outcome<Journal> = repository.journal()
}

class WriteJournalEntry
@Inject
constructor(private val repository: JournalRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(content: String, mood: Int?): Outcome<Unit> = writes.run {
        repository.write(content.trim(), mood)
    }
}
