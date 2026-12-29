package com.fernandocorreia.khepri.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.UsualState

/** "Above your usual" and friends, quiet when usual; nothing for a state this build does not know. */
@Composable
public fun UsualText(usual: UsualState?, modifier: Modifier = Modifier) {
    when (usual) {
        UsualState.Above -> OffUsual(R.drawable.ic_arrow_up, stringResource(R.string.above_your_usual), modifier)
        UsualState.Below -> OffUsual(R.drawable.ic_arrow_down, stringResource(R.string.below_your_usual), modifier)
        UsualState.Usual ->
            Text(
                stringResource(R.string.within_your_usual),
                modifier = modifier,
                style = MaterialTheme.typography.bodySmall,
                color = KhepriTheme.colors.mutedForeground,
            )
        null -> Unit
    }
}

@Composable
private fun OffUsual(@DrawableRes icon: Int, text: String, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
        InlineIcon(icon, tint = KhepriTheme.colors.signal)
        Text(text, style = MaterialTheme.typography.labelMedium, color = KhepriTheme.colors.signal)
    }
}

@Preview
@Composable
private fun UsualTextPreview() {
    KhepriTheme { Column { UsualState.entries.forEach { UsualText(it) } } }
}
