package com.fernandocorreia.khepri.feature.wellbeing.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.Care
import com.fernandocorreia.khepri.feature.wellbeing.domain.model.CareChange
import com.fernandocorreia.khepri.feature.wellbeing.domain.repository.CareRepository
import javax.inject.Inject
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class LoadCare @Inject constructor(private val repository: CareRepository) {
    suspend operator fun invoke(): Outcome<Care> = repository.care()
}

/**
 * Changes the Care page; on success every screen showing the day reloads, also when a sheet it came from is gone. Each
 * answer is the whole page, so the changes of one screen go one after another, and what waits its turn is still made
 * when the screen has gone. A sheet's change can cross one of the page under it: the reload is what sets that right.
 */
class ChangeCare
@Inject
constructor(
    private val repository: CareRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    private val turn = Mutex()

    suspend operator fun invoke(change: CareChange): Outcome<Care> = writes.run {
        turn.withLock { repository.change(change).also { if (it is Outcome.Ok) bus.changed(DataScope.Day) } }
    }
}
