package com.fernandocorreia.khepri.shell

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fernandocorreia.khepri.R as AppR
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.NavigationState
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.tour.GuidedTour
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.TabHost
import com.fernandocorreia.khepri.core.ui.CountBadge
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.ShrinkingText

/**
 * iOS `MainTabView`: five tabs, one stack each. The bar hides under a full-screen route. The selected tab's icon is
 * filled, as Android bars do. The insets the scaffold pads are consumed, so a screen's `imePadding` adds only what the
 * keyboard covers beyond the bar, and a top app bar inside does not pad the status bar again. The guided tour draws
 * over the whole of it, tab bar and quick coach included, unless the consent question [covered] it. [unread] is the
 * crews' count, on More.
 */
@Composable
internal fun MainTabs(
    state: NavigationState,
    installers: Set<EntryInstaller>,
    tour: GuidedTour,
    covered: Boolean,
    modifier: Modifier = Modifier,
    unread: Int = 0,
) {
    GuidedTourHost(
        tour = tour,
        selected = state.selected,
        atRoot = state.stack(state.selected).size == 1,
        covered = covered,
        onSelect = state::select,
        modifier = modifier,
    ) {
        InShell(state.place, installers) {
            Scaffold(
                containerColor = KhepriTheme.colors.background,
                bottomBar = { if (!state.hidesTabBar) TabBar(state.selected, onSelect = state::select, unread) },
            ) { padding ->
                Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
                    TabHost(state, installers, unported = { route -> PlaceholderScreen(route) })
                }
            }
        }
    }
    Cover(installers, isFree = !covered && tour.isOver() && !state.holdsThePerson())
}

/** The one feature's window over all of it. */
@Composable
private fun Cover(installers: Set<EntryInstaller>, isFree: Boolean) {
    val covers = remember(installers) { installers.mapNotNull { it.cover } }
    check(covers.size <= 1) { "Two features cover the whole app" }
    covers.firstOrNull()?.invoke(isFree)
}

@Composable
private fun GuidedTour.isOver(): Boolean {
    val isFinished by finished.collectAsStateWithLifecycle()
    val step by current.collectAsStateWithLifecycle()
    return isFinished && step == null
}

private fun NavigationState.holdsThePerson() = suspended || hidesTabBar || stack(selected).last() is Sheet

/** [content] inside the one feature's shell that draws over all of it, under the tour. */
@Composable
private fun InShell(place: Route, installers: Set<EntryInstaller>, content: @Composable () -> Unit) {
    val shells = remember(installers) { installers.mapNotNull { it.shell } }
    check(shells.size <= 1) { "Two features draw over the whole app" }
    val shell = shells.firstOrNull()
    if (shell == null) content() else shell(place, content)
}

@Composable
internal fun TabBar(selected: AppTab, onSelect: (AppTab) -> Unit, unread: Int = 0) {
    val waiting = if (unread > 0) stringResource(R.string.x_unread, unread) else null
    NavigationBar(containerColor = KhepriTheme.colors.card) {
        AppTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                // Decorative: the label names the tab.
                icon = {
                    BadgedBox(badge = { if (tab == AppTab.More && unread > 0) UnreadBadge(unread) }) {
                        Icon(painterResource(tab.icon(tab == selected)), contentDescription = null)
                    }
                },
                label = { TabLabel(stringResource(tab.label())) },
                modifier =
                    Modifier.testTag("tab-${tab.name.lowercase()}").semantics {
                        if (tab == AppTab.More && waiting != null) stateDescription = waiting
                    },
            )
        }
    }
}

/** A long number moves inwards: More is the last tab, and it would touch the edge of the screen. */
@Composable
private fun UnreadBadge(unread: Int) =
    CountBadge(unread, if (unread >= LONG_COUNT) Modifier.offset(x = (-8).dp) else Modifier)

/** One line at any font size: a fifth of the bar is all it has, so it grows less than the rest of the app. */
@Composable
private fun TabLabel(text: String) {
    val density = LocalDensity.current
    val capped = Density(density.density, density.fontScale.coerceAtMost(LABEL_MAX_FONT_SCALE))
    CompositionLocalProvider(LocalDensity provides capped) {
        ShrinkingText(text, style = LocalTextStyle.current, fontWeight = null)
    }
}

private const val LABEL_MAX_FONT_SCALE = 1.3f
private const val LONG_COUNT = 100

/** Material Symbols for iOS's SF Symbols; `trending_up` has no filled form. */
@DrawableRes
private fun AppTab.icon(selected: Boolean): Int =
    when (this) {
        AppTab.Today -> if (selected) AppR.drawable.ic_tab_today_selected else AppR.drawable.ic_tab_today
        AppTab.Coach -> if (selected) AppR.drawable.ic_tab_coach_selected else AppR.drawable.ic_tab_coach
        AppTab.Training -> if (selected) AppR.drawable.ic_tab_training_selected else AppR.drawable.ic_tab_training
        AppTab.Progress -> AppR.drawable.ic_tab_progress
        AppTab.More -> if (selected) AppR.drawable.ic_tab_more_selected else AppR.drawable.ic_tab_more
    }

internal fun AppTab.label(): Int =
    when (this) {
        AppTab.Today -> R.string.today
        AppTab.Coach -> R.string.coach
        AppTab.Training -> R.string.training
        AppTab.Progress -> R.string.progress
        AppTab.More -> R.string.more
    }
