package com.fernandocorreia.khepri.feature.checkins.domain.usecase

import com.fernandocorreia.khepri.core.common.AccountWrites
import com.fernandocorreia.khepri.core.common.DataChangeBus
import com.fernandocorreia.khepri.core.model.DataScope
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.feature.checkins.domain.model.Inbox
import com.fernandocorreia.khepri.feature.checkins.domain.model.InboxFiling
import com.fernandocorreia.khepri.feature.checkins.domain.repository.InboxRepository
import javax.inject.Inject

class LoadInbox @Inject constructor(private val repository: InboxRepository) {
    suspend operator fun invoke(): Outcome<Inbox> = repository.inbox()
}

class AddToInbox @Inject constructor(private val repository: InboxRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(text: String): Outcome<Unit> = writes.run { repository.add(text.trim()) }
}

/** Files an item where the person chose. A note on a goal changes the goals. */
class FileInboxItem
@Inject
constructor(
    private val repository: InboxRepository,
    private val bus: DataChangeBus,
    private val writes: AccountWrites,
) {
    suspend operator fun invoke(id: String, filing: InboxFiling): Outcome<Unit> = writes.run {
        repository.file(id, filing).also {
            if (it is Outcome.Ok && filing is InboxFiling.Goal) bus.changed(DataScope.Goals)
        }
    }
}

class DismissInboxItem @Inject constructor(private val repository: InboxRepository, private val writes: AccountWrites) {
    suspend operator fun invoke(id: String): Outcome<Unit> = writes.run { repository.dismiss(id) }
}
