package com.fernandocorreia.khepri.feature.reviews.ui.recap

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.SharedPictures
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapAudience
import com.fernandocorreia.khepri.feature.reviews.domain.model.RecapRange
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.LoadRecap
import com.fernandocorreia.khepri.feature.reviews.domain.usecase.PostRecap
import com.fernandocorreia.khepri.feature.reviews.ui.LivePage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** iOS `RecapStore`: a recap for each range, and a post of the one on screen to the friends feed. */
@HiltViewModel
class RecapViewModel
@Inject
constructor(
    private val load: LoadRecap,
    private val post: PostRecap,
    private val pictures: SharedPictures,
    private val navigator: Navigator,
    clock: Clock,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val pages = RecapRange.entries.associateWith { range -> LivePage(clock, viewModelScope) { load(range) } }
    private val own =
        MutableStateFlow(
            RecapUiState(saved.get<String>(RANGE)?.let(RecapRange::valueOf) ?: RecapRange.Week, zone = clock.zone)
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<RecapUiState> =
        combine(
                own,
                own.map { it.range }
                    .distinctUntilChanged()
                    .flatMapLatest { range -> pages.getValue(range).state.map { range to it } },
            ) { own, (range, page) ->
                // Between the two, a range is never shown with the other's numbers.
                if (range == own.range) own.copy(page = page) else own
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), own.value)

    private val shares = Channel<ShareRecap>(Channel.BUFFERED)
    val effects: Flow<ShareRecap> = shares.receiveAsFlow()

    fun onEvent(event: RecapEvent) {
        when (event) {
            is RecapEvent.Pick -> pick(event.range)
            is RecapEvent.Share ->
                viewModelScope.launch { shares.send(ShareRecap(event.picture?.let { pictures.keep(it) })) }
            RecapEvent.Post -> post(shareTraining = false)
            RecapEvent.ShareTrainingAndPost -> post(shareTraining = true)
            RecapEvent.NotNow -> own.update { it.copy(isAsking = false) }
            RecapEvent.Retry -> pages.getValue(own.value.range).refresh()
            RecapEvent.Done -> navigator.close(Sheet.Recap)
        }
    }

    /** What was said of one range's post is not true of the other. */
    private fun pick(range: RecapRange) {
        if (range == own.value.range) return
        saved[RANGE] = range.name
        own.update { it.copy(range = range, post = if (it.post == RecapPost.Running) it.post else RecapPost.None) }
    }

    private fun post(shareTraining: Boolean) {
        val range = own.value.range
        if (own.value.post == RecapPost.Running) return
        own.update { it.copy(post = RecapPost.Running, isAsking = false) }
        viewModelScope.launch {
            val done =
                when (val answer = post(range, shareTraining)) {
                    is Outcome.Ok -> if (answer.value == RecapAudience.Friends) RecapPost.Posted else RecapPost.Hidden
                    is Outcome.Err ->
                        if (answer.error is AppError.SignedOut) RecapPost.None else RecapPost.Failed(answer.error)
                }
            own.update {
                if (it.range == range) it.copy(post = done, isAsking = done == RecapPost.Hidden)
                else it.copy(post = RecapPost.None)
            }
        }
    }

    private companion object {
        const val RANGE = "recap-range"
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
