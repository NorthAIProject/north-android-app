package com.fernandocorreia.khepri.feature.training.data.di

import com.fernandocorreia.khepri.core.common.SessionAtAGlance
import com.fernandocorreia.khepri.feature.training.data.repository.SessionAtAGlanceImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** What training tells the widgets. */
@Module
@InstallIn(SingletonComponent::class)
internal interface TrainingGlanceModule {
    @Binds fun session(impl: SessionAtAGlanceImpl): SessionAtAGlance
}
