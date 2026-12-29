package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.InlineIcon
import com.fernandocorreia.khepri.feature.progress.ui.R

/** A grouped row of any shape that opens a page, with the chevron that says so; plain when there is none to open. */
@Composable
internal fun LinkRow(onClick: (() -> Unit)?, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    GroupedRow(modifier, onClick = onClick) {
        content()
        if (onClick != null) InlineIcon(R.drawable.ic_chevron_right)
    }
}
