package com.fernandocorreia.khepri.core.navigation.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Route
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
}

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
