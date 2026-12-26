package com.fernandocorreia.khepri.feature.friends.ui.friends

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.component.KhepriTextField
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.FieldAndButton
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.SwitchRow
import com.fernandocorreia.khepri.core.ui.groupedText
import com.fernandocorreia.khepri.feature.friends.domain.model.SharedThing
import com.fernandocorreia.khepri.feature.friends.domain.model.Sharing
import com.fernandocorreia.khepri.feature.friends.domain.model.SocialOverview
import com.fernandocorreia.khepri.feature.friends.domain.usecase.Follow
import com.fernandocorreia.khepri.feature.friends.ui.components.ShareInviteRow

@Composable
internal fun InviteSection(overview: SocialOverview, modifier: Modifier = Modifier) {
    GroupedSection(
        modifier,
        header = stringResource(R.string.invite),
        footer =
            when (overview.joined) {
                0 -> stringResource(R.string.anyone_who_joins_through_it_follows_you)
                1 -> stringResource(R.string.text_1_person_joined_through_your_links)
                else -> groupedText(R.string.x_people_joined_through_your_links, overview.joined)
            },
    ) {
        ShareInviteRow(overview.inviteUrl)
        ControlRow {
            SelectionContainer(Modifier.testTag("invite-link")) {
                Text(
                    overview.inviteUrl,
                    Modifier.padding(vertical = KhepriTheme.spacing.xs),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = KhepriTheme.colors.mutedForeground,
                )
            }
        }
    }
}

/** Save shows while what is typed is not the handle you have. */
@Composable
internal fun HandleSection(
    handle: String,
    form: LineForm,
    onEvent: (FriendsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val typed = form.typed ?: handle
    GroupedSection(
        modifier,
        header = stringResource(R.string.your_handle),
        footer = stringResource(R.string.how_friends_find_you_without_one_only),
    ) {
        HandleLine(
            text = typed,
            label = stringResource(R.string.handle),
            button = stringResource(R.string.save),
            isReady = typed != handle && !form.sending,
            showsButton = typed != handle,
            prefix = "@",
            tag = "handle",
            onType = { onEvent(FriendsEvent.TypeHandle(it)) },
            onSend = { onEvent(FriendsEvent.SaveHandle) },
        )
        form.error?.let { ControlRow { ErrorLine(it, "handle-error") } }
    }
}

@Composable
internal fun FollowSection(form: LineForm, onEvent: (FriendsEvent) -> Unit, modifier: Modifier = Modifier) {
    val typed = form.typed.orEmpty()
    GroupedSection(modifier, header = stringResource(R.string.follow_somebody)) {
        HandleLine(
            text = typed,
            label = stringResource(R.string.their_handle),
            button = stringResource(R.string.follow),
            isReady = typed.isNotBlank() && !form.sending,
            showsButton = true,
            prefix = null,
            tag = "follow",
            onType = { onEvent(FriendsEvent.TypeFollow(it)) },
            onSend = { onEvent(FriendsEvent.Follow) },
        )
        form.error?.let { ControlRow { ErrorLine(it, "follow-error") } }
    }
}

@Composable
private fun HandleLine(
    text: String,
    label: String,
    button: String,
    isReady: Boolean,
    showsButton: Boolean,
    prefix: String?,
    tag: String,
    onType: (String) -> Unit,
    onSend: () -> Unit,
) {
    val focus = LocalFocusManager.current
    val send = {
        focus.clearFocus()
        if (isReady) onSend()
    }
    ControlRow {
        FieldAndButton(
            field = { modifier ->
                KhepriTextField(
                    value = text,
                    onValueChange = onType,
                    label = label,
                    modifier = modifier.testTag("$tag-field"),
                    keyboardOptions =
                        KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done,
                        ),
                    keyboardActions = KeyboardActions(onDone = { send() }),
                    prefix = prefix,
                )
            },
            button = {
                if (showsButton) {
                    TextButton(onClick = send, enabled = isReady, modifier = Modifier.testTag("$tag-send")) {
                        Text(button, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
        )
    }
}

/** Each switch saves as it flips. What this server does not know has none. */
@Composable
internal fun SharingSection(
    sharing: Sharing,
    error: AppError?,
    onEvent: (FriendsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedSection(
        modifier,
        header = stringResource(R.string.what_followers_see),
        footer = stringResource(R.string.followers_see_what_you_switch_on_here),
    ) {
        SharedThing.entries.forEach { thing ->
            sharing[thing]?.let { on ->
                SwitchRow(
                    stringResource(thing.label),
                    on,
                    { onEvent(FriendsEvent.Share(thing, it)) },
                    Modifier.testTag("share-${thing.name.lowercase()}"),
                )
            }
        }
        error?.let { ControlRow { ErrorLine(it, "sharing-error") } }
    }
}

private val SharedThing.label: Int
    @StringRes
    get() =
        when (this) {
            SharedThing.Training -> R.string.workouts_you_finish
            SharedThing.Streaks -> R.string.check_in_streaks
            SharedThing.Goals -> R.string.goals_and_milestones
            SharedThing.Xp -> R.string.your_xp_and_level_on_friends
            SharedThing.Awards -> R.string.your_awards
        }

@Preview
@Composable
private fun FormsPreview() {
    KhepriTheme {
        Column {
            HandleSection("ana_runs", LineForm("ana"), onEvent = {})
            SharingSection(Sharing(training = true, streaks = false, goals = true), error = null, onEvent = {})
        }
    }
}
