package com.fernandocorreia.khepri.feature.crews.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.hideFully

/** A sheet over a crew's page for as long as there is something [shown]. It slides away before it leaves. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T : Any> CrewSheet(
    shown: T?,
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    var last by remember { mutableStateOf<T?>(null) }
    LaunchedEffect(shown == null) { if (shown == null) sheetState.hideFully().also { last = null } }
    if (shown != null) last = shown
    val drawn = shown ?: last ?: return
    ModalBottomSheet(
        onDismissRequest = onClose,
        // A sheet is its own window: the activity's resource-id switch does not reach it.
        modifier =
            modifier.semantics {
                testTagsAsResourceId = true
                paneTitle = title
            },
        sheetState = sheetState,
        containerColor = KhepriTheme.colors.background,
        contentColor = KhepriTheme.colors.foreground,
    ) {
        content(drawn)
    }
}
