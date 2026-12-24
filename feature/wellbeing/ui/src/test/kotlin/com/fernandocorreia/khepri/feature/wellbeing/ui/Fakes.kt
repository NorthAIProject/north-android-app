package com.fernandocorreia.khepri.feature.wellbeing.ui

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.PickedFile
import com.fernandocorreia.khepri.core.navigation.AppDestination
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.testing.FakeDataChangeBus
import com.fernandocorreia.khepri.core.testing.MainDispatcherExtension
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Care
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.CareChange
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.DocumentText
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Journal
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Library
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.SearchHit
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.CareRepository
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.JournalRepository
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.KnowledgeRepository
import com.fernandocorreia.khepri.feature.wellbeing.ui.care.previewCare
import com.fernandocorreia.khepri.feature.wellbeing.ui.journal.previewJournal
import com.fernandocorreia.khepri.feature.wellbeing.ui.knowledge.previewLibrary
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.extension.RegisterExtension

/** The last thing sent is in [changes]. Drinks add up as on the server, so the order of the answers shows. */
class FakeCare : CareRepository {
    var care: Care = previewCare
    var unread: AppError? = null
    var refusal: AppError? = null
    /** Holds each change before it is made. */
    var gate: CompletableDeferred<Unit>? = null
    /** Holds a read once the server has answered it. */
    var readGate: CompletableDeferred<Unit>? = null
    val changes = mutableListOf<CareChange>()
    var reads = 0

    override suspend fun care(): Outcome<Care> {
        reads++
        val answer = unread?.let { Outcome.Err(it) } ?: Outcome.Ok(care)
        readGate?.await()
        return answer
    }

    override suspend fun change(change: CareChange): Outcome<Care> {
        changes += change
        gate?.await()
        refusal?.let {
            return Outcome.Err(it)
        }
        if (change is CareChange.AddDrink) {
            care = care.copy(water = care.water.copy(totalMl = care.water.totalMl + change.ml))
        }
        return Outcome.Ok(care)
    }
}

class FakeJournal : JournalRepository {
    var journal: Journal = previewJournal
    var refusal: AppError? = null
    val written = mutableListOf<Pair<String, Int?>>()
    var reads = 0

    override suspend fun journal(): Outcome<Journal> {
        reads++
        return refusal?.let { Outcome.Err(it) } ?: Outcome.Ok(journal)
    }

    override suspend fun write(content: String, mood: Int?): Outcome<Unit> {
        written += content to mood
        return refusal?.let { Outcome.Err(it) } ?: Outcome.Ok(Unit)
    }
}

/** Every write asked for is in [asked]; [refusal] answers them all. */
class FakeKnowledge : KnowledgeRepository {
    var library: Library = previewLibrary
    var document: DocumentText = DocumentText(previewLibrary.documents.first(), "Some text.")
    var refusal: AppError? = null
    /** Holds a read of the library once the server has answered it. */
    var readGate: CompletableDeferred<Unit>? = null
    /** Why a document cannot be opened. */
    var unread: AppError? = null
    /** Holds an upload before it is answered. */
    var uploadGate: CompletableDeferred<Unit>? = null
    /** Holds the answer to one search. */
    val searchGates = mutableMapOf<String, CompletableDeferred<Unit>>()
    val searches = mutableListOf<String>()
    val asked = mutableListOf<String>()
    var reads = 0

    override suspend fun library(): Outcome<Library> {
        reads++
        val answer = library
        readGate?.await()
        return Outcome.Ok(answer)
    }

    override suspend fun search(query: String): Outcome<List<SearchHit>> {
        searches += query
        searchGates[query]?.await()
        return Outcome.Ok(listOf(SearchHit("plan", query, emptyList(), emptyList())))
    }

    override suspend fun document(id: String): Outcome<DocumentText> {
        reads++
        return unread?.let { Outcome.Err(it) } ?: Outcome.Ok(document)
    }

    override suspend fun addNote(title: String, body: String) = answer("note $title: $body")

    override suspend fun upload(file: PickedFile): Outcome<Unit> {
        uploadGate?.await()
        return answer("upload ${file.name}")
    }

    override suspend fun delete(id: String) = answer("delete $id")

    override suspend fun readAgain(id: String) = answer("read $id")

    override suspend fun readAllAgain() = answer("read all")

    private fun answer(what: String): Outcome<Unit> {
        asked += what
        return refusal?.let { Outcome.Err(it) } ?: Outcome.Ok(Unit)
    }
}

class FakeNavigator : Navigator {
    val pushed = mutableListOf<Route>()
    val closed = mutableListOf<Route>()

    override fun open(destination: AppDestination) = Unit

    override fun open(link: String): Boolean = true

    override fun push(route: Route) {
        pushed += route
    }

    override fun pop() = Unit

    override fun close(route: Route) {
        closed += route
    }

    override fun popToRoot() = Unit

    override fun select(tab: AppTab) = Unit
}

/** Plain tests on a hand-advanced Main: `stateIn` and `viewModelScope` launches only run when the scheduler runs. */
abstract class ModelTest {
    @JvmField @RegisterExtension val main = MainDispatcherExtension(StandardTestDispatcher())

    protected val clock: Clock = Clock.fixed(Instant.parse("2026-10-14T12:00:00Z"), ZoneOffset.UTC)
    protected val offline = AppError.Network(interrupted = false)
    protected val navigator = FakeNavigator()
    protected val bus = FakeDataChangeBus()
    private val watching = CoroutineScope(SupervisorJob())

    /** Reads [state] as a screen does, until the test ends. */
    protected fun watch(state: StateFlow<*>): Job {
        val screen = watching.launch(main.dispatcher) { state.collect {} }
        advance()
        return screen
    }

    protected fun advance(ms: Long = 0) {
        main.dispatcher.scheduler.advanceTimeBy(ms)
        main.dispatcher.scheduler.runCurrent()
    }

    @AfterEach fun stopWatching() = watching.cancel()
}
