package com.fernandocorreia.khepri.shortcuts

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import androidx.annotation.DrawableRes
import com.fernandocorreia.khepri.R
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.RecentExercise
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.ui.R as UiR
import com.fernandocorreia.khepri.core.ui.inAppLanguage
import com.fernandocorreia.khepri.shortcuts.ShortcutIntent.Place
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * What a long press on the app's icon offers (iOS `KhepriShortcuts`), while somebody is signed in: four that are always
 * there, and the exercise opened last. Made here and not in a file, which would know neither the app's own language
 * before Android 13 nor the package name of a local build. One the person keeps on the home screen cannot be taken
 * away, only turned off.
 */
@Singleton
class LauncherShortcuts
@Inject
constructor(
    @ApplicationContext private val context: Context,
    // The session holds the cleaners, this one too.
    private val signedIn: Provider<SignedInState>,
    private val dispatchers: DispatcherProvider,
    @ApplicationScope private val scope: CoroutineScope,
) : RecentExercise, SignOutCleaner {
    private val manager = context.getSystemService(ShortcutManager::class.java)
    private val turn = Mutex()

    /** At a sign-in. Their words are written down when they are made. */
    suspend fun offer() = change { add(context.inAppLanguage()) }

    /** In the language of [activity], which is made again when that changes. */
    fun offerIn(activity: Context) {
        scope.launch { change { add(activity) } }
    }

    override suspend fun opened(slug: String, name: String) = change {
        if (!isSignedIn()) return@change
        val id = EXERCISE + slug
        val intent = ShortcutIntent.to(context, Place.Exercise, slug)
        manager.removeDynamicShortcuts(
            manager.dynamicShortcuts.map { it.id }.filter { it.startsWith(EXERCISE) && it != id }
        )
        manager.addDynamicShortcuts(listOf(shortcut(id, name, R.drawable.shortcut_workout, LAST, intent)))
    }

    /** Also for a process that ended in the middle of a sign-out. */
    suspend fun clear() = change {
        manager.removeAllDynamicShortcuts()
        manager.disableShortcuts(
            manager.pinnedShortcuts.map { it.id },
            context.inAppLanguage().getString(UiR.string.open_rumosol_to_sign_in),
        )
    }

    override suspend fun afterLogout(reason: SignOutReason) = clear()

    private fun add(words: Context) {
        if (!isSignedIn()) return
        manager.enableShortcuts(manager.pinnedShortcuts.map { it.id })
        manager.addDynamicShortcuts(always(words))
    }

    private fun isSignedIn() = signedIn.get().account.value != null

    private fun always(words: Context): List<ShortcutInfo> =
        listOf(
                Triple(UiR.string.capture, R.drawable.shortcut_capture, ShortcutIntent.to(context, Place.Capture)),
                Triple(UiR.string.check_in_2, R.drawable.shortcut_check_in, ShortcutIntent.to(context, Place.CheckIn)),
                Triple(
                    UiR.string.start_workout,
                    R.drawable.shortcut_workout,
                    ShortcutIntent.to(context, Place.Workout),
                ),
                Triple(UiR.string.log_water, R.drawable.shortcut_water, LogWaterActivity.intent(context)),
            )
            .mapIndexed { rank, (label, icon, intent) ->
                shortcut(ids[rank], words.getString(label), icon, rank, intent)
            }

    private fun shortcut(id: String, label: String, @DrawableRes icon: Int, rank: Int, intent: Intent): ShortcutInfo =
        ShortcutInfo.Builder(context, id)
            .setShortLabel(label)
            .setLongLabel(label)
            .setIcon(Icon.createWithResource(context, icon))
            .setRank(rank)
            .setIntent(intent)
            .build()

    /** One at a time, off the main thread: the system writes them to disk, and a sign-out must not be overtaken. */
    private suspend fun change(work: () -> Unit) = withContext(dispatchers.io) { turn.withLock { work() } }

    private companion object {
        val ids = listOf("capture", "check-in", "workout", "water")
        const val EXERCISE = "exercise-"
        const val LAST = 4
    }
}
