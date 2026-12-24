package com.fernandocorreia.khepri.feature.wellbeing.data.repository

import com.fernandocorreia.khepri.core.api.endpoint.KnowledgeApi
import com.fernandocorreia.khepri.core.api.model.KnowledgeNoteRequestDto
import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.network.apiCall
import com.fernandocorreia.khepri.core.network.apiCallUnit
import com.fernandocorreia.khepri.core.network.multipart.PickedFileBodies
import com.fernandocorreia.khepri.core.network.multipart.part
import com.fernandocorreia.khepri.feature.wellbeing.data.remote.KnowledgeUploadApi
import com.fernandocorreia.khepri.feature.wellbeing.data.remote.toHit
import com.fernandocorreia.khepri.feature.wellbeing.data.remote.toLibrary
import com.fernandocorreia.khepri.feature.wellbeing.data.remote.toText
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentText
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Library
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.SearchHit
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.KnowledgeRepository
import javax.inject.Inject

/** iOS `KnowledgeService`. An upload finishes though the person looks away, as on iOS. */
internal class KnowledgeRepositoryImpl
@Inject
constructor(
    private val api: KnowledgeApi,
    private val uploads: KnowledgeUploadApi,
    private val bodies: PickedFileBodies,
    private val grace: BackgroundGrace,
) : KnowledgeRepository {
    override suspend fun library(): Outcome<Library> = apiCall(map = { it.toLibrary() }) { api.listKnowledge() }

    override suspend fun search(query: String): Outcome<List<SearchHit>> =
        apiCall(map = { results -> results.hits.map { it.toHit() } }) { api.searchKnowledge(query, limit = HITS) }

    override suspend fun document(id: String): Outcome<DocumentText> =
        apiCall(map = { it.toText() }) { api.getKnowledgeDocument(id) }

    override suspend fun addNote(title: String, body: String): Outcome<Unit> =
        apiCall(map = {}) { api.createKnowledgeNote(KnowledgeNoteRequestDto(title, body)) }

    override suspend fun upload(file: PickedFile): Outcome<Unit> {
        val part = bodies.part(FILE_FIELD, file)
        return grace.run("Knowledge upload") { apiCall(map = {}) { uploads.upload(part) } }
    }

    override suspend fun delete(id: String): Outcome<Unit> = apiCallUnit { api.deleteKnowledgeDocument(id) }

    override suspend fun readAgain(id: String): Outcome<Unit> = apiCallUnit { api.reindexKnowledgeDocument(id) }

    override suspend fun readAllAgain(): Outcome<Unit> = apiCallUnit { api.reindexKnowledge() }

    private companion object {
        const val FILE_FIELD = "file"
        const val HITS = 20
    }
}
