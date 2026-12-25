package com.fernandocorreia.khepri.feature.reviews.ui.recap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.ErrorLine
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.reviews.ui.R as ReviewsR

/** The recap's one action, out of the app or to the friends feed, and what became of the post. */
@Composable
internal fun ShareBar(
    post: RecapPost,
    isPosting: Boolean,
    onShare: () -> Unit,
    onPost: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = KhepriTheme.spacing.lg, vertical = KhepriTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (post) {
            RecapPost.Posted -> Note(stringResource(R.string.posted_to_your_friends_feed))
            RecapPost.Hidden -> Note(stringResource(R.string.posted_but_only_you_can_see_it))
            is RecapPost.Failed -> ErrorLine(post.error, "recap-post-error")
            RecapPost.None,
            RecapPost.Running -> Unit
        }
        var isOpen by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxWidth()) {
            ProminentButton(
                stringResource(R.string.share_recap),
                { isOpen = true },
                Modifier.fillMaxWidth().testTag("recap-share"),
                loading = isPosting,
            )
            ShareMenu(isOpen, { isOpen = false }, onShare, onPost)
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ShareMenu(isOpen: Boolean, onClose: () -> Unit, onShare: () -> Unit, onPost: () -> Unit) {
    DropdownMenu(
        isOpen,
        onClose,
        // A menu is its own window: the activity's resource-id switch does not reach it.
        Modifier.semantics { testTagsAsResourceId = true },
        containerColor = KhepriTheme.colors.surface,
    ) {
        Choice(stringResource(R.string.share_2), ReviewsR.drawable.ic_share, "recap-share-out") {
            onClose()
            onShare()
        }
        Choice(stringResource(R.string.post_to_friends), ReviewsR.drawable.ic_friends, "recap-post") {
            onClose()
            onPost()
        }
    }
}

@Composable
private fun Choice(text: String, icon: Int, tag: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
        onClick = onClick,
        modifier = Modifier.testTag(tag),
        leadingIcon = { Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp)) },
    )
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("recap-note"),
        KhepriTheme.colors.mutedForeground,
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center,
    )
}
