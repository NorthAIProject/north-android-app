package com.fernandocorreia.khepri.feature.coach.domain.model

/** One fact the coach keeps about the person. [category] is the server's word for it (`injury`, `schedule`, ...). */
data class Memory(val id: String, val category: String, val content: String, val use: MemoryUse)

/**
 * Whether the coach sees a memory. The server keeps pinned and excluded apart, so the app offers one choice of three.
 */
enum class MemoryUse {
    WhenRelevant,
    Always,
    Never;

    companion object {
        fun of(pinned: Boolean, excluded: Boolean): MemoryUse =
            when {
                pinned -> Always
                excluded -> Never
                else -> WhenRelevant
            }
    }
}

/**
 * What the coach proposed and waits for a verdict on ([pending]), what it keeps ([remembered]), and the categories a
 * memory may be filed under.
 */
data class MemoryList(val pending: List<Memory>, val remembered: List<Memory>, val categories: List<String>)

/** A memory as written in the form. The server trims it and wants 8 to 240 characters. */
data class MemoryDraft(val category: String, val content: String)

/** Every change the memories screen makes, so it reaches the server through one use case. */
sealed interface MemoryChange {
    data class Add(val draft: MemoryDraft) : MemoryChange

    data class Edit(val id: String, val draft: MemoryDraft) : MemoryChange

    /** Keep a memory the coach proposed. */
    data class Keep(val id: String) : MemoryChange

    /** Discard a memory the coach proposed. */
    data class Discard(val id: String) : MemoryChange

    data class Use(val id: String, val use: MemoryUse) : MemoryChange

    data class Forget(val id: String) : MemoryChange
}
