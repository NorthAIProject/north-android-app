package com.fernandocorreia.khepri.feature.widgets.ui.di

import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetBoard
import com.fernandocorreia.khepri.feature.widgets.ui.background.PlacedWidgets
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class WidgetsUiModule {
    @Binds internal abstract fun board(impl: PlacedWidgets): WidgetBoard
}
