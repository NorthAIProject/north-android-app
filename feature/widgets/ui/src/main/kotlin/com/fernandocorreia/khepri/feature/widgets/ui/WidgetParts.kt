package com.fernandocorreia.khepri.feature.widgets.ui

import android.content.Context
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.common.SessionReading
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.FileCheckIn
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.LetGoOfMood
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.LogGlass
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.PickMood
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.RefreshGlance
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetBoard
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetFaces
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetTaps
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope

/** Android makes the receivers and Glance the callbacks, so neither is given anything. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface WidgetParts {
    fun session(): SessionReading

    fun faces(): WidgetFaces

    fun refresh(): RefreshGlance

    fun board(): WidgetBoard

    fun taps(): WidgetTaps

    fun logGlass(): LogGlass

    fun pickMood(): PickMood

    fun fileCheckIn(): FileCheckIn

    fun letGoOfMood(): LetGoOfMood

    fun dispatchers(): DispatcherProvider

    @ApplicationScope fun scope(): CoroutineScope
}

internal fun widgetParts(context: Context): WidgetParts =
    EntryPointAccessors.fromApplication(context.applicationContext, WidgetParts::class.java)
