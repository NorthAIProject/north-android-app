package com.fernandocorreia.khepri.feature.settings.ui.connections

import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentActivity
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentConnections
import com.fernandocorreia.khepri.feature.settings.domain.model.AgentKind
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarConnection
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarLink
import com.fernandocorreia.khepri.feature.settings.domain.model.CalendarSettings
import com.fernandocorreia.khepri.feature.settings.domain.model.CreatedAgent
import com.fernandocorreia.khepri.feature.settings.domain.model.StravaStatus
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramCode
import com.fernandocorreia.khepri.feature.settings.domain.model.TelegramSettings
import com.fernandocorreia.khepri.feature.settings.domain.repository.AgentsRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.CalendarRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.StravaRepository
import com.fernandocorreia.khepri.feature.settings.domain.repository.TelegramRepository
import kotlinx.coroutines.CompletableDeferred

internal class FakeConnections : AgentsRepository, TelegramRepository, CalendarRepository {
    var agents: AgentConnections = previewAgents
    var activity: List<AgentActivity> = previewActivity
    var telegram: TelegramSettings = previewTelegram
    var code: TelegramCode = TelegramCode("ABC123", "https://t.me/khepri_bot?start=ABC123")
    var calendar: CalendarSettings = previewCalendar
    var failure: Outcome.Err? = null
    var saveFailure: Outcome.Err? = null
    var gate: CompletableDeferred<Unit>? = null
    var loads = 0
    val sent = mutableListOf<Any>()

    private fun <T> load(value: () -> T): Outcome<T> {
        loads++
        return failure ?: Outcome.Ok(value())
    }

    private suspend fun <T> answer(request: Any, stored: () -> T): Outcome<T> {
        sent += request
        gate?.await()
        return saveFailure ?: Outcome.Ok(stored())
    }

    override suspend fun connections(): Outcome<AgentConnections> = load { agents }

    override suspend fun create(name: String, kind: AgentKind): Outcome<CreatedAgent> =
        answer("create:$name:${kind.wire}") { previewCreated }

    override suspend fun revoke(id: String): Outcome<Unit> =
        answer("revoke:$id") { agents = agents.copy(connections = agents.connections.filterNot { it.id == id }) }

    override suspend fun activity(): Outcome<List<AgentActivity>> = load { activity }

    override suspend fun telegram(): Outcome<TelegramSettings> = load { telegram }

    override suspend fun issueCode(): Outcome<TelegramCode> = answer("code") { code }

    override suspend fun unlink(): Outcome<Unit> = answer("unlink") { telegram = telegram.copy(linked = false) }

    override suspend fun calendar(): Outcome<CalendarSettings> = load { calendar }

    override suspend fun connect(link: CalendarLink): Outcome<CalendarSettings> =
        answer("connect:${link.endpoint}:${link.token}") {
            calendar = calendar.copy(connected = CalendarConnection(link.endpoint, "ok"))
            calendar
        }

    override suspend fun disconnect(): Outcome<Unit> =
        answer("disconnect") { calendar = calendar.copy(connected = null) }
}

internal const val STRAVA_SIGN_IN = "https://www.strava.com/oauth/authorize?client_id=123&state=abc"

/**
 * Writes answer without changing [status]: each test says what the server reads next. [gate] holds loads, [connecting]
 * Connect.
 */
internal class FakeStrava : StravaRepository {
    var status: StravaStatus = previewStrava
    var failure: Outcome.Err? = null
    var saveFailure: Outcome.Err? = null
    var gate: CompletableDeferred<Unit>? = null
    var connecting: CompletableDeferred<Unit>? = null
    val sent = mutableListOf<String>()

    private fun <T> answer(request: String, value: T): Outcome<T> {
        sent += request
        return saveFailure ?: Outcome.Ok(value)
    }

    override suspend fun strava(): Outcome<StravaStatus> {
        gate?.await()
        return failure ?: Outcome.Ok(status)
    }

    override suspend fun authorizeUrl(): Outcome<String> {
        connecting?.await()
        return answer("connect", STRAVA_SIGN_IN)
    }

    override suspend fun sync(): Outcome<Unit> = answer("sync", Unit)

    override suspend fun disconnect(): Outcome<Unit> = answer("disconnect", Unit)
}
