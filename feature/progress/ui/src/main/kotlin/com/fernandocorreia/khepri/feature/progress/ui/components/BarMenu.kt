package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ChoiceMenu
import com.fernandocorreia.khepri.core.ui.InlineIcon
import com.fernandocorreia.khepri.core.ui.ShrinkingText
import com.fernandocorreia.khepri.core.ui.isLargeText
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR

/** What a page is narrowed to, in its top bar: the [chosen] of [options] as a button that opens the others. */
@Composable
internal fun <T> BarMenu(
    name: String,
    options: List<Pair<T, String>>,
    chosen: T,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onPick: (T) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val picked = options.firstOrNull { it.first == chosen }?.second.orEmpty()
    val room = if (isLargeText()) Modifier.widthIn(max = LARGE_TEXT_WIDTH) else Modifier
    Box(modifier.then(room), contentAlignment = Alignment.CenterEnd) {
        TextButton(
            onClick = { onOpenChange(true) },
            modifier =
                Modifier.testTag(tag).semantics {
                    role = Role.DropdownList
                    contentDescription = name
                    stateDescription = picked
                },
        ) {
            ShrinkingText(
                picked,
                style = MaterialTheme.typography.labelLarge,
                color = KhepriTheme.colors.signal,
                fontWeight = null,
                modifier = Modifier.weight(1f, fill = false),
            )
            InlineIcon(ProgressR.drawable.ic_expand_more, tint = KhepriTheme.colors.signal)
        }
        ChoiceMenu(
            open = open,
            options = options,
            chosen = chosen,
            onDismiss = { onOpenChange(false) },
            onPick = onPick,
            tag = tag,
        )
    }
}

/** What leaves the title of the page room to be read. */
private val LARGE_TEXT_WIDTH = 152.dp
