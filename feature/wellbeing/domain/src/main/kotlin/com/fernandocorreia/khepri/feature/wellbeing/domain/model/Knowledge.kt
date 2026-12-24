package com.fernandocorreia.khepri.feature.wellbeing.domain.model

import java.time.Instant

/** The library the coach searches. */
data class Library(val documents: List<LibraryDocument>, val counts: LibraryCounts) {
    fun without(id: String): Library = copy(documents = documents.filterNot { it.id == id })
}

data class LibraryCounts(val ready: Int, val pending: Int, val failed: Int)

data class LibraryDocument(
    val id: String,
    val title: String,
    val kind: DocumentKind,
    val bytes: Long,
    val status: DocumentStatus,
    val createdAt: Instant,
    val readAt: Instant? = null,
    val problem: String? = null,
)

enum class DocumentKind {
    Note,
    Pdf,
    Markdown,
    Csv,
    Text,
}

enum class DocumentStatus {
    Pending,
    Ready,
    Failed,
}

/** A document as the coach reads it: its record and its parsed text. */
data class DocumentText(val document: LibraryDocument, val text: String)

/** A passage a search found. [path] is the headings it sits under. */
data class SearchHit(
    val documentId: String,
    val title: String,
    val path: List<String>,
    val runs: List<HitRun>,
)

/** A piece of a passage, and whether the search matched it. */
data class HitRun(val text: String, val matched: Boolean)

/** The largest file the server reads. */
const val MAX_DOCUMENT_BYTES: Long = 8L * 1024 * 1024
