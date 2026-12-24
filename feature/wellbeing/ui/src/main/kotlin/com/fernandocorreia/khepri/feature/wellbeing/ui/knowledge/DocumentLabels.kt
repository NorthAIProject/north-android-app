package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge

import android.text.format.Formatter
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentKind
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.LibraryDocument
import com.fernandocorreia.khepri.feature.wellbeing.ui.R as WellbeingR

/** How a document names itself, in the list and on its own page. */
@Composable
internal fun kindName(kind: DocumentKind): String =
    when (kind) {
        DocumentKind.Note -> stringResource(R.string.note)
        DocumentKind.Pdf -> "PDF"
        DocumentKind.Markdown -> stringResource(R.string.markdown)
        DocumentKind.Csv -> "CSV"
        DocumentKind.Text -> stringResource(R.string.text)
    }

@DrawableRes
internal fun kindIcon(kind: DocumentKind): Int =
    if (kind == DocumentKind.Note) WellbeingR.drawable.ic_note else R.drawable.ic_document

@Composable internal fun sizeName(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

@Composable
internal fun failureReason(document: LibraryDocument): String =
    document.problem?.let { stringResource(R.string.could_not_be_read_x, it) }
        ?: stringResource(R.string.could_not_be_read)
