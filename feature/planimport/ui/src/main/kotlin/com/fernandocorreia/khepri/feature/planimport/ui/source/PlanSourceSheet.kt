package com.fernandocorreia.khepri.feature.planimport.ui.source

import androidx.annotation.DrawableRes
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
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
import com.fernandocorreia.khepri.feature.planimport.domain.model.PlanSource
import com.fernandocorreia.khepri.feature.planimport.ui.R as ImportR
import kotlinx.coroutines.launch

/** Asks where the plan comes from; it slides away before [onPick] opens the picker. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
internal fun PlanSourceSheet(hasCamera: Boolean, onPick: (PlanSource.Kind) -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        // A sheet is its own window: the activity's resource-id switch does not reach it.
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        containerColor = KhepriTheme.colors.background,
    ) {
        PlanSourceChoices(
            hasCamera = hasCamera,
            onPick = { kind -> scope.launch { sheetState.hideFully() }.invokeOnCompletion { onPick(kind) } },
        )
    }
}

@Composable
internal fun PlanSourceChoices(hasCamera: Boolean, onPick: (PlanSource.Kind) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.import_a_plan_from),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = KhepriTheme.colors.foreground,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.pdf_word_text_csv_or_excel_xlsx_json_or),
            style = MaterialTheme.typography.bodyMedium,
            color = KhepriTheme.colors.mutedForeground,
        )
        SourceRow(ImportR.drawable.ic_document, stringResource(R.string.files), "import-files") {
            onPick(PlanSource.Kind.File)
        }
        SourceRow(ImportR.drawable.ic_photo, stringResource(R.string.photo_library), "import-photos") {
            onPick(PlanSource.Kind.Photo)
        }
        if (hasCamera) {
            SourceRow(ImportR.drawable.ic_camera, stringResource(R.string.take_photo), "import-camera") {
                onPick(PlanSource.Kind.Capture)
            }
        }
    }
}

@Composable
private fun SourceRow(@DrawableRes icon: Int, label: String, tag: String, onClick: () -> Unit) {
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
private fun PlanSourceChoicesPreview() {
    KhepriTheme { PlanSourceChoices(hasCamera = true, onPick = {}) }
}
