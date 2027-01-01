package com.fernandocorreia.khepri.feature.progress.ui.check

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.DialogAnswer
import com.fernandocorreia.khepri.core.ui.QuestionDialog
import com.fernandocorreia.khepri.core.ui.R

/** One check, with its photos. */
@Composable
internal fun DeleteCheckQuestion(onClose: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier) =
    DeleteQuestion(
        R.string.delete_this_check,
        R.string.its_photos_are_deleted_too_this_cannot,
        onClose,
        onDelete,
        modifier,
    )

/** Asked before anything goes for good. */
@Composable
internal fun DeleteQuestion(
    @StringRes title: Int,
    @StringRes text: Int,
    onClose: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    QuestionDialog(
        title = stringResource(title),
        text = stringResource(text),
        onDismiss = onClose,
        confirm = {
            DialogAnswer(stringResource(R.string.delete), "progress-delete-confirm", onDelete, destructive = true)
        },
        dismiss = { DialogAnswer(stringResource(R.string.cancel), "progress-delete-cancel", onClose) },
        modifier = modifier,
    )
}
