package com.fernandocorreia.khepri.feature.today.data.remote

import com.fernandocorreia.khepri.core.api.model.BellNudgeDto
import com.fernandocorreia.khepri.feature.today.domain.model.Nudge

internal fun BellNudgeDto.toNudge() = Nudge(id, title, body, href, unread, createdAt)
