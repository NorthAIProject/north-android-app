package com.fernandocorreia.khepri.feature.wellbeing.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentText
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Library
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.MAX_DOCUMENT_BYTES
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.SearchHit
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.KnowledgeRepository
import javax.inject.Inject

class LoadLibrary @Inject constructor(private val repository: KnowledgeRepository) {
    suspend operator fun invoke(): Outcome<Library> = repository.library()
}

class SearchLibrary @Inject constructor(private val repository: KnowledgeRepository) {
    suspend operator fun invoke(query: String): Outcome<List<SearchHit>> = repository.search(query)
}

class LoadDocument @Inject constructor(private val repository: KnowledgeRepository) {
    suspend operator fun invoke(id: String): Outcome<DocumentText> = repository.document(id)
}

class AddNote @Inject constructor(private val repository: KnowledgeRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(title: String, body: String): Outcome<Unit> = writes.run {
        repository.addNote(title.trim(), body.trim())
    }
}

/** Sends a picked file to the library. */
class AddFile
@Inject
constructor(
    private val files: PickedFiles,
    private val repository: KnowledgeRepository,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(uri: String): FileAdded {
        val file = files.read(uri, photo = false)
        return when {
            file == null -> FileAdded.Unreadable
            file.size > MAX_DOCUMENT_BYTES -> FileAdded.TooLarge
            else -> FileAdded.Answered(writes.run { repository.upload(file) })
        }
    }
}

/** What became of a picked file. [Unreadable] and [TooLarge] were never sent. */
sealed interface FileAdded {
    data object Unreadable : FileAdded

    data object TooLarge : FileAdded

    data class Answered(val outcome: Outcome<Unit>) : FileAdded
}

class DeleteDocument
@Inject
constructor(private val repository: KnowledgeRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(id: String): Outcome<Unit> = writes.run { repository.delete(id) }
}

class ReadDocumentAgain
@Inject
constructor(private val repository: KnowledgeRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(id: String): Outcome<Unit> = writes.run { repository.readAgain(id) }
}

class ReadLibraryAgain
@Inject
constructor(private val repository: KnowledgeRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(): Outcome<Unit> = writes.run { repository.readAllAgain() }
}
