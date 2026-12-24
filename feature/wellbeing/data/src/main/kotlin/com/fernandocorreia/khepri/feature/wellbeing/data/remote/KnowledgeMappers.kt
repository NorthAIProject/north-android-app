package com.fernandocorreia.khepri.feature.wellbeing.data.remote

import com.fernandocorreia.khepri.core.api.model.KnowledgeDocumentDetailDto
import com.fernandocorreia.khepri.core.api.model.KnowledgeDocumentDto
import com.fernandocorreia.khepri.core.api.model.KnowledgeListDto
import com.fernandocorreia.khepri.core.api.model.KnowledgeSearchResultsHitsInnerDto
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentKind
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentStatus
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentText
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.HitRun
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Library
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.LibraryCounts
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.LibraryDocument
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.SearchHit

internal fun KnowledgeListDto.toLibrary(): Library =
    Library(documents.map { it.toDocument() }, LibraryCounts(counts.ready, counts.pending, counts.failed))

private fun KnowledgeDocumentDto.toDocument() =
    LibraryDocument(id, title, documentKind(kind, mime), byteSize, status.toStatus(), createdAt, indexedAt, parseError)

internal fun KnowledgeDocumentDetailDto.toText(): DocumentText =
    DocumentText(
        LibraryDocument(
            id,
            title,
            documentKind(kind, mime),
            byteSize,
            status.toStatus(),
            createdAt,
            indexedAt,
            parseError,
        ),
        text,
    )

internal fun KnowledgeSearchResultsHitsInnerDto.toHit(): SearchHit =
    SearchHit(documentId, title, headingPath, segments.map { HitRun(it.text, it.matched) })

/** iOS `KnowledgeDocument.kindLabel`: a note by its kind, a file by its type. */
internal fun documentKind(kind: String, mime: String): DocumentKind {
    val type = mime.lowercase()
    return when {
        kind == "note" -> DocumentKind.Note
        "pdf" in type -> DocumentKind.Pdf
        "markdown" in type -> DocumentKind.Markdown
        "csv" in type -> DocumentKind.Csv
        else -> DocumentKind.Text
    }
}

/** A status this build does not know has something to open, so it reads as ready. */
private fun KnowledgeDocumentDto.Status.toStatus(): DocumentStatus =
    when (this) {
        KnowledgeDocumentDto.Status.PENDING -> DocumentStatus.Pending
        KnowledgeDocumentDto.Status.FAILED -> DocumentStatus.Failed
        KnowledgeDocumentDto.Status.READY,
        KnowledgeDocumentDto.Status.UNKNOWN -> DocumentStatus.Ready
    }

private fun KnowledgeDocumentDetailDto.Status.toStatus(): DocumentStatus =
    when (this) {
        KnowledgeDocumentDetailDto.Status.PENDING -> DocumentStatus.Pending
        KnowledgeDocumentDetailDto.Status.FAILED -> DocumentStatus.Failed
        KnowledgeDocumentDetailDto.Status.READY,
        KnowledgeDocumentDetailDto.Status.UNKNOWN -> DocumentStatus.Ready
    }
