package com.fernandocorreia.khepri.feature.progress.domain.repository

import com.fernandocorreia.khepri.core.model.InsightsArea
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.ActivityYear
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaPage
import com.fernandocorreia.khepri.feature.progress.domain.model.EatingHabits
import com.fernandocorreia.khepri.feature.progress.domain.model.Lifting

/** The pages behind the Progress tab's areas, live as [InsightsRepository] is. */
interface AreaPageRepository {
    /** The page of [area]: `BodyPage` for `Body`, and so on. */
    suspend fun page(area: InsightsArea, range: String): Outcome<AreaPage>

    suspend fun eating(range: String): Outcome<EatingHabits>

    suspend fun lifting(range: String): Outcome<Lifting>

    /** The last twelve months of the activity called [name]. */
    suspend fun activityYear(name: String): Outcome<ActivityYear>
}
