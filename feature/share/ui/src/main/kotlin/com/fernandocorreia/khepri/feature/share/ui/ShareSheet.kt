package com.fernandocorreia.khepri.feature.share.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.hideFully
import com.fernandocorreia.khepri.core.ui.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The share window: a sheet over the app that shares. [onClose] is called once it has slid away; [onReviewSharing] and
 * [onRetry] are for what only the app itself can do.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheet(viewModel: ShareViewModel, onClose: () -> Unit, onReviewSharing: () -> Unit, onRetry: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val title = stringResource(R.string.rumosol)
    val sheet =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch {
            sheet.hideFully()
            onClose()
        }
    }
    val patience = LocalAccessibilityManager.current
    if (state.end?.isWhole == true) {
        LaunchedEffect(Unit) {
            val shown = patience?.calculateRecommendedTimeoutMillis(END_SHOWN_MS, containsText = true) ?: END_SHOWN_MS
            delay(shown)
            close()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onClose,
        // A sheet is its own window: the activity's resource-id switch does not reach it.
        modifier =
            Modifier.semantics {
                testTagsAsResourceId = true
                paneTitle = title
            },
        sheetState = sheet,
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
    ) {
        ShareContent(state, viewModel::onEvent, onClose = close, onReviewSharing = onReviewSharing, onRetry = onRetry)
    }
}

/** As long as iOS shows it. */
private const val END_SHOWN_MS = 1_200L
