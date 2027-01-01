package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/**
 * iOS's inset grouped list section: an optional [header], the rows on one rounded card with a hairline between them,
 * and an optional [footer]. Each row draws its own background ([GroupedRow] does), so the gaps between rows show the
 * hairline colour underneath.
 */
@Composable
public fun GroupedSection(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm)) {
        if (header != null) {
            Eyebrow(header, Modifier.padding(horizontal = KhepriTheme.spacing.lg).semantics { heading() })
        }
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(KhepriTheme.radii.medium))
                .background(KhepriTheme.colors.hairline),
            verticalArrangement = Arrangement.spacedBy(1.dp),
            content = content,
        )
        if (footer != null) {
            Text(
                footer,
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.padding(horizontal = KhepriTheme.spacing.lg),
            )
        }
    }
}

/** The shape of the row at [index] of lazy rows drawn as one card: rounded where the card begins and ends at [last]. */
@Composable
public fun groupedShape(index: Int, last: Int): Shape {
    val top = if (index == 0) KhepriTheme.radii.medium else 0.dp
    val bottom = if (index == last) KhepriTheme.radii.medium else 0.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/**
 * One row of a [GroupedSection], read by TalkBack as one element: a button when [onClick] is given, or one choice of
 * several (a radio button, selected or not) when [selected] is too; the section then needs `Modifier.selectableGroup`.
 * At least 48 dp tall; its content wraps rather than truncates. A row of several things to read, each an element of its
 * own, is not [merged].
 */
@Composable
public fun GroupedRow(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    selected: Boolean? = null,
    merged: Boolean = true,
    onClickLabel: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val clickable =
        when {
            onClick == null && !merged -> Modifier
            onClick == null -> Modifier.semantics(mergeDescendants = true) {}
            selected != null ->
                Modifier.selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            else ->
                Modifier.clickable(
                    enabled = enabled,
                    onClickLabel = onClickLabel,
                    role = Role.Button,
                    onClick = onClick,
                )
        }
    Row(
        modifier
            .fillMaxWidth()
            .background(KhepriTheme.colors.surface)
            .then(clickable)
            .heightIn(min = MIN_ROW_HEIGHT)
            .padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * iOS `NavigationLink` with a `Label` (and `LabeledContent`): an [icon], the [label] with an optional [detail] line
 * under it, a [value] at the end (under the label at large text), an unread [badge] when above zero, and a chevron.
 * [tint] colours the label and [iconTint] the icon (a destructive or plain button row leaves out the chevron with
 * [chevron] false); a row not [enabled] is muted.
 */
@Composable
public fun NavigationRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: Painter? = null,
    detail: String? = null,
    value: String? = null,
    badge: Int = 0,
    chevron: Boolean = true,
    tint: Color = KhepriTheme.colors.foreground,
    iconTint: Color = KhepriTheme.colors.signal,
    enabled: Boolean = true,
) {
    val unread = if (badge > 0) stringResource(R.string.x_unread, badge) else null
    val isStacked = isLargeText()
    GroupedRow(
        modifier.semantics { if (unread != null) stateDescription = unread },
        onClick = onClick,
        enabled = enabled,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(ICON_SIZE))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) tint else KhepriTheme.colors.mutedForeground,
            )
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = KhepriTheme.colors.mutedForeground)
            }
            if (value != null && isStacked) RowValue(value)
        }
        if (value != null && !isStacked) RowValue(value, Modifier.weight(1f), TextAlign.End)
        // Read through the row's state description instead.
        if (badge > 0) CountBadge(badge)
        if (chevron) {
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = KhepriTheme.colors.mutedForeground,
                modifier = Modifier.size(CHEVRON_SIZE),
            )
        }
    }
}

/** How many wait, up to 999; what it sits on says the number to TalkBack. */
@Composable
public fun CountBadge(count: Int, modifier: Modifier = Modifier) {
    Badge(modifier.clearAndSetSemantics {}) { Text(if (count > MOST_COUNTED) "$MOST_COUNTED+" else count.toString()) }
}

@Composable
private fun RowValue(value: String, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) {
    Text(
        value,
        style = MaterialTheme.typography.bodyLarge,
        color = KhepriTheme.colors.mutedForeground,
        textAlign = align,
        modifier = modifier,
    )
}

private const val MOST_COUNTED = 999
private val MIN_ROW_HEIGHT = 48.dp
private val ICON_SIZE = 24.dp
private val CHEVRON_SIZE = 16.dp

@Preview
@Composable
private fun GroupedSectionPreview() {
    KhepriTheme {
        GroupedSection(header = "Growth", footer = "A footer under the rows.") {
            NavigationRow("Goals", onClick = {})
            NavigationRow("Crews", onClick = {}, badge = 3)
            NavigationRow("Time Zone", onClick = {}, value = "Europe/Lisbon")
        }
    }
}
