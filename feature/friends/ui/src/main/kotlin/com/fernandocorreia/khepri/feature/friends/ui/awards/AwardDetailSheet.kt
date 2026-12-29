package com.fernandocorreia.khepri.feature.friends.ui.awards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fernandocorreia.khepri.core.designsystem.component.ProminentButton
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.ui.hideFully
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.abbreviatedDate
import com.fernandocorreia.khepri.core.ui.groupedText
import com.fernandocorreia.khepri.feature.friends.domain.model.Award
import com.fernandocorreia.khepri.feature.friends.ui.components.ProgressLine
import java.time.ZoneId
import java.time.ZoneOffset

/** [award] large, over the screen it was tapped on. It slides away before it leaves, closed by state. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AwardDetailSheet(award: Award?, zone: ZoneId, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    var last by remember { mutableStateOf<Award?>(null) }
    LaunchedEffect(award == null) { if (award == null) sheetState.hideFully().also { last = null } }
    if (award != null) last = award
    val shown = award ?: last ?: return
    ModalBottomSheet(
        onDismissRequest = onClose,
        modifier =
            modifier.semantics {
                testTagsAsResourceId = true
                paneTitle = shown.name
            },
        sheetState = sheetState,
        containerColor = KhepriTheme.colors.card,
        contentColor = KhepriTheme.colors.cardForeground,
    ) {
        AwardDetail(shown, zone, onClose)
    }
}

/** What it is for, and when it was earned or how far along it is. */
@Composable
internal fun AwardDetail(award: Award, zone: ZoneId, onDone: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .testTag("award-sheet")
            .verticalScroll(rememberScrollState())
            .padding(horizontal = KhepriTheme.spacing.lg)
            .padding(bottom = KhepriTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AwardCoin(award, 160.dp)
        Text(
            award.name,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Muted(award.description)
        val earnedAt = award.earnedAt
        if (earnedAt != null) {
            Text(
                stringResource(R.string.earned_x, abbreviatedDate(earnedAt, zone)),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        } else {
            ProgressLine(award.fraction, Modifier.padding(horizontal = KhepriTheme.spacing.xxl))
            Muted(groupedText(R.string.x_of_x, award.progress, award.target))
        }
        award.rarity?.let { Muted(stringResource(R.string.earned_by_x_of_rumosol_members, it)) }
        ProminentButton(stringResource(R.string.done), onDone, Modifier.testTag("award-done"))
    }
}

@Composable
private fun Muted(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = KhepriTheme.colors.mutedForeground,
        textAlign = TextAlign.Center,
    )
}

@Preview
@Composable
private fun AwardDetailPreview() {
    KhepriTheme { AwardDetail(previewFirstWorkout, ZoneOffset.UTC, onDone = {}) }
}
