package com.fernandocorreia.khepri.feature.training.data.remote

import com.fernandocorreia.khepri.core.api.model.TrainingIntakeDto
import com.fernandocorreia.khepri.feature.training.domain.model.TrainingIntake
import com.fernandocorreia.khepri.feature.training.domain.model.WEEKDAYS

internal fun TrainingIntakeDto.toIntake() =
    TrainingIntake(
        goal = goal,
        experience = experience,
        daysPerWeek = daysPerWeek,
        sessionMinutes = sessionMinutes,
        equipment = equipment.toSet(),
        limitations = limitations.orEmpty(),
        weekdays = weekdays.orEmpty().toSet(),
    )

internal fun TrainingIntake.toDto() =
    TrainingIntakeDto(
        goal = goal.trim(),
        experience = experience,
        daysPerWeek = daysPerWeek,
        sessionMinutes = sessionMinutes,
        equipment = equipment.toList(),
        limitations = limitations.trim().ifEmpty { null },
        weekdays = WEEKDAYS.filter { it in weekdays }.ifEmpty { null },
    )
