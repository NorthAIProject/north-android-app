package com.fernandocorreia.khepri.feature.planimport.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.planimport.ui.R as ImportR

/** A sentence after a small icon that says what it is: a note, a warning, something wrong. */
@Composable
internal fun IconLine(
    text: String,
    @DrawableRes icon: Int,
    color: Color,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodySmall,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(text, style = style, color = color)
    }
}

/** What reading the file noticed about a row. */
@Composable
internal fun Flags(flags: List<String>?) {
    flags?.forEach { IconLine(it, ImportR.drawable.ic_warning, KhepriTheme.colors.ember) }
}

/** Small print under or beside a row. */
@Composable
internal fun Detail(text: String, modifier: Modifier = Modifier, color: Color = KhepriTheme.colors.mutedForeground) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.bodySmall, color = color)
}

@Composable
internal fun Heading(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = KhepriTheme.colors.foreground,
        modifier = modifier.semantics { heading() },
    )
}

/** Takes a row out of the draft; TalkBack hears which. */
@Composable
internal fun RemoveButton(name: String, onRemove: () -> Unit, tag: String) {
    IconButton(onClick = onRemove, modifier = Modifier.testTag(tag)) {
        Icon(
            painterResource(ImportR.drawable.ic_delete),
            stringResource(R.string.plan_import_remove_row, name),
            tint = KhepriTheme.colors.mutedForeground,
        )
    }
}

@Composable
internal fun RemoveDayButton(onRemove: () -> Unit, tag: String) {
    TextButton(onClick = onRemove, modifier = Modifier.testTag(tag)) {
        IconLine(
            stringResource(R.string.remove_day),
            ImportR.drawable.ic_delete,
            KhepriTheme.colors.destructive,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** The lines that looked like part of the plan but could not be read as [what] says. */
@Composable
internal fun NotImported(lines: List<String>, what: String) {
    Column(Modifier.testTag("import-unparsed"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading(stringResource(R.string.not_imported))
        SurfaceCard(contentPadding = KhepriTheme.spacing.lg) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { lines.forEach { Detail("\u201C$it\u201D") } }
        }
        Detail(what)
    }
}

/** The advice the file carried beside its meals, closed until opened. */
@Composable
internal fun PlanAdvice(advice: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    SurfaceCard(contentPadding = KhepriTheme.spacing.lg) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { open = !open }.testTag("import-advice"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.from_your_plan),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painterResource(ImportR.drawable.ic_expand_more),
                contentDescription = null,
                modifier = Modifier.rotate(if (open) HALF_TURN else 0f),
                tint = KhepriTheme.colors.mutedForeground,
            )
        }
        if (open) SelectionContainer { Text(advice, style = MaterialTheme.typography.bodyMedium) }
    }
}

private const val HALF_TURN = 180f
