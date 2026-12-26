package com.fernandocorreia.khepri.feature.friends.ui.friends

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.component.Eyebrow
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.ActionRow
import com.fernandocorreia.khepri.core.ui.ControlRow
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.RowAction
import com.fernandocorreia.khepri.core.ui.groupedShape
import com.fernandocorreia.khepri.feature.friends.domain.model.ConnectionChange
import com.fernandocorreia.khepri.feature.friends.domain.model.Person
import com.fernandocorreia.khepri.feature.friends.domain.model.Profile
import com.fernandocorreia.khepri.feature.friends.ui.components.NoteRow
import com.fernandocorreia.khepri.feature.friends.ui.components.PersonLabel
import com.fernandocorreia.khepri.feature.friends.ui.components.previewAna
import com.fernandocorreia.khepri.feature.friends.ui.components.previewBo

/** A section of a lazy list drawn as one card: its title, then [items], or [empty] when there is none. */
internal fun <T> LazyListScope.section(
    name: String,
    @StringRes title: Int,
    @StringRes empty: Int,
    items: List<T>,
    key: (T) -> String,
    row: @Composable (T) -> Unit,
) {
    item(key = "$name-title", contentType = "title") { SectionTitle(stringResource(title)) }
    if (items.isEmpty()) {
        item(key = "$name-empty") { NoteRow(stringResource(empty), Modifier.clip(groupedShape(0, 0))) }
    }
    itemsIndexed(items, key = { _, item -> "$name-${key(item)}" }, contentType = { _, _ -> name }) { index, item ->
        Box(Modifier.animateItem().clip(groupedShape(index, items.lastIndex))) { row(item) }
    }
}

@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Eyebrow(
        text,
        modifier
            .padding(
                start = KhepriTheme.spacing.lg,
                top = KhepriTheme.spacing.lg,
                end = KhepriTheme.spacing.lg,
                bottom = KhepriTheme.spacing.sm,
            )
            .semantics { heading() },
    )
}

/** Somebody you follow, or who follows you: a tap opens them, [away] is the swipe, and the menu blocks them too. */
@Composable
internal fun ConnectionRow(
    person: Person,
    away: ConnectionChange,
    isChanging: Boolean,
    refusal: AppError?,
    onEvent: (FriendsEvent) -> Unit,
) {
    val awayLabel = if (away == ConnectionChange.Unfollow) R.string.unfollow else R.string.remove
    fun action(label: String, change: ConnectionChange) =
        RowAction(label, icon = null, tag = "change-${change.name.lowercase()}", destructive = true) {
            onEvent(FriendsEvent.Change(person, change))
        }
    Column {
        ActionRow(
            person.name,
            listOf(
                action(stringResource(awayLabel), away),
                action(stringResource(R.string.block), ConnectionChange.Block),
            ),
            // One person can be in both lists.
            tag = "${away.name.lowercase()}-${person.id}",
            enabled = !isChanging,
            onClick = person.handle?.let { { onEvent(FriendsEvent.Profile(it)) } },
        ) {
            PersonLabel(person)
        }
        Refusal(refusal)
    }
}

/** One action, so it is a button and not a menu. */
@Composable
internal fun BlockedRow(
    person: Person,
    isChanging: Boolean,
    refusal: AppError?,
    onEvent: (FriendsEvent) -> Unit,
) {
    val spoken = stringResource(R.string.unblock_x, person.name)
    Column {
        GroupedRow(merged = false) {
            Row(
                Modifier.weight(1f).semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PersonLabel(person)
            }
            TextButton(
                onClick = { onEvent(FriendsEvent.Change(person, ConnectionChange.Unblock)) },
                enabled = !isChanging,
                modifier = Modifier.testTag("unblock-${person.id}").semantics { contentDescription = spoken },
            ) {
                Text(stringResource(R.string.unblock))
            }
        }
        Refusal(refusal)
    }
}

@Composable
private fun Refusal(error: AppError?) {
    error?.let { ControlRow { ErrorLine(it, "person-error") } }
}

@Preview
@Composable
private fun PeoplePreview() {
    KhepriTheme {
        Column {
            ConnectionRow(previewAna, ConnectionChange.Unfollow, isChanging = false, refusal = null, onEvent = {})
            BlockedRow(previewBo, isChanging = false, refusal = null, onEvent = {})
        }
    }
}
