package com.fernandocorreia.khepri.session

import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.SignOutAction
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.session.SessionManager
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** [SignOutAction] for the person's own sign-out: the server steps, then the local one. */
internal class ExplicitSignOut
@Inject
constructor(private val session: SessionManager, @ApplicationScope private val scope: CoroutineScope) : SignOutAction {
    override fun signOut() {
        scope.launch { session.signOut(SignOutReason.Explicit) }
    }
}
