package com.fernandocorreia.khepri.feature.progress.ui

import com.fernandocorreia.khepri.core.common.AccountUnits
import com.fernandocorreia.khepri.core.model.InsightsArea
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityYear
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaPage
import com.fernandocorreia.khepri.feature.progress.domain.model.EatingHabits
import com.fernandocorreia.khepri.feature.progress.domain.model.Lifting
import com.fernandocorreia.khepri.feature.progress.domain.repository.AreaPageRepository
import com.fernandocorreia.khepri.feature.progress.ui.activityYear as activityYearFixture
import com.fernandocorreia.khepri.feature.progress.ui.eating as eatingFixture
import com.fernandocorreia.khepri.feature.progress.ui.lifting as liftingFixture
import kotlinx.coroutines.flow.MutableStateFlow

/** Answers with its results and records what was asked, as "body week". */
class FakeAreaPageRepository : AreaPageRepository {
    var pageResult: (InsightsArea) -> Outcome<AreaPage> = { Outcome.Ok(areaPage(it)) }
    var eatingResult: Outcome<EatingHabits> = Outcome.Ok(eatingFixture())
    var liftingResult: Outcome<Lifting> = Outcome.Ok(liftingFixture())
    var yearResult: Outcome<ActivityYear> = Outcome.Ok(activityYearFixture())

    val asked = mutableListOf<String>()

    override suspend fun page(area: InsightsArea, range: String): Outcome<AreaPage> {
        asked += "${area.key} $range"
        return pageResult(area)
    }

    override suspend fun eating(range: String): Outcome<EatingHabits> {
        asked += "eating $range"
        return eatingResult
    }

    override suspend fun lifting(range: String): Outcome<Lifting> {
        asked += "lifting $range"
        return liftingResult
    }

    override suspend fun activityYear(name: String): Outcome<ActivityYear> {
        asked += "year $name"
        return yearResult
    }
}

class FakeAccountUnits(imperial: Boolean? = null) : AccountUnits {
    override val imperial = MutableStateFlow(imperial)
    var refreshes = 0

    /** What the server answers. */
    var next: Boolean? = imperial

    override suspend fun refresh() {
        refreshes++
        this.imperial.value = next
    }
}

fun areaPage(area: InsightsArea): AreaPage =
    when (area) {
        InsightsArea.Body -> bodyPage()
        InsightsArea.Mind -> mindPage()
        InsightsArea.Progress -> goalsPage()
        InsightsArea.Training -> trainingPage()
        InsightsArea.Nutrition -> nutritionPage()
        InsightsArea.Sleep -> sleepPage()
        InsightsArea.Cardio -> cardioPage()
        InsightsArea.Patterns -> patternsPage()
        InsightsArea.Coach -> coachPage()
        InsightsArea.Spend -> spendPage()
    }
