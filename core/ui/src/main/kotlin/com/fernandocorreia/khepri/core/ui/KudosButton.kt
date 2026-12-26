package com.fernandocorreia.khepri.core.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme

/** How many [kudos] something has, and a tap that gives the reader's own or, [kudoed], takes them back. */
@Composable
public fun KudosButton(
    kudos: Int,
    kudoed: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val action = stringResource(if (kudoed) R.string.take_back_kudos else R.string.give_kudos)
    val count = stringResource(R.string.kudos_count, kudos)
    val tint = if (kudoed) KhepriTheme.colors.signal else KhepriTheme.colors.mutedForeground
    OutlinedButton(
        onClick = {
            if (!kudoed) view.perform(Haptic.Success)
            onClick()
        },
        modifier = modifier.testTag(tag),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = tint),
    ) {
        Row(
            Modifier.clearAndSetSemantics {
                contentDescription = action
                stateDescription = count
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(if (kudoed) R.drawable.ic_kudos_given else R.drawable.ic_kudos),
                contentDescription = null,
                Modifier.size(ButtonDefaults.IconSize),
            )
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(if (kudos > 0) kudos.toString() else stringResource(R.string.kudos), color = tint)
        }
    }
}

@Preview
@Composable
private fun KudosButtonPreview() {
    KhepriTheme { KudosButton(3, kudoed = true, onClick = {}, tag = "kudos") }
}
