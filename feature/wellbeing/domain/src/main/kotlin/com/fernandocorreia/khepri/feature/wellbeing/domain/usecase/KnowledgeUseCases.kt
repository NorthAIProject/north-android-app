package com.fernandocorreia.khepri.feature.wellbeing.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.PickedFiles
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentText
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Library
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.MAX_DOCUMENT_BYTES
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.SearchHit
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.KnowledgeRepository
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

class LoadLibrary @Inject constructor(private val repository: KnowledgeRepository) {
    suspend operator fun invoke(): Outcome<Library> = repository.library()
}

class SearchLibrary @Inject constructor(private val repository: KnowledgeRepository) {
    suspend operator fun invoke(query: String): Outcome<List<SearchHit>> = repository.search(query)
}

class LoadDocument @Inject constructor(private val repository: KnowledgeRepository) {
    suspend operator fun invoke(id: String): Outcome<DocumentText> = repository.document(id)
}

/** Runs a write on the library and, on success, has every screen showing it reload. */
class LibraryWrites @Inject constructor(private val bus: DataChangeBus, private val writes: AccountWrites) {
    internal suspend fun run(write: suspend () -> Outcome<Unit>): Outcome<Unit> = writes.run {
        write().also { if (it is Outcome.Ok) bus.changed(DataScope.Knowledge) }
    }
}

class AddNote @Inject constructor(private val repository: KnowledgeRepository, private val writes: LibraryWrites) {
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
    private val writes: LibraryWrites,
) {
    suspend operator fun invoke(uri: String): FileAdded {
        val file = files.read(uri, photo = false) ?: return FileAdded.Unreadable
        return if (file.size > MAX_DOCUMENT_BYTES) {
            files.release(file)
            FileAdded.TooLarge
        } else FileAdded.Answered(send(file.withEnding()))
    }

    /** The file is let go inside the write, which outlives a screen left while it is being sent. */
    private suspend fun send(file: PickedFile): Outcome<Unit> = writes.run {
        try {
            repository.upload(file)
        } finally {
            withContext(NonCancellable) { files.release(file) }
        }
    }
}

/** The server goes by the ending of the name alone, and some apps that share files give a name without one. */
private fun PickedFile.withEnding(): PickedFile {
    val known = name.substringAfterLast('.', "").lowercase() in READABLE
    val ending = ENDINGS[mimeType]
    return if (known || ending == null) this else copy(name = "$name.$ending")
}

private val READABLE = setOf("md", "markdown", "mdown", "txt", "text", "log", "csv", "pdf")

private val ENDINGS =
    mapOf(
        "application/pdf" to "pdf",
        "text/markdown" to "md",
        "text/x-markdown" to "md",
        "text/csv" to "csv",
        "text/comma-separated-values" to "csv",
        "text/plain" to "txt",
    )

/** What became of a picked file. [Unreadable] and [TooLarge] were never sent. */
sealed interface FileAdded {
    data object Unreadable : FileAdded

    data object TooLarge : FileAdded

    data class Answered(val outcome: Outcome<Unit>) : FileAdded
}

class DeleteDocument
@Inject
constructor(private val repository: KnowledgeRepository, private val writes: LibraryWrites) {
    suspend operator fun invoke(id: String): Outcome<Unit> = writes.run { repository.delete(id) }
}

class ReadDocumentAgain
@Inject
constructor(private val repository: KnowledgeRepository, private val writes: LibraryWrites) {
    suspend operator fun invoke(id: String): Outcome<Unit> = writes.run { repository.readAgain(id) }
}

class ReadLibraryAgain
@Inject
constructor(private val repository: KnowledgeRepository, private val writes: LibraryWrites) {
    suspend operator fun invoke(): Outcome<Unit> = writes.run { repository.readAllAgain() }
}
