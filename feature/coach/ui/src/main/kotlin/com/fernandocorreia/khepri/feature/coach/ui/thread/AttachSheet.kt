package com.fernandocorreia.khepri.feature.coach.ui.thread

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.hideFully
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.hasCamera
import com.fernandocorreia.khepri.feature.coach.ui.R as CoachR
import kotlinx.coroutines.launch

/** Asks where the file comes from; the sheet slides away before [onPick] opens the picker. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
internal fun AttachSheet(onPick: (AttachSource) -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        // A sheet is its own window: the activity's resource-id switch does not reach it.
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        containerColor = KhepriTheme.colors.background,
    ) {
        AttachChoices(
            onPick = { source -> scope.launch { sheetState.hideFully() }.invokeOnCompletion { onPick(source) } },
            hasCamera = remember(context) { context.hasCamera() },
        )
    }
}

@Composable
internal fun AttachChoices(onPick: (AttachSource) -> Unit, hasCamera: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.attach_to_your_message),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = KhepriTheme.colors.foreground,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.a_photo_or_a_pdf_word_excel_xlsx_csv),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
        )
        if (hasCamera) {
            Choice(CoachR.drawable.ic_camera, stringResource(R.string.take_photo), "attach-camera") {
                onPick(AttachSource.Camera)
            }
        }
        Choice(CoachR.drawable.ic_photo, stringResource(R.string.photo_library), "attach-photos") {
            onPick(AttachSource.Photos)
        }
        Choice(CoachR.drawable.ic_document, stringResource(R.string.files), "attach-files") {
            onPick(AttachSource.Files)
        }
    }
}

@Composable
private fun Choice(icon: Int, label: String, tag: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onClick).testTag(tag),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = KhepriTheme.colors.signal)
        Text(label, style = MaterialTheme.typography.bodyLarge, color = KhepriTheme.colors.foreground)
    }
}

@Preview
@Composable
private fun AttachChoicesPreview() {
    KhepriTheme { AttachChoices(onPick = {}, hasCamera = true) }
}
