package com.fernandocorreia.khepri.core.navigation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf

/** Whether a question covers the whole app, provided by [SheetsUnderQuestion]. */
internal val LocalSheetsWait: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/**
 * While [asked], [content]'s navigation sheets are not drawn: a sheet is its own window, so it would lie over the
 * question that covers the app. Each keeps its place on the stack and its saved state, and is back once answered.
 */
@Composable
public fun SheetsUnderQuestion(asked: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalSheetsWait provides asked, content = content)
}
