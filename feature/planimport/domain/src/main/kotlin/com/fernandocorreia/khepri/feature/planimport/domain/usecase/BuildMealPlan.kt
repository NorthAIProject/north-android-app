package com.fernandocorreia.khepri.feature.planimport.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.BackgroundGrace
import com.fernandocorreia.khepri.core.common.GraceNames
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealDraft
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealIntake
import com.fernandocorreia.khepri.feature.planimport.domain.model.MealIntakeStart
import com.fernandocorreia.khepri.feature.planimport.domain.repository.MealPlanBuilder
import javax.inject.Inject

/** What the form opens with. */
class LoadMealIntake @Inject constructor(private val builder: MealPlanBuilder) {
    suspend operator fun invoke(): Outcome<MealIntakeStart> = builder.start()
}

/** Has the coach draft a plan, to be reviewed and saved as an imported one is. No other screen shows the answers. */
class BuildMealPlan
@Inject
constructor(
    private val builder: MealPlanBuilder,
    private val writes: AccountWrites,
    private val grace: BackgroundGrace,
) {
    suspend operator fun invoke(intake: MealIntake): Outcome<MealDraft> = writes.run {
        grace.run(GraceNames.MEAL_PLAN_BUILD) { builder.build(intake) }
    }
}
