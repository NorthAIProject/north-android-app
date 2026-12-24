package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ActionRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.relativeTime
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentStatus
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.LibraryDocument
import java.time.Instant

@Composable
internal fun DocumentRow(
    document: LibraryDocument,
    now: Instant,
    enabled: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val delete =
        RowAction(
            stringResource(R.string.delete),
            R.drawable.ic_delete,
            "delete-document",
            destructive = true,
            onPick = onDelete,
        )
    ActionRow(document.title, listOf(delete), "document-${document.id}", modifier, enabled, onOpen) {
        KindTile(document)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                document.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Standing(document, now)
        }
    }
}

@Composable
private fun KindTile(document: LibraryDocument) {
    val tint = if (document.status == DocumentStatus.Failed) KhepriTheme.colors.ember else KhepriTheme.colors.signal
    Box(
        Modifier.size(36.dp).background(tint.copy(alpha = TINT), RoundedCornerShape(KhepriTheme.radii.small)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(kindIcon(document.kind)), null, Modifier.size(20.dp), tint)
    }
}

/** Where the server is with it. */
@Composable
private fun Standing(document: LibraryDocument, now: Instant) {
    when (document.status) {
        DocumentStatus.Pending ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(
                    Modifier.size(12.dp).clearAndSetSemantics {},
                    color = KhepriTheme.colors.mutedForeground,
                    strokeWidth = 1.5.dp,
                )
                Detail(stringResource(R.string.being_read))
            }
        DocumentStatus.Failed -> Detail(failureReason(document), KhepriTheme.colors.ember)
        DocumentStatus.Ready ->
            Detail(
                listOf(
                        kindName(document.kind),
                        sizeName(document.bytes),
                        relativeTime(document.createdAt, now, appLocale()),
                    )
                    .joinToString(" · ")
            )
    }
}

@Composable
private fun Detail(text: String, color: Color = KhepriTheme.colors.mutedForeground) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color)
}

private const val TINT = 0.12f

@Preview
@Composable
private fun DocumentRowPreview() {
    KhepriTheme { DocumentRow(previewLibrary.documents.first(), previewNow, enabled = true, {}, {}) }
}
