package com.fernandocorreia.khepri.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/** An area of life in words; one this build does not know as the server wrote it, with a capital. */
@Composable
public fun goalAreaName(category: String): String =
    when (category) {
        "fitness" -> stringResource(R.string.fitness)
        "health" -> stringResource(R.string.health)
        "work" -> stringResource(R.string.work)
        "learning" -> stringResource(R.string.learning)
        "personal" -> stringResource(R.string.personal)
        "other" -> stringResource(R.string.other)
        else -> appLocale().let { locale -> category.replaceFirstChar { it.titlecase(locale) } }
    }
