package com.fernandocorreia.khepri.feature.settings.ui.more

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.ScreenAsk
import com.fernandocorreia.khepri.core.navigation.ui.ConsumeAsks
import com.fernandocorreia.khepri.core.ui.GroupedSection
import com.fernandocorreia.khepri.core.ui.LocalReduceMotion
import com.fernandocorreia.khepri.core.ui.NavigationRow
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.sectionTopBarColors
import kotlinx.coroutines.launch

/**
 * The More tab's root (iOS `MoreScreen`): everything that does not earn a tab, and Settings. [crewUnread] is the crews'
 * unread count, shown on the Crews row when above zero.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoreScreen(onOpen: (AppDestination) -> Unit, modifier: Modifier = Modifier, crewUnread: Int = 0) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val reduceMotion = LocalReduceMotion.current
    // The tab tapped again: back to the top, as Android tabs do. More has nothing to reload.
    ConsumeAsks(pick = { (it as? ScreenAsk.ReloadRoot)?.takeIf { ask -> ask.tab == AppTab.More } }) {
        scope.launch { if (reduceMotion) scroll.scrollTo(0) else scroll.animateScrollTo(0) }
    }
    Scaffold(
        modifier = modifier.fillMaxSize().testTag("more-screen"),
        containerColor = KhepriTheme.colors.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.more), Modifier.semantics { heading() }) },
                colors = sectionTopBarColors(),
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize()
                .padding(padding)
                .verticalScroll(scroll)
                .padding(horizontal = KhepriTheme.spacing.lg)
                .padding(top = KhepriTheme.spacing.sm, bottom = KhepriTheme.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(KhepriTheme.spacing.xl),
        ) {
            MoreGroups.forEach { group ->
                GroupedSection(header = group.header?.let { stringResource(it) }) {
                    group.rows.forEach { row ->
                        NavigationRow(
                            label = stringResource(row.title),
                            onClick = { onOpen(row.destination) },
                            icon = painterResource(row.icon),
                            badge = if (row.id == CREWS) crewUnread else 0,
                            modifier = Modifier.testTag("more-row-${row.id}"),
                        )
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun MorePreview() {
    KhepriTheme { MoreScreen(onOpen = {}, crewUnread = 2) }
}
