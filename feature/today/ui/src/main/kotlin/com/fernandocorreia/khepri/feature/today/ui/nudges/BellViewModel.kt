package com.fernandocorreia.khepri.feature.today.ui.nudges

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.common.reloads
import com.fernandocorreia.khepri.core.model.DataScope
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
class BellViewModel
@Inject
constructor(private val load: LoadNudges, private val navigator: Navigator, bus: DataChangeBus) : ViewModel() {
    private val count = MutableStateFlow(0)
    val unread: StateFlow<Int> = count.asStateFlow()
    private var reading: Job? = null

    init {
        // A change the server takes after the sheet has closed: Today was already back, and had counted without it.
        viewModelScope.launch { bus.reloads(DataScope.Nudges).collect { read() } }
    }

    /** The newest reading is the one shown. One that fails keeps the last count, as iOS. */
    fun read() {
        reading?.cancel()
        reading = viewModelScope.launch { (load() as? Outcome.Ok)?.let { count.value = it.value.unread } }
    }

    fun open() = navigator.push(Sheet.Nudges)
}
