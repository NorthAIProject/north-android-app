package com.fernandocorreia.khepri.feature.widgets.data.di

import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.feature.widgets.data.repository.WidgetRepositoryImpl
import com.fernandocorreia.khepri.feature.widgets.domain.repository.WidgetRepository
import com.fernandocorreia.khepri.feature.widgets.domain.usecase.WidgetTaps
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
internal abstract class WidgetsDataModule {
    @Binds internal abstract fun repository(impl: WidgetRepositoryImpl): WidgetRepository

    @Binds @IntoSet internal abstract fun tapsCleaner(impl: WidgetTaps): SignOutCleaner
}
