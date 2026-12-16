package com.fernandocorreia.khepri.feature.coach.data.remote

import com.fernandocorreia.khepri.core.api.model.MemoryDto
import com.fernandocorreia.khepri.core.api.model.MemoryListDto
import com.fernandocorreia.khepri.core.api.model.MemoryRequestDto
import com.fernandocorreia.khepri.feature.coach.domain.model.Memory
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryDraft
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryList
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryUse

internal fun MemoryListDto.toMemoryList(): MemoryList =
    MemoryList(pending = pending.map { it.toMemory() }, remembered = approved.map { it.toMemory() }, categories)

internal fun MemoryDto.toMemory(): Memory = Memory(id, category, content, MemoryUse.of(pinned, excluded))

internal fun MemoryDraft.toRequest(): MemoryRequestDto = MemoryRequestDto(category = category, content = content.trim())
