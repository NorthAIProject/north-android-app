package com.fernandocorreia.khepri.feature.progress.domain.usecase

import com.fernandocorreia.khepri.core.model.InsightsArea
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.progress.domain.model.AreaPage
import com.fernandocorreia.khepri.feature.progress.domain.repository.AreaPageRepository
import javax.inject.Inject

class LoadAreaPage @Inject constructor(private val repository: AreaPageRepository) {
    suspend operator fun invoke(area: InsightsArea, range: String): Outcome<AreaPage> = repository.page(area, range)
}
