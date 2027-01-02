package com.fernandocorreia.khepri.feature.wellbeing.data.repository

import com.fernandocorreia.khepri.core.common.KnowledgeNotes
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.wellbeing.domain.usecase.AddNote
import javax.inject.Inject

/** The same write as Knowledge's own form, so an open library reloads. */
internal class KnowledgeNotesImpl @Inject constructor(private val addNote: AddNote) : KnowledgeNotes {
    override suspend fun add(title: String, body: String): Outcome<Unit> = addNote(title, body)
}
