package com.fernandocorreia.khepri.feature.training.data.repository

import com.fernandocorreia.khepri.core.api.model.PlanDetailDto
import com.fernandocorreia.khepri.core.api.model.TrainingWeekDto
import com.fernandocorreia.khepri.core.common.AccountClock
import com.fernandocorreia.khepri.core.common.Cached
import com.fernandocorreia.khepri.core.database.snapshot.AccountSnapshots
import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import com.fernandocorreia.khepri.core.model.map
import com.fernandocorreia.khepri.feature.training.data.local.StoredTraining
import com.fernandocorreia.khepri.feature.training.data.remote.toPlan
import com.fernandocorreia.khepri.feature.training.domain.model.Training
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingNotice
import com.fernandocorreia.khepri.feature.training.domain.model.newest
import com.fernandocorreia.khepri.feature.training.domain.model.replacing
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The one plan and week every training screen shows: changed in [HeldTraining] first, then written to disk. */
@Singleton
internal class TrainingShelf
@Inject
constructor(
    private val remote: TrainingRemote,
    private val snapshots: AccountSnapshots,
    private val holder: HeldTraining,
    private val reminders: PlanReminders,
    @AccountClock private val clock: Clock,
) {
    /** Two writes to disk never cross, so the last one written is the newest. */
    private val disk = Mutex()

    private val held
        get() = holder.held.value

    fun observe(): Flow<Cached<Training>?> =
        combine(snapshots.observe(StoredTraining.SNAPSHOT), holder.held) { onDisk, held ->
                val read = held.stored?.let { Cached(it, held.at, onDisk?.refreshError) } ?: onDisk
                read?.let {
                    val training =
                        it.value
                            .on(LocalDate.now(clock))
                            .toTraining()
                            .copy(
                                otherDetails = held.otherDetails,
                                replacedBy = held.replacedBy,
                                notice = held.notice,
                                isEditing = held.isEditing,
                            )
                    Cached(training, it.fetchedAt, it.refreshError)
                }
            }
            .distinctUntilChanged()

    /**
     * Reads everything again. An answer that began before a change of the person's is dropped: it is older. One that is
     * kept takes away the failure it found on screen.
     */
    suspend fun load(account: String): Outcome<Unit> {
        val before = held
        val shown = before.stored ?: snapshots.observe(StoredTraining.SNAPSHOT).first()?.value
        return when (val answer = remote.everything(shown)) {
            is Outcome.Err -> snapshots.refresh(StoredTraining.SNAPSHOT, fetch = { answer })
            is Outcome.Ok -> {
                holder.change(account) {
                    if (it.changes == before.changes) {
                        val seen = it.notice is TrainingNotice.Failed && it.notice == before.notice
                        it.copy(
                            stored = answer.value,
                            at = clock.instant(),
                            notice = it.notice.takeUnless { seen },
                        )
                    } else it
                }
                persist(account).also { readOthers(account) }
            }
        }
    }

    /** Reads the saved plan [planId], unless it is there already. */
    suspend fun read(account: String, planId: String): Outcome<Unit> {
        val newest = held.replacedBy.newest(planId)
        return if (newest == held.stored?.plan?.id || newest in held.otherDetails) {
            Outcome.Ok(Unit)
        } else {
            remote.plan(newest).map { plan ->
                holder.change(account) { it.copy(otherDetails = it.otherDetails + (newest to plan.toPlan())) }
            }
        }
    }

    /** Shows what an edit of [version] answered, in its place. A plan followed in the meantime stays. */
    suspend fun show(account: String, version: String, edited: Edited) {
        holder.change(account) {
            it.copy(
                stored = it.stored?.run { if (plan?.id == version) edited(version, edited.plan) else this },
                at = clock.instant(),
                changes = it.changes + 1,
                replacedBy = it.replacedBy.replacing(version, edited.plan.id),
                notice = TrainingNotice.ChangedElsewhere.takeIf { edited.superseded },
            )
        }
        persist(account)
    }

    /** Shows [plan] as the followed one at once, then reads everything again. */
    suspend fun follow(account: String, plan: PlanDetailDto) {
        holder.change(account) {
            val others = it.stored?.others.orEmpty().filter { other -> other.id != plan.id }
            Held(StoredTraining(plan, others), clock.instant(), it.changes + 1, isEditing = it.isEditing)
        }
        persist(account)
        load(account)
    }

    /** Shows [week] in the plan's place for it. With no plan read yet everything is, the week with it. */
    suspend fun show(account: String, week: TrainingWeekDto) {
        val hasPlan =
            holder.change(account) {
                it.stored?.let { stored -> it.copy(stored = stored.copy(week = week), changes = it.changes + 1) } ?: it
            }
        if (hasPlan) {
            persist(account)
            readOthers(account)
        } else {
            load(account)
        }
    }

    /** The week names its sessions' plans by version, so it is read again after an edit. */
    suspend fun rereadWeek(account: String) {
        val before = held.changes
        val week = remote.week()
        if (week is Outcome.Ok && held.changes == before) show(account, week.value)
    }

    /** Reads the other saved plans this week takes a session from. One that fails is read when its day is opened. */
    private suspend fun readOthers(account: String) = coroutineScope {
        held.stored?.week?.days.orEmpty().map { it.planId }.distinct().forEach { launch { read(account, it) } }
    }

    /** For a change that is not in what is shown: next week. */
    fun remind(account: String): Unit = reminders.follow(account)

    private suspend fun persist(account: String): Outcome<Unit> {
        reminders.follow(account)
        return disk.withLock {
            held.stored?.let { snapshots.refresh(StoredTraining.SNAPSHOT, fetch = { Outcome.Ok(it) }) }
                ?: Outcome.Err(AppError.SignedOut)
        }
    }
}
