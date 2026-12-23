package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.SurfaceCard
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** The advice a plan's file carried beside its meals, closed until opened. */
@Composable
public fun PlanAdvice(advice: String, tag: String, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    SurfaceCard(modifier, contentPadding = KhepriTheme.spacing.lg) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { open = !open }.testTag(tag),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.from_your_plan),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painterResource(R.drawable.ic_expand_more),
                contentDescription = null,
                modifier = Modifier.rotate(if (open) HALF_TURN else 0f),
                tint = KhepriTheme.colors.mutedForeground,
            )
        }
        if (open) SelectionContainer { Text(advice, style = MaterialTheme.typography.bodyMedium) }
    }
}

private const val HALF_TURN = 180f
