package com.fernandocorreia.khepri.feature.progress.ui.check.form

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.common.AccountUnits
import com.fernandocorreia.khepri.core.common.AiSharing
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckDraft
import com.fernandocorreia.khepri.feature.progress.domain.model.CheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.model.EquationProfile
import com.fernandocorreia.khepri.feature.progress.domain.model.Measure
import com.fernandocorreia.khepri.feature.progress.domain.model.PhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.model.StatsUnits
import com.fernandocorreia.khepri.feature.progress.domain.model.layout
import com.fernandocorreia.khepri.feature.progress.domain.photo.CopySize
import com.fernandocorreia.khepri.feature.progress.domain.usecase.CheckPhotoFiles
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadCheckPerson
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadPhotoReader
import com.fernandocorreia.khepri.feature.progress.domain.usecase.LoadProgressChecks
import com.fernandocorreia.khepri.feature.progress.ui.check.FrameSize
import com.fernandocorreia.khepri.feature.progress.ui.check.KeptPhotos
import com.fernandocorreia.khepri.feature.progress.ui.check.ShownPhotos
import com.fernandocorreia.khepri.feature.progress.ui.page.STOP_TIMEOUT_MS
import com.fernandocorreia.khepri.feature.progress.ui.page.know
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the form needs to know before it can ask. */
class NewCheckSources
@Inject
constructor(
    val checks: LoadProgressChecks,
    val person: LoadCheckPerson,
    val reader: LoadPhotoReader,
    val units: AccountUnits,
    val sharing: AiSharing,
) {
    /**
     * Who could read the photos, and the person they are of when that is known. Photos are read of adults alone, so an
     * age that could not be learned fails as the reader does, and both are asked for again.
     */
    suspend fun readerAndPerson(known: CheckPerson?): Pair<Outcome<PhotoReader?>, CheckPerson?> = coroutineScope {
        val answer = async { reader() }
        val who = known?.let { Outcome.Ok(it) } ?: person()
        val reader = answer.await()
        when (who) {
            is Outcome.Ok -> reader to who.value
            is Outcome.Err -> {
                val isNeeded = (reader as? Outcome.Ok)?.value?.readsBodyFat == true
                (if (isNeeded) who else reader) to null
            }
        }
    }

    /**
     * Asked for before the first number: one typed in the wrong unit would be wrong for good. Null when nobody could
     * say: kilograms are not a safe guess.
     */
    suspend fun statsUnits(): StatsUnits? {
        units.know()
        return units.imperial.first()?.let { if (it) StatsUnits.Imperial else StatsUnits.Metric }
    }
}

/** What becomes of the photos chosen, and the ones to stand beside. */
class NewCheckPhotos @Inject constructor(val files: CheckPhotoFiles, val hiding: FaceHiding, val kept: KeptPhotos)

/**
 * A new check in two steps, numbers and then photos; either alone is a check. What was typed, chosen, hidden and read
 * comes back after process death. The days are the account's: the server refuses a date after its own today.
 */
