package com.fernandocorreia.khepri.feature.progress.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.ui.InlineIcon
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.progress.domain.model.Change
import com.fernandocorreia.khepri.feature.progress.ui.R as ProgressR
import kotlin.math.roundToInt

/** How far a number moved: "↑ 5%", read as "Up 5%". Not coloured: more is not always better. */
@Composable
internal fun ChangeText(change: Change, modifier: Modifier = Modifier) {
    val pct = change.pct.roundToInt()
    val (icon, spoken) =
        when {
            change.direction > 0 -> ProgressR.drawable.ic_status_up to stringResource(R.string.change_up, pct)
            change.direction < 0 -> ProgressR.drawable.ic_status_down to stringResource(R.string.change_down, pct)
            else -> ProgressR.drawable.ic_status_level to stringResource(R.string.change_none)
        }
    Row(
        modifier.clearAndSetSemantics { contentDescription = spoken },
        Arrangement.spacedBy(2.dp),
        Alignment.CenterVertically,
    ) {
        InlineIcon(icon)
        QuietText(stringResource(R.string.x_x_10, pct))
    }
}
