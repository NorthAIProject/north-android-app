package com.fernandocorreia.khepri.feature.today.data.remote

import com.fernandocorreia.khepri.core.api.model.DailyPostDto
import com.fernandocorreia.khepri.feature.today.domain.model.DailyPost

internal fun DailyPostDto.toPost() = DailyPost(id, date, title, body, aiGenerated, kudos, kudoed)
