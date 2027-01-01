package com.fernandocorreia.khepri.di

import com.fernandocorreia.khepri.core.notifications.reminders.ReminderNotice
import com.fernandocorreia.khepri.reminders.ReminderNotification
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class ReminderBindings {
    @Binds abstract fun notice(impl: ReminderNotification): ReminderNotice
}
