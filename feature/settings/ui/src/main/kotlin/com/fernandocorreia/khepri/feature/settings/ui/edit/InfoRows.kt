package com.fernandocorreia.khepri.feature.settings.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow

/**
 * iOS `LabeledContent`: one element for TalkBack, the label then the value. A [selectable] value can be pressed and
 * copied (iOS `.textSelection(.enabled)`).
 */
@Composable
internal fun ValueRow(
    label: String,
    value: String,
    tag: String,
    color: Color = KhepriTheme.colors.mutedForeground,
    selectable: Boolean = false,
) {
    GroupedRow(Modifier.testTag(tag)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = KhepriTheme.colors.foreground,
            modifier = Modifier.weight(1f),
        )
        Selectable(selectable, Modifier.weight(1f)) {
            Text(
                value,
                style = MaterialTheme.typography.bodyLarge,
                color = color,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** A line of text in a section: the body colour, or muted for a note. A [selectable] one can be pressed and copied. */
@Composable
internal fun InfoLine(
    text: String,
    muted: Boolean,
    tag: String,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    selectable: Boolean = false,
) {
    GroupedRow(Modifier.testTag(tag)) {
        Selectable(selectable) {
            Text(
                text,
                style = style,
                color = if (muted) KhepriTheme.colors.mutedForeground else KhepriTheme.colors.foreground,
            )
        }
    }
}

@Composable
private fun Selectable(selectable: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier) { if (selectable) SelectionContainer(content = content) else content() }
}

/** A line and a muted detail under it, read as one element (iOS's two-line list row). */
@Composable
internal fun TwoLineText(title: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = KhepriTheme.colors.foreground)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.mutedForeground)
    }
}

/** iOS `.northMono`: a URL, a token or a message typed exactly. */
@Composable
internal fun monoStyle(style: TextStyle = MaterialTheme.typography.bodySmall): TextStyle =
    style.copy(fontFamily = FontFamily.Monospace)
