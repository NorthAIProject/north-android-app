package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** One of a [Segments]' choices. */
public data class Segment<T>(val value: T, val label: String, val tag: String)

/** One choice of a few, side by side, or one under another at large text. */
@Composable
public fun <T> Segments(
    segments: List<Segment<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val frame =
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(KhepriTheme.radii.control))
            .background(KhepriTheme.colors.muted)
            .padding(4.dp)
            .selectableGroup()
    if (isLargeText()) {
        Column(frame) { segments.forEach { SegmentBox(it, it.value == selected, onSelect, Modifier.fillMaxWidth()) } }
    } else {
        Row(frame, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            segments.forEach { SegmentBox(it, it.value == selected, onSelect, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun <T> SegmentBox(
    segment: Segment<T>,
    selected: Boolean,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KhepriTheme.colors
    val shape = RoundedCornerShape(KhepriTheme.radii.medium)
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) colors.card else Color.Transparent)
            .border(1.dp, if (selected) colors.hairline else Color.Transparent, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(segment.value) })
            .testTag(segment.tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            segment.label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) colors.foreground else colors.mutedForeground,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
        )
    }
}
