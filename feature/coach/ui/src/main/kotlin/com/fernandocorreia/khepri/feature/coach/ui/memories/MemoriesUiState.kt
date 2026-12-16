package com.fernandocorreia.khepri.feature.coach.ui.memories

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.ui.Loadable
import com.fernandocorreia.khepri.feature.coach.domain.model.Memory
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryList
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryUse

/**
 * iOS `MemoriesScreen`. [problem] is a failed action or refresh said above the list; [busy] are the memories with a
 * change on its way; [forgotten] are hidden while Undo is offered.
 */
data class MemoriesUiState(
    val memories: Loadable<MemoryList> = Loadable.Loading,
    val problem: AppError? = null,
    val busy: Set<String> = emptySet(),
    val forgotten: Set<String> = emptySet(),
    val undoable: String? = null,
    val editor: MemoryEditor? = null,
) {
    /** What the coach keeps, without what was just forgotten. */
    fun remembered(list: MemoryList): List<Memory> = list.remembered.filterNot { it.id in forgotten }

    /** The categories a memory may be filed under, its own included even if the server no longer lists it. */
    fun categories(own: String?): List<String> {
        val listed = (memories as? Loadable.Content)?.value?.categories.orEmpty().ifEmpty { listOf(GENERAL) }
        return if (own == null || own in listed) listed else listed + own
    }

    companion object {
        const val GENERAL = "general"
    }
}

/** The add or edit form. [id] is null for a new memory. */
data class MemoryEditor(
    val id: String?,
    val category: String,
    val content: String,
    val saving: Boolean = false,
    val error: AppError? = null,
) {
    val canSave: Boolean
        get() = content.isNotBlank() && !saving
}

sealed interface MemoriesEvent {
    data object Reload : MemoriesEvent

    data object Refresh : MemoriesEvent

    data object Back : MemoriesEvent

    data class Keep(val id: String) : MemoriesEvent

    data class Discard(val id: String) : MemoriesEvent

    data class Use(val id: String, val use: MemoryUse) : MemoriesEvent

    /** Gone from the list at once; the server hears of it when Undo is no longer offered. */
    data class Forget(val id: String) : MemoriesEvent

    data class UndoForget(val id: String) : MemoriesEvent

    data class CommitForget(val id: String) : MemoriesEvent

    data object Add : MemoriesEvent

    data class Edit(val memory: Memory) : MemoriesEvent

    data class EditorChanged(val category: String, val content: String) : MemoriesEvent

    data object Save : MemoriesEvent

    data object CloseEditor : MemoriesEvent

    data object DismissProblem : MemoriesEvent
}
