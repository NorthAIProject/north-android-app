package com.fernandocorreia.khepri.feature.today.ui.today

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.today.domain.model.DayTrends
import com.fernandocorreia.khepri.feature.today.domain.usecase.LoadDayTrends
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * iOS `DayStore.trends`, held by the screen only (never stored): each load replaces what loaded; a failed one keeps it,
 * or with nothing loaded yet shows the failure, which My Day draws as no section. A load dropped by sign-out changes
 * nothing.
 */
internal class TrendsHolder(private val load: LoadDayTrends) {
    private val mutable = MutableStateFlow<Loadable<DayTrends>>(Loadable.Loading)
    val state: StateFlow<Loadable<DayTrends>> = mutable.asStateFlow()

    suspend fun refresh() {
        when (val result = load()) {
            is Outcome.Ok -> mutable.value = Loadable.Content(result.value)
            is Outcome.Err ->
                if (mutable.value !is Loadable.Content && result.error !is AppError.SignedOut) {
                    mutable.value = Loadable.Failed(result.error)
                }
        }
    }
}
