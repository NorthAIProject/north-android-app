package com.fernandocorreia.khepri.feature.workout.ui.navigation

import com.fernandocorreia.khepri.core.common.AccountScope
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.feature.workout.domain.WorkoutHolder
import com.fernandocorreia.khepri.feature.workout.domain.session.WorkoutPresence
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Each time someone is signed in, launch included, the workout a killed app left under way opens over whatever shows
 * (iOS `WorkoutSession.restored`). Built when the app is first in front, or by the workout's service when Android
 * starts that again after a kill; not by a process that only syncs.
 */
@Singleton
class WorkoutReturn
@Inject
constructor(
    private val holder: WorkoutHolder,
    private val navigator: Navigator,
    presence: WorkoutPresence,
    signedIn: SignedInState,
    @AccountScope private val account: CoroutineScope,
    @ApplicationScope scope: CoroutineScope,
) {
    init {
        // What a killed app left in the shade. A workout still under way puts its own back.
        presence.end()
        scope.launch { signedIn.account.collect { id -> if (id != null) account.launch { open() } } }
    }

    /** The app is in front again. */
    fun onForeground() {
        holder.onForeground()
    }

    private suspend fun open() {
        holder.restore()
        if (holder.session.value?.workout?.value?.isOver == false) navigator.push(Route.Workout)
    }
}
