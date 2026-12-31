package com.fernandocorreia.khepri.core.navigation.ui

import androidx.annotation.StringRes
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import kotlin.coroutines.cancellation.CancellationException

/**
 * Shows the top entry in a modal bottom sheet over the entries below it, when the entry asks for it. The sheet opens
 * fully, as an iOS sheet, on the screens' background colour, and sets `testTagsAsResourceId` again: it is its own
 * window. It names itself to TalkBack with the entry's pane title, in place of Material's "Bottom sheet". Popped by
 * state (a Done button, a saved form), it slides away before it leaves, even when a drag, a scrim tap or Back takes it
 * on the way; Back and swipe-down hide it first and then pop. Once it is leaving, a dismiss pops nothing more, and the
 * same sheet opened again while it slides comes back up. Its content can keep it from being dismissed ([HoldSheet]),
 * and it waits undrawn under a question that covers the app ([SheetsUnderQuestion]).
 */
public class BottomSheetSceneStrategy<T : Any> : SceneStrategy<T> {
    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? {
        val last = entries.lastOrNull()
        if (last?.metadata?.get(KEY) != true) return null
        val below = entries.dropLast(1)
        return BottomSheetScene(last.contentKey, below, below, last, onBack)
    }

    public companion object {
        private const val KEY = "bottom-sheet"

        private const val PANE_TITLE = "bottom-sheet-pane-title"

        /** Metadata for an entry shown as a sheet, which TalkBack announces as [paneTitle] when it opens. */
        public fun bottomSheet(@StringRes paneTitle: Int? = null): Map<String, Any> =
            if (paneTitle == null) mapOf(KEY to true) else mapOf(KEY to true, PANE_TITLE to paneTitle)

        internal fun paneTitle(metadata: Map<String, Any>): Int? = metadata[PANE_TITLE] as? Int
    }
}

@OptIn(ExperimentalMaterial3Api::class)
private class BottomSheetScene<T : Any>(
    override val key: Any,
    override val previousEntries: List<NavEntry<T>>,
    override val overlaidEntries: List<NavEntry<T>>,
    private val entry: NavEntry<T>,
    private val onBack: () -> Unit,
) : OverlayScene<T> {
    override val entries: List<NavEntry<T>> = listOf(entry)

    /** The composed sheet's state. `NavDisplay` composes and removes the same instance, so [onRemove] finds it. */
    private var sheetState: SheetState? = null

    /** True while [onRemove] runs: the entry has left, so a dismiss now would pop the screen below it. */
    private var removing = false

    /**
     * Bumped when a removal is called off: the same sheet is back on the stack, and `NavDisplay` keeps this instance
     * instead of composing the new one, so this one shows itself again.
     */
    private var returns by mutableIntStateOf(0)

    override val content: @Composable () -> Unit = { if (!LocalSheetsWait.current) Sheet() }

    @Composable
    private fun Sheet() {
        val hold = remember { mutableStateOf(false) }
        // A swipe already under way when the hold begins comes back up.
        val veto = remember { { value: SheetValue -> value != SheetValue.Hidden || removing || !hold.value } }
        val state = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = veto)
        DisposableEffect(state) {
            sheetState = state
            // Gone from the screen, it has nothing to slide away.
            onDispose { sheetState = null }
        }
        LaunchedEffect(returns) { if (returns > 0) state.show() }
        val title = BottomSheetSceneStrategy.paneTitle(entry.metadata)?.let { stringResource(it) }
        ModalBottomSheet(
            onDismissRequest = { if (!removing && !hold.value) onBack() },
            modifier =
                Modifier.semantics {
                    testTagsAsResourceId = true
                    if (title != null) paneTitle = title
                },
            sheetState = state,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            sheetGesturesEnabled = !hold.value,
            // Back stays Material's to dismiss with: HoldSheet's own handler, registered later, takes it first.
            properties = ModalBottomSheetProperties(shouldDismissOnClickOutside = !hold.value),
        ) {
            CompositionLocalProvider(LocalSheetHold provides hold) { entry.Content() }
        }
    }

    /**
     * Called once the entry has left the stack; the sheet stays composed until it has slid away. Cancelled when the
     * same sheet is opened again before it has.
     */
    override suspend fun onRemove() {
        removing = true
        try {
            sheetState?.hideFully()
        } catch (calledOff: CancellationException) {
            removing = false
            returns++
            throw calledOff
        }
    }

    override fun equals(other: Any?): Boolean =
        other is BottomSheetScene<*> &&
            key == other.key &&
            entry == other.entry &&
            previousEntries == other.previousEntries

    override fun hashCode(): Int = (key.hashCode() * HASH + entry.hashCode()) * HASH + previousEntries.hashCode()

    private companion object {
        const val HASH = 31
    }
}
