package com.fernandocorreia.khepri.session

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.HealthConnection
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.common.WorkoutReminders
import com.fernandocorreia.khepri.core.network.multipart.PhotoLeftovers
import com.fernandocorreia.khepri.core.session.AppPhase
import com.fernandocorreia.khepri.core.session.SessionManager
import com.fernandocorreia.khepri.feature.crews.ui.navigation.WaitingCrewLink
import com.fernandocorreia.khepri.feature.friends.domain.AwardsCenter
import com.fernandocorreia.khepri.feature.friends.ui.navigation.PendingInvite
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetUpkeep
import com.fernandocorreia.khepri.feature.workout.ui.navigation.WorkoutReturn
import com.fernandocorreia.khepri.shortcuts.LauncherShortcuts
import javax.inject.Inject
import javax.inject.Provider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * Starts the session at launch, and while it is `Locked` retries each time the app comes forward, the way iOS retries
 * when protected data becomes available. (The app is not direct-boot aware, so it never runs before the first unlock.)
 *
 * It also builds [PendingInvite], so a friend's link tapped before there was an account counts.
 *
 * It has [LauncherShortcuts] offer theirs to who is signed in.
 *
 * It has [WidgetUpkeep] draw the widgets when somebody signs in or out, and read them again after a write and when the
 * app is left.
 *
 * The rest waits until the app is first in front, because the system also starts the process by itself, for the health
 * sync: it builds [WorkoutReturn], so a workout left under way opens as soon as its account is signed in; it has
 * [AwardsCenter] ask what was earned at sign-in, after a write and each time the app comes forward; it has
 * [HealthConnection] send what is new at sign-in and each time the app comes forward; it has [WaitingCrewLink] ask
 * again about a crew's link nobody answered; it has [WorkoutReminders] set its alarm again each time the app comes
 * forward, since a forced stop takes it away; and it clears the photos an earlier process left in the cache.
 */
class SessionLifecycle
@Inject
constructor(
    private val manager: SessionManager,
    private val workouts: Provider<WorkoutReturn>,
    private val invites: PendingInvite,
    private val awards: AwardsCenter,
    private val health: HealthConnection,
    private val crewLink: WaitingCrewLink,
    private val reminders: WorkoutReminders,
    private val widgets: WidgetUpkeep,
    private val shortcuts: LauncherShortcuts,
    private val signedIn: SignedInState,
    private val leftovers: Provider<PhotoLeftovers>,
    @ApplicationScope private val scope: CoroutineScope,
) {
    fun install() {
        scope.launch { manager.start() }
        // A process that ended in the middle of a sign-out leaves reminders behind, which a restart would set again.
        scope.launch { manager.phase.filter { it == AppPhase.SignedOut }.collect { reminders.keepFor(null) } }
        scope.launch { manager.phase.filter { it == AppPhase.SignedOut }.collect { shortcuts.clear() } }
        scope.launch { signedIn.account.filterNotNull().collect { reminders.keepFor(it) } }
        scope.launch { signedIn.account.filterNotNull().collect { shortcuts.offer() } }
        scope.launch { widgets.follow() }
        ProcessLifecycleOwner.get()
            .lifecycle
            .addObserver(
                object : DefaultLifecycleObserver {
                    private var isOpened = false

                    override fun onStart(owner: LifecycleOwner) {
                        if (!isOpened) opened()
                        isOpened = true
                        retryIfLocked()
                        workouts.get().onForeground()
                        invites.redeem()
                        awards.refresh()
                        health.refresh()
                        scope.launch { reminders.settle() }
                    }

                    override fun onStop(owner: LifecycleOwner) {
                        scope.launch { widgets.refresh() }
                    }
                }
            )
    }

    private fun opened() {
        scope.launch { leftovers.get().clear() }
        scope.launch { awards.watch() }
        scope.launch { crewLink.watch() }
        scope.launch { signedIn.account.filterNotNull().collect { health.refresh() } }
    }

    private fun retryIfLocked() {
        if (manager.phase.value == AppPhase.Locked) scope.launch { manager.retry() }
    }
}
