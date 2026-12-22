package com.fernandocorreia.khepri.feature.settings.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome

interface ExportRepository {
    /**
     * Writes everything in the account, as a zip, to the document at [destination] (a content URI the person picked).
     * Unless it ends well the document is deleted, so half an archive is never left behind.
     */
    suspend fun export(destination: String): Outcome<Unit>
}
