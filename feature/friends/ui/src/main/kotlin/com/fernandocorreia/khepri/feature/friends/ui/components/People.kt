package com.fernandocorreia.khepri.feature.friends.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.GroupedRow
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.shareText
import com.fernandocorreia.khepri.feature.friends.domain.model.Person
import com.fernandocorreia.khepri.feature.friends.ui.R as FriendsR

/** The first letters of somebody's first two names, in a circle. TalkBack reads the name beside it. */
@Composable
internal fun Initials(name: String, modifier: Modifier = Modifier, size: Dp = 36.dp, letters: Int = 2) {
    val text = initials(name, letters)
    Box(
        modifier.size(size).background(KhepriTheme.colors.muted, CircleShape).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        // Drawn at the circle's own size, whatever the size of the text beside it.
        val textSize = with(LocalDensity.current) { (size / LETTERS_IN_CIRCLE).toSp() }
        Text(text, fontSize = textSize, lineHeight = textSize, fontWeight = FontWeight.Medium)
    }
}

internal fun initials(name: String, letters: Int): String =
    name
        .split(' ')
        .filter { it.isNotEmpty() }
        .take(letters)
        .joinToString("") { it.substring(0, it.offsetByCodePoints(0, 1)) }
        .uppercase()
        .ifEmpty { "?" }

/** Somebody's initials, name and handle, for a row. */
@Composable
internal fun RowScope.PersonLabel(person: Person) {
    Initials(person.name)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(person.name, style = MaterialTheme.typography.bodyLarge)
        Text(
            person.handle?.let(::atHandle) ?: stringResource(R.string.no_handle),
            style = MaterialTheme.typography.bodySmall,
            color = KhepriTheme.colors.mutedForeground,
        )
    }
}

internal fun atHandle(handle: String) = "@$handle"

/** A row that only says something: a list with nothing in it, a thing kept private. */
@Composable
internal fun NoteRow(text: String, modifier: Modifier = Modifier) {
    GroupedRow(modifier) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = KhepriTheme.colors.mutedForeground)
    }
}

/** Your invite link, for the system's share sheet. */
@Composable
internal fun ShareInviteRow(url: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val message = stringResource(R.string.join_me_on_rumosol)
    NavigationRow(
        stringResource(R.string.share_your_invite_link),
        onClick = { context.shareText("$message\n$url") },
        modifier = modifier.testTag("share-invite"),
        icon = painterResource(FriendsR.drawable.ic_share),
        chevron = false,
    )
}

private const val LETTERS_IN_CIRCLE = 2.6f

@Preview
@Composable
private fun PersonPreview() {
    KhepriTheme { GroupedRow { PersonLabel(Person("a", "Ana Maria Reis", "ana_runs")) } }
}
