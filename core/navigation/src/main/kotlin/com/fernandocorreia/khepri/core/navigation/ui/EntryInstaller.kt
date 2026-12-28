package com.fernandocorreia.khepri.core.navigation.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.SettingsPageId
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.contentKey

/** Contributes a feature's screens to every tab. Multibound with Hilt; route keys live in `:core:navigation`. */
public interface EntryInstaller {
    public fun EntryProviderScope<Route>.install() {}

    /**
     * The tab roots this feature draws. `Route.TabRoot` is one route for all five tabs, so `TabHost` registers it and
     * shows the root for its tab from here; never register `Route.TabRoot` in [install].
     */
    public val roots: Map<AppTab, @Composable () -> Unit>
        get() = emptyMap()

    /**
     * More's sections this feature draws, by web name (`check-ins`). `Route.Section` is one route for every section, so
     * `TabHost` registers it and shows the section from here; never register `Route.Section` in [install].
     */
    public val sections: Map<String, @Composable () -> Unit>
        get() = emptyMap()

    /**
     * Settings' pages this feature draws. `Route.SettingsPage` is one route for every page, so `TabHost` registers it
     * and shows the page from here, and a page not built yet lands on `unported`; never register `Route.SettingsPage`
     * in [install].
     */
    public val settingsPages: Map<SettingsPageId, @Composable () -> Unit>
        get() = emptyMap()

    /**
     * What this feature floats over a tab's root, at the bottom end: the coach's orb on Today. It goes while a screen
     * is pushed over the root. The root leaves [FloatClearance] under its last row. It is drawn beside the tab's stack,
     * so its ViewModels are the [shell]'s, not the root's.
     */
    public val floats: Map<AppTab, @Composable () -> Unit>
        get() = emptyMap()

    /**
     * What this feature shows at the top of a tab's root that another feature draws: the awards on Progress. The root
     * places it above its first row with [TabHeader], so it scrolls with the rows and its ViewModels are the root's.
     */
    public val headers: Map<AppTab, @Composable () -> Unit>
        get() = emptyMap()

    /**
     * Wraps the signed-in app, tab bar included, for a feature that draws over all of it (the quick coach). `place` is
     * what the person is looking at, sheets aside. One feature at most.
     */
    public val shell: (@Composable (place: Route, content: @Composable () -> Unit) -> Unit)?
        get() = null

    /**
     * Drawn over all of the signed-in app, in a window of its own, by a feature that knows when it has something to
     * show there (an award just earned). `isFree` is false while something else holds the person: a sheet route, a
     * full-screen one, the guided tour or the consent question. A sheet a screen holds in its own state is not known
     * here, and the cover can come up over it. One feature at most.
     */
    public val cover: (@Composable (isFree: Boolean) -> Unit)?
        get() = null
}

/** Lets a tab root's last row scroll clear of what floats over it (iOS `orbClearance`). */
public val FloatClearance: Dp = 88.dp

/** Where [tab]'s root shows what another feature heads it with; nothing when none does. */
@Composable
public fun TabHeader(tab: AppTab) {
    LocalTabHeaders.current[tab]?.invoke()
}

internal val LocalTabHeaders = staticCompositionLocalOf<Map<AppTab, @Composable () -> Unit>> { emptyMap() }

/**
 * Registers a screen for [T] under [contentKey], as a bottom sheet when [T] is a [Sheet]; a sheet names itself to
 * TalkBack with [sheetTitle] as it opens.
 */
public inline fun <reified T : Route> EntryProviderScope<Route>.screen(
    @StringRes sheetTitle: Int? = null,
    noinline content: @Composable (T) -> Unit,
) {
    entry<T>(
        clazzContentKey = { it.contentKey() },
        metadata =
            if (Sheet::class.java.isAssignableFrom(T::class.java)) BottomSheetSceneStrategy.bottomSheet(sheetTitle)
            else emptyMap(),
        content = content,
    )
}
