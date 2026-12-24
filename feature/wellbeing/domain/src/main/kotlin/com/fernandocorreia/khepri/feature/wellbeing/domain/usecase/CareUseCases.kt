package com.fernandocorreia.khepri.feature.wellbeing.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Care
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.CareChange
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.CareRepository
import javax.inject.Inject

class LoadCare @Inject constructor(private val repository: CareRepository) {
    suspend operator fun invoke(): Outcome<Care> = repository.care()
}

/** Changes the Care page; on success every screen showing the day reloads, also when a sheet it came from is gone. */
class ChangeCare
@Inject
constructor(
    private val repository: CareRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(change: CareChange): Outcome<Care> = writes.run {
        repository.change(change).also { if (it is Outcome.Ok) bus.changed(DataScope.Day) }
    }
}
