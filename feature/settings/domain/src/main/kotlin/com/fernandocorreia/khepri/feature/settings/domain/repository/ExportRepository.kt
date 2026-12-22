package com.fernandocorreia.khepri.feature.settings.domain.repository

import com.fernandocorreia.khepri.core.model.Outcome

interface ExportRepository {
    /**
     * Writes everything in the account, as a zip, to the document at [destination] (a content URI the person picked).
     * Unless it ends well a document made for it is deleted, so half an archive is never left behind. One that already
     * held something is left as it was, unless the archive had begun to replace it.
     */
    suspend fun export(destination: String): Outcome<Unit>
}
