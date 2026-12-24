package com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.document

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.core.ui.inlineMarkdown
import com.fernandocorreia.khepri.core.ui.markdown.MarkdownHeading
import com.fernandocorreia.khepri.core.ui.relativeTime
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentStatus
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.LibraryDocument
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.failureReason
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.kindIcon
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.kindName
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.previewLibrary
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.previewNow
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.sizeName
import java.time.Instant

/** What the document is, and when the server read it. */
@Composable
internal fun DocumentHeader(document: LibraryDocument, now: Instant, modifier: Modifier = Modifier) {
    val kind = kindName(document.kind)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(kindIcon(document.kind)), null, Modifier.size(16.dp), KhepriTheme.colors.signal)
                Eyebrow(kind, color = KhepriTheme.colors.signal)
            }
            Text(
                document.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            if (document.status == DocumentStatus.Failed) {
                Text(
                    failureReason(document),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhepriTheme.colors.ember,
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        ) {
            Fact(stringResource(R.string.kind), kind)
            Fact(stringResource(R.string.size), sizeName(document.bytes))
            Fact(stringResource(R.string.read), readWhen(document, now))
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Eyebrow(label)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun readWhen(document: LibraryDocument, now: Instant): String =
    when (document.status) {
        DocumentStatus.Pending -> stringResource(R.string.being_read)
        DocumentStatus.Failed -> stringResource(R.string.failed)
        DocumentStatus.Ready ->
            document.readAt?.let { relativeTime(it, now, appLocale()) } ?: stringResource(R.string.ready)
    }

/** The document's headings, each jumping to where it sits in the text. */
@Composable
internal fun DocumentContents(
    headings: List<MarkdownHeading>,
    onSelect: (MarkdownHeading) -> Unit,
    modifier: Modifier = Modifier,
) {
    val top = headings.minOf { it.level }
    SurfaceCard(modifier.testTag("document-contents"), contentPadding = KhepriTheme.spacing.sm) {
        Eyebrow(
            stringResource(R.string.contents),
            Modifier.padding(KhepriTheme.spacing.md).semantics { heading() },
        )
        headings.forEach { heading ->
            val isTop = heading.level == top
            Box(
                Modifier.fillMaxWidth()
                    .clickable(role = Role.Button) { onSelect(heading) }
                    .heightIn(min = 48.dp)
                    .testTag("contents-${heading.index}")
                    .padding(horizontal = KhepriTheme.spacing.md, vertical = KhepriTheme.spacing.sm)
                    .padding(start = INDENT * (heading.level - top).coerceAtMost(DEEPEST)),
                contentAlignment = Alignment.CenterStart,
            ) {
                // Plain: a link inside it would take the tap.
                Text(
                    inlineMarkdown(heading.text, KhepriTheme.colors.signal).text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isTop) FontWeight.Medium else FontWeight.Normal,
                    color = if (isTop) KhepriTheme.colors.foreground else KhepriTheme.colors.mutedForeground,
                )
            }
        }
    }
}

private val INDENT = 14.dp
private const val DEEPEST = 3

@Preview
@Composable
private fun DocumentHeaderPreview() {
    KhepriTheme { DocumentHeader(previewLibrary.documents.first(), previewNow) }
}
