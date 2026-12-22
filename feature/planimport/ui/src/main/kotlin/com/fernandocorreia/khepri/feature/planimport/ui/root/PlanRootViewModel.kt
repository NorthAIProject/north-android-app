package com.fernandocorreia.khepri.feature.planimport.ui.root

import androidx.lifecycle.ViewModel
import com.fernandocorreia.khepri.core.model.PlanKind
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.feature.planimport.domain.SavedPlans
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

/** Behind the two screens that stand in for Training and Nutrition. */
@HiltViewModel
class PlanRootViewModel @Inject constructor(plans: SavedPlans, private val navigator: Navigator) : ViewModel() {
    val saved: StateFlow<List<SavedPlans.Plan>> = plans.plans

    fun import(kind: PlanKind) = navigator.push(Sheet.PlanImport(kind))

    fun back() = navigator.pop()
}
