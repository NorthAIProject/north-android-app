package com.fernandocorreia.khepri.feature.coach.ui.thread

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.description
import com.fernandocorreia.khepri.feature.coach.domain.model.Attachment
import com.fernandocorreia.khepri.feature.coach.ui.R as CoachR

/** A sent photo or document, by name, inside a message. */
@Composable
internal fun AttachmentChip(attachment: Attachment, modifier: Modifier = Modifier) {
    val label = attachment.spoken()
    Row(
        modifier =
            modifier
                .background(KhepriTheme.colors.muted, CircleShape)
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .clearAndSetSemantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AttachmentIcon(attachment.isImage)
        Text(
            attachment.name,
            style = MaterialTheme.typography.bodySmall,
            color = KhepriTheme.colors.foreground,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
        )
    }
}

/**
 * What the next message will carry, above the composer: the file still being prepared or uploading, the one ready to
 * send, or why it could not be attached.
 */
@Composable
internal fun PendingAttachmentBar(state: ThreadUiState, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val uploading = state.uploadingName
        val ready = state.attachment
        when {
            state.uploading ->
                PendingChip(
                    name = uploading.orEmpty(),
                    spoken =
                        uploading?.let { stringResource(R.string.uploading_x, it) } ?: stringResource(R.string.loading),
                    removeLabel = stringResource(R.string.cancel_upload),
                    onRemove = onRemove,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                }
            ready != null ->
                PendingChip(
                    name = ready.name,
                    spoken = ready.spoken(),
                    removeLabel = stringResource(R.string.remove_attachment),
                    onRemove = onRemove,
                ) {
                    AttachmentIcon(ready.isImage)
                }
        }
        state.attachmentError?.let { problem ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(CoachR.drawable.ic_warning),
                    contentDescription = null,
                    tint = KhepriTheme.colors.destructive,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    problem.text(),
                    style = MaterialTheme.typography.bodySmall,
                    color = KhepriTheme.colors.destructive,
                    modifier = Modifier.testTag("attachment-error"),
                )
            }
        }
    }
}

@Composable
private fun PendingChip(
    name: String,
    spoken: String,
    removeLabel: String,
    onRemove: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.background(KhepriTheme.colors.muted, CircleShape).padding(start = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false).clearAndSetSemantics { contentDescription = spoken },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Text(
                name,
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.foreground,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
        }
        // The remove button supplies the chip's height and trailing room.
        IconButton(
            onClick = onRemove,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("attachment-remove"),
        ) {
            Icon(
                painterResource(CoachR.drawable.ic_cancel),
                contentDescription = removeLabel,
                tint = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun AttachmentIcon(photo: Boolean) {
    Icon(
        painterResource(if (photo) CoachR.drawable.ic_photo else CoachR.drawable.ic_document),
        contentDescription = null,
        tint = KhepriTheme.colors.foreground,
        modifier = Modifier.size(16.dp),
    )
}

@Composable
private fun Attachment.spoken(): String = stringResource(if (isImage) R.string.photo_x else R.string.document_x, name)

/** What went wrong with the file the person picked, as iOS says it. */
@Composable
internal fun AttachmentProblem.text(): String =
    when (this) {
        AttachmentProblem.TooLarge -> stringResource(R.string.that_file_is_larger_than_8_mb)
        AttachmentProblem.Unavailable -> stringResource(R.string.attachments_arent_available_yet)
        AttachmentProblem.Unreadable -> stringResource(R.string.that_file_couldnt_be_read)
        is AttachmentProblem.Refused -> message
        is AttachmentProblem.Failed -> error.description()
    }

@Preview
@Composable
private fun PendingAttachmentBarPreview() {
    KhepriTheme {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PendingAttachmentBar(ThreadUiState(uploadingName = "dieta.pdf"), onRemove = {})
            PendingAttachmentBar(
                ThreadUiState(attachment = Attachment("m1", true, "image/jpeg", "photo.jpg")),
                onRemove = {},
            )
            PendingAttachmentBar(ThreadUiState(attachmentError = AttachmentProblem.TooLarge), onRemove = {})
            AttachmentChip(Attachment("m2", false, "application/pdf", "plano-de-treino-semana-1.pdf"))
        }
    }
}
