package com.fernandocorreia.khepri.feature.today.ui.nudges

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.today.domain.usecase.LoadNudges
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** How many nudges are unread, for the bell on Today. */
@HiltViewModel
class BellViewModel @Inject constructor(private val load: LoadNudges, private val navigator: Navigator) : ViewModel() {
    private val count = MutableStateFlow(0)
    val unread: StateFlow<Int> = count.asStateFlow()
    private var reading: Job? = null

    /** The newest reading is the one shown. One that fails keeps the last count, as iOS. */
    fun read() {
        reading?.cancel()
        reading = viewModelScope.launch { (load() as? Outcome.Ok)?.let { count.value = it.value.unread } }
    }

    fun open() = navigator.push(Sheet.Nudges)
}
