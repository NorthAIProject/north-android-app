package com.fernandocorreia.khepri.feature.crews.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.crews.domain.model.CrewMessage
import com.fernandocorreia.khepri.feature.crews.domain.model.Mentions
import com.fernandocorreia.khepri.feature.crews.domain.model.MessageQuote
import com.fernandocorreia.khepri.feature.crews.ui.R as CrewsR

internal val AVATAR = 36.dp

/** A message's words, with who is mentioned in the signal colour and "(edited)" after them; or that it was deleted. */
@Composable
internal fun MessageWords(message: CrewMessage, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    if (message.isDeleted) {
        Aside(stringResource(R.string.this_message_was_deleted), modifier)
    } else {
        Words(message.body, modifier, message.isEdited, maxLines)
    }
}

@Composable
internal fun Words(
    body: String,
    modifier: Modifier = Modifier,
    isEdited: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
) {
    val colors = KhepriTheme.colors
    val edited = stringResource(R.string.edited)
    val small = MaterialTheme.typography.bodySmall.fontSize
    val text = buildAnnotatedString {
        append(body)
        Mentions.runs(body).forEach {
            addStyle(SpanStyle(colors.signalText, fontWeight = FontWeight.Medium), it.first, it.last + 1)
        }
        if (isEdited) withStyle(SpanStyle(colors.mutedForeground, small)) { append(" $edited") }
    }
    Text(
        text,
        modifier,
        style = MaterialTheme.typography.bodyLarge,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** What stands in a message's place. */
@Composable
internal fun Aside(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier,
        style = MaterialTheme.typography.bodyMedium,
        fontStyle = FontStyle.Italic,
        color = KhepriTheme.colors.mutedForeground,
    )
}

/** The message a reply answers, in one line. */
@Composable
internal fun Quote(quote: MessageQuote, modifier: Modifier = Modifier) {
    val muted = KhepriTheme.colors.mutedForeground
    Row(modifier, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Icon(painterResource(CrewsR.drawable.ic_reply), null, Modifier.size(14.dp), tint = muted)
        val text = buildAnnotatedString {
            if (quote.isAvailable) {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(quote.authorName) }
                append("  ${quote.excerpt}")
            } else {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(stringResource(R.string.this_message_isnt_available))
                }
            }
        }
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Somebody's initial. It says nothing the name beside it does not. */
@Composable
internal fun Avatar(name: String, modifier: Modifier = Modifier) {
    // The circle does not grow with the text, so neither does the letter.
    val size = with(LocalDensity.current) { (AVATAR * INITIAL_SHARE).toSp() }
    Box(
        modifier
            .size(AVATAR)
            .background(KhepriTheme.colors.signal.copy(alpha = AVATAR_TINT), CircleShape)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initial(name),
            style = MaterialTheme.typography.titleSmall.copy(fontSize = size, lineHeight = 1.em),
            fontWeight = FontWeight.SemiBold,
            color = KhepriTheme.colors.signalText,
        )
    }
}

/** The first character as a person counts them: an emoji whole. */
private fun initial(name: String): String =
    if (name.isEmpty()) "?" else name.substring(0, name.offsetByCodePoints(0, 1)).uppercase()

private const val AVATAR_TINT = 0.15f
private const val INITIAL_SHARE = 0.42f
