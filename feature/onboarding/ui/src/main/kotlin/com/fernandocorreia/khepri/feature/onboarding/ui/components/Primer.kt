package com.fernandocorreia.khepri.feature.onboarding.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** One reason a permission is worth granting. */
internal data class Primer(
    @param:DrawableRes val icon: Int,
    @param:StringRes val title: Int,
    @param:StringRes val body: Int,
)

/** iOS `PrimingList`: why a permission is worth granting, as a short grouped list. */
@Composable
internal fun PrimerList(items: List<Primer>, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().background(KhepriTheme.colors.surface, RoundedCornerShape(KhepriTheme.radii.medium))
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(Modifier.padding(start = 52.dp), color = KhepriTheme.colors.hairline)
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.md),
                horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.lg),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    painterResource(item.icon),
                    contentDescription = null,
                    tint = KhepriTheme.colors.signal,
                    modifier = Modifier.size(20.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xs)) {
                    Text(stringResource(item.title), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(item.body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = KhepriTheme.colors.mutedForeground,
                    )
                }
            }
        }
    }
}
