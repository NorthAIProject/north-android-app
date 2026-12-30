package com.fernandocorreia.khepri.feature.settings.ui.connections

import com.fernandocorreia.khepri.core.common.HealthAccess
import com.fernandocorreia.khepri.core.common.HealthAvailability
import com.fernandocorreia.khepri.core.common.HealthConnection
import com.fernandocorreia.khepri.core.common.HealthLink
import com.fernandocorreia.khepri.core.common.HealthSyncEnd
import com.fernandocorreia.khepri.core.common.HealthSyncReport
import com.fernandocorreia.khepri.core.model.Outcome
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Health Connect as the page sees it: [allowed] is what the person would allow on the system's screen. */
internal class FakeHealthConnection(private val now: Instant) : HealthConnection {
    override var availability = HealthAvailability.Available
    override val link = MutableStateFlow(HealthLink())
    var allowed = true
    var newKinds = false
    var failure: Outcome.Err? = null

    /** Holds a sync until it completes. */
    var gate: CompletableDeferred<Unit>? = null
    val calls = mutableListOf<String>()

    override suspend fun access() = Outcome.Ok(HealthAccess(allowed, newKinds))

    override fun wanted() = setOf("steps", "sleep")

    override suspend fun answered(switchOn: Boolean): Outcome<Boolean> {
        check(switchOn) { "the page says it syncs" }
        calls += "answered"
        newKinds = false
        if (allowed) link.update { it.copy(enabled = true) }
        return Outcome.Ok(allowed)
    }

    override suspend fun askInOnboarding() = error("the wizard's to call")

    override suspend fun answeredInOnboarding(userId: String) = error("the wizard's to call")

    override suspend fun sync(): Outcome<HealthSyncEnd> {
        calls += "sync"
        gate?.await()
        if (failure == null && allowed) {
            link.update { it.copy(lastSync = HealthSyncReport(now, readings = 1, workouts = 0)) }
        }
        return failure ?: Outcome.Ok(if (allowed) HealthSyncEnd.Done else HealthSyncEnd.NothingAllowed)
    }

    override fun refresh() = error("not the page's to call")

    override suspend fun stop(): Outcome<Unit> {
        calls += "stop"
        link.update { it.copy(enabled = false) }
        return Outcome.Ok(Unit)
    }

    override suspend fun stopAndDelete(): Outcome<Unit> {
        calls += "delete"
        failure?.let {
            return it
        }
        link.value = HealthLink()
        return Outcome.Ok(Unit)
    }
}
