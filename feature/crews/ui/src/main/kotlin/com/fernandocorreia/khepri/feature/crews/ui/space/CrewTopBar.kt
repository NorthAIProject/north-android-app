package com.fernandocorreia.khepri.feature.crews.ui.space

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ActionMenu
import com.fernandocorreia.khepri.core.ui.ChoiceMenu
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.sectionTopBarColors
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewChannel
import com.fernandocorreia.khepri.feature.crews.ui.R as CrewsR
import com.fernandocorreia.khepri.feature.crews.ui.chat.ChannelEvent
import com.fernandocorreia.khepri.feature.crews.ui.components.previewChat
import com.fernandocorreia.khepri.feature.crews.ui.components.previewReader
import com.fernandocorreia.khepri.feature.crews.ui.components.previewSpace

/**
 * The crew's name and, on its chat, the open channel under it, which a tap changes. iOS gives the channel a bar of its
 * own; under a keyboard, an Android phone has no room for it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CrewTopBar(state: CrewSpaceUiState, onEvent: (CrewSpaceEvent) -> Unit, modifier: Modifier = Modifier) {
    val isChat = state.half == CrewHalf.Chat && state.space != null
    // The bar does not grow with the text, as on iOS.
    val density = LocalDensity.current
    val capped = Density(density.density, density.fontScale.coerceAtMost(MAX_FONT_SCALE))
    CompositionLocalProvider(LocalDensity provides capped) {
        TopAppBar(
            title = {
                val channel = state.channel
                if (isChat && channel != null) ChannelTitle(state, channel, onEvent) else CrewName(state.title)
            },
            modifier = modifier,
            navigationIcon = {
                IconButton({ onEvent(CrewSpaceEvent.Back) }, Modifier.testTag("section-back")) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                }
            },
            actions = { if (isChat) Options(state.isQuiet, onEvent) },
            colors = sectionTopBarColors(),
        )
    }
}

@Composable
private fun CrewName(name: String) {
    Text(
        name,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun ChannelTitle(state: CrewSpaceUiState, channel: CrewChannel, onEvent: (CrewSpaceEvent) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    val channels = state.space?.channels.orEmpty()
    val elsewhere = channels.filter { it.id != channel.id }.sumOf { it.unread }
    val unread = if (elsewhere > 0) stringResource(R.string.x_unread, elsewhere) else null
    Box {
        Column(
            Modifier.heightIn(min = 48.dp)
                .clickable(onClickLabel = stringResource(R.string.channels)) { isOpen = true }
                .semantics {
                    role = Role.DropdownList
                    if (unread != null) stateDescription = unread
                }
                .testTag("channels"),
            verticalArrangement = Arrangement.Center,
        ) {
            CrewName(state.title)
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    channel.title,
                    Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.bodyMedium,
                    color = KhepriTheme.colors.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    painterResource(R.drawable.ic_expand_more),
                    contentDescription = null,
                    Modifier.size(18.dp),
                    tint = KhepriTheme.colors.mutedForeground,
                )
                if (state.hasUnreadElsewhere) {
                    Box(Modifier.padding(start = 2.dp).size(8.dp).background(KhepriTheme.colors.signal, CircleShape))
                }
            }
        }
        ChoiceMenu(
            isOpen,
            channels.map { it.id to it.menuTitle(isOpen = it.id == channel.id) },
            channel.id,
            onDismiss = { isOpen = false },
            onPick = {
                isOpen = false
                onEvent(CrewSpaceEvent.OpenChannel(it))
            },
            tag = "channel",
        )
    }
}

private val CrewChannel.title: String
    get() = "#$name"

/** "#name", then how much is unread, with an @ when some of it is for you. */
private fun CrewChannel.menuTitle(isOpen: Boolean): String {
    if (isOpen || unread == 0) return title
    return "$title  ·  ${if (mentions > 0) "@ " else ""}$unread"
}

@Composable
private fun Options(isQuiet: Boolean, onEvent: (CrewSpaceEvent) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    val bell = if (isQuiet) CrewsR.drawable.ic_bell_off else CrewsR.drawable.ic_bell
    Box {
        IconButton({ isOpen = true }, Modifier.testTag("crew-options")) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.crew_options))
        }
        ActionMenu(
            isOpen,
            listOf(
                RowAction(stringResource(R.string.pinned_messages), CrewsR.drawable.ic_pin, "crew-pins") {
                    onEvent(CrewSpaceEvent.Channel(ChannelEvent.ShowPins))
                },
                RowAction(stringResource(R.string.notifications), bell, "crew-notifications") {
                    onEvent(CrewSpaceEvent.ShowNotify)
                },
            ),
            onDismiss = { isOpen = false },
        )
    }
}

private const val MAX_FONT_SCALE = 1.3f

@Preview
@Composable
private fun CrewTopBarPreview() {
    KhepriTheme {
        CrewTopBar(CrewSpaceUiState("", previewReader, space = previewSpace, chat = previewChat), onEvent = {})
    }
}
