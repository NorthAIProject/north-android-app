package com.fernandocorreia.khepri.feature.planimport.domain

import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignOutReason
import com.fernandocorreia.khepri.core.model.PlanKind
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The plans saved since the app started, newest first, for the screens that stand in for Training and Nutrition to
 * confirm them. It goes when those tabs draw the plans themselves.
 */
@Singleton
class SavedPlans @Inject constructor() : SignOutCleaner {
    /** [from] is the kind of the screen it was imported on: a file picked in one can hold a plan for the other. */
    data class Plan(val kind: PlanKind, val name: String, val from: PlanKind)

    private val saved = MutableStateFlow<List<Plan>>(emptyList())
    val plans: StateFlow<List<Plan>> = saved.asStateFlow()

    fun add(plan: Plan) = saved.update { listOf(plan) + it }

    override suspend fun afterLogout(reason: SignOutReason) {
        saved.value = emptyList()
    }
}