@HiltViewModel
class NewCheckViewModel
@Inject
constructor(
    private val sources: NewCheckSources,
    photos: NewCheckPhotos,
    send: SendCheck,
    private val navigator: Navigator,
    @AccountClock private val clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val desk = PhotoDesk(photos.files, photos.hiding, saved, viewModelScope)
    private val last = ShownPhotos(photos.kept, FrameSize.Form, viewModelScope)
    private val sender = CheckSender(send, saved)
    private val own =
        MutableStateFlow(
            NewCheckUiState(LocalDate.now(clock), saved.step, saved.draft(), saved.units, choices = saved.choices)
        )
    private var sending: Job? = null

    /** Saved and closing. The form stays [FormWork.Saving] meanwhile, so that a second tap saves nothing. */
    private var isSaved = false
    val state: StateFlow<NewCheckUiState> =
        combine(own, desk.chosen, desk.frames, combine(last.photos, last.gate, ::Pair)) { own, chosen, masks, last ->
                own.copy(
                    today = LocalDate.now(clock),
                    chosen = chosen,
                    masks = masks,
                    lastFrames = last.first,
                    gate = last.second,
                )
            }
            .onStart { viewModelScope.load() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)
    val effects: Flow<NewCheckEffect> = desk.effects

    init {
        viewModelScope.launch { sources.sharing.declined.collect { off -> own.update { it.copy(isSharingOff = off) } } }
        viewModelScope.launch {
            own.map { it.choices.hideFace to if (it.reading == null) CopySize.Keep else CopySize.Read }
                .distinctUntilChanged()
                .collect { (hide, size) -> desk.want(hide, size) }
        }
    }

    /** What is being read or saved does not change meanwhile; a reading can be stopped, a save cannot. */
    fun onEvent(event: NewCheckEvent) {
        when (own.value.work) {
            null -> handle(event)
            FormWork.Reading -> if (event == NewCheckEvent.Back || event == NewCheckEvent.Cancel) handle(event)
            FormWork.Saving -> Unit
        }
    }

    private fun handle(event: NewCheckEvent) {
        when (event) {
            is NewCheckEvent.Show -> own.update { it.copy(overlay = event.overlay) }
            is NewCheckEvent.Go -> go(event.step)
            // Today is the server's to say: the phone may be a day ahead of it, or the form still open at midnight.
            is NewCheckEvent.Date -> edit { copy(measuredOn = event.date.takeIf { it != LocalDate.now(clock) }) }
            is NewCheckEvent.Type -> {
                edit { with(event.measure, event.text) }
                own.update { it.copy(fields = it.fields - event.measure) }
            }
            is NewCheckEvent.Equation -> edit { copy(profile = event.profile) }
            is NewCheckEvent.More -> own.update { it.copy(isMoreOpen = event.open) }
            is NewCheckEvent.OnPhotos -> {
                own.update { it.copy(overlay = null, problem = null) }
                desk.onEvent(event)
            }
            is NewCheckEvent.Choose -> {
                saved.choices = event.choices
                own.update { it.copy(choices = event.choices, problem = null) }
            }
            NewCheckEvent.AskReader -> viewModelScope.launch { askReader() }
            NewCheckEvent.AskUnits -> viewModelScope.load()
            is NewCheckEvent.Unlocked -> last.answered(event.done)
            is NewCheckEvent.Save -> send(event.finish)
            NewCheckEvent.OpenBodyAndGoal -> navigator.push(Route.BodyAndGoal)
            NewCheckEvent.OpenSharing -> navigator.push(Route.AiDataSharing)
            NewCheckEvent.Back -> back(closes = false)
            NewCheckEvent.Cancel -> back(closes = true)
            NewCheckEvent.Discard -> navigator.close(Sheet.NewProgressCheck)
        }
    }

    /** The form does without any of it but the units. */
    private fun CoroutineScope.load() {
        launch {
            own.update { it.copy(hasNoUnits = false) }
            val units = saved.units ?: sources.statsUnits().also { saved.units = it }
            own.update { it.copy(units = units, hasNoUnits = units == null) }
        }
        launch {
            val asked = launch { askReader() }
            (sources.checks() as? Outcome.Ok)?.value?.let { known ->
                own.update { it.copy(last = known.lastPhotos) }
                last.ask(known.lastPhotos.values)
                known.lastProfile?.let(::suggest)
            }
            asked.join()
            own.value.person?.profile?.let(::suggest)
        }
    }

    private suspend fun askReader() {
        own.update { if (it.reader is Outcome.Ok) it else it.copy(reader = null) }
        val (reader, person) = sources.readerAndPerson(own.value.person)
        own.update {
            val isWorse = reader is Outcome.Err && it.reader is Outcome.Ok
            it.copy(person = person ?: it.person, reader = if (isWorse) it.reader else reader)
        }
    }

    /** The equation of the last check, or the one on file, unless one was chosen. */
    private fun suggest(profile: EquationProfile) {
        if (own.value.draft.profile == null) edit { copy(profile = profile) }
    }

    private fun edit(change: CheckDraft.() -> CheckDraft) {
        own.update { it.copy(draft = it.draft.change(), overlay = null, dateProblem = null, problem = null) }
        saved.keep(own.value.draft)
    }

    /** What is wrong with the numbers is said before leaving them, and not while they are typed. */
    private fun go(step: FormStep) {
        val wrong = own.value.numbers.problems.mapValues { (_, problem) -> FieldProblem.Typed(problem) }
        if (step == FormStep.Photos && wrong.isNotEmpty()) return point(wrong)
        saved.step = step
        own.update { it.copy(step = step, problem = null, overlay = null) }
    }

    /** Back at the numbers, with what is wrong under each. */
    private fun point(fields: Map<Measure, FieldProblem>) {
        saved.step = FormStep.Numbers
        own.update { it.pointing(fields) }
    }

    /** Back stops a reading, or goes a step back. Leaving the form asks first when something in it would be lost. */
    private fun back(closes: Boolean) {
        val wasReading = own.value.work == FormWork.Reading
        if (wasReading) {
            sending?.cancel()
            own.update { it.copy(work = null) }
        }
        when {
            closes || (!wasReading && own.value.step == FormStep.Numbers) ->
                if (own.value.copy(chosen = desk.chosen.value).isFilled) {
                    own.update { it.copy(overlay = FormOverlay.Discard) }
                } else {
                    navigator.close(Sheet.NewProgressCheck)
                }
            !wasReading -> go(FormStep.Numbers)
        }
    }

    private fun send(finish: Finish) {
        val form = own.value.copy(today = LocalDate.now(clock), chosen = desk.chosen.value, masks = desk.frames.value)
        if (!form.can(finish)) return
        val wrong = form.numbers.problems.mapValues { (_, problem) -> FieldProblem.Typed(problem) }
        if (wrong.isNotEmpty()) return point(wrong)
        val work = if (finish == Finish.WithEstimate) FormWork.Reading else FormWork.Saving
        own.update { it.copy(work = work, problem = null, overlay = null) }
        sending = viewModelScope.launch {
            val sent = sender.send(form, finish) { own.update { it.copy(work = FormWork.Saving) } }
            when (sent) {
                is Sent.Saved -> {
                    isSaved = true
                    navigator.close(Sheet.NewProgressCheck)
                    navigator.push(Route.ProgressCheckResult(sent.id))
                }
                is Sent.Failed -> own.update { it.copy(work = null, problem = sent.problem) }
                is Sent.Invalid -> {
                    own.update { it.refused(sent.error) }
                    saved.step = own.value.step
                }
            }
        }
    }

    /** A save goes on without the form, and lets its photos go itself; one that came too late for it goes here. */
    override fun onCleared() {
        if (isSaved || own.value.work != FormWork.Saving) desk.letGo()
    }
}

private const val DATE = "measured_on"
private const val EQUATION = "equation_profile"

/** At the numbers, with what is wrong under each. */
private fun NewCheckUiState.pointing(fields: Map<Measure, FieldProblem>): NewCheckUiState {
    val isHidden = draft.profile.layout.more.any(fields::containsKey)
    return copy(step = FormStep.Numbers, fields = fields, isMoreOpen = isMoreOpen || isHidden, work = null)
}

/** What the server would not take, where it can be put right. */
private fun NewCheckUiState.refused(error: AppError.FieldValidation): NewCheckUiState {
    val wrong = Measure.entries.mapNotNull { at -> error.fields[at.field]?.let { at to FieldProblem.Said(it) } }.toMap()
    val date = error.fields[DATE]
    val isPlaced = wrong.isNotEmpty() || date != null
    val rest = error.copy(message = error.fields.values.firstOrNull() ?: error.message)
    val at = if (isPlaced || EQUATION in error.fields) pointing(wrong) else this
    return at.copy(work = null, dateProblem = date, problem = FormProblem.Failed(rest).takeUnless { isPlaced })
}
