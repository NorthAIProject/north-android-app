package com.fernandocorreia.khepri.feature.coach.ui.memories

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.appLocale
import com.fernandocorreia.khepri.feature.coach.domain.model.MemoryUse

/** The server's category in the app's language; one this build does not know reads as the server wrote it. */
@Composable
internal fun categoryLabel(category: String): String =
    when (category) {
        "preference" -> stringResource(R.string.memory_category_preference)
        "constraint" -> stringResource(R.string.memory_category_constraint)
        "habit" -> stringResource(R.string.memory_category_habit)
        "injury" -> stringResource(R.string.memory_category_injury)
        "equipment" -> stringResource(R.string.memory_category_equipment)
        "schedule" -> stringResource(R.string.memory_category_schedule)
        "coaching" -> stringResource(R.string.memory_category_coaching)
        "general" -> stringResource(R.string.memory_category_general)
        else -> category.replaceFirstChar { it.titlecase(appLocale()) }
    }

@Composable
internal fun useLabel(use: MemoryUse): String =
    stringResource(
        when (use) {
            MemoryUse.WhenRelevant -> R.string.when_relevant
            MemoryUse.Always -> R.string.always
            MemoryUse.Never -> R.string.never
        }
    )
