package com.fernandocorreia.khepri.core.notifications.di

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.ReminderAccess
import com.fernandocorreia.khepri.core.common.SignOutCleaner
import com.fernandocorreia.khepri.core.common.SignedInState
import com.fernandocorreia.khepri.core.common.WorkoutReminders
import com.fernandocorreia.khepri.core.notifications.reminders.PhoneReminderAccess
import com.fernandocorreia.khepri.core.notifications.reminders.PhoneReminders
import com.fernandocorreia.khepri.core.notifications.reminders.ReminderAlarms
import com.fernandocorreia.khepri.core.notifications.reminders.ReminderStore
import com.fernandocorreia.khepri.core.notifications.reminders.SystemReminderAlarms
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.plus

@Module
@InstallIn(SingletonComponent::class)
internal abstract class NotificationsModule {
    @Binds internal abstract fun reminders(impl: PhoneReminders): WorkoutReminders

    @Binds @IntoSet internal abstract fun reminderCleaner(impl: PhoneReminders): SignOutCleaner

    @Binds internal abstract fun access(impl: PhoneReminderAccess): ReminderAccess

    @Binds internal abstract fun alarms(impl: SystemReminderAlarms): ReminderAlarms

    internal companion object {
        @Provides
        @Singleton
        fun store(
            @ApplicationContext context: Context,
            @ApplicationScope scope: CoroutineScope,
            signedIn: Provider<SignedInState>,
        ): ReminderStore =
            ReminderStore(
                PreferenceDataStoreFactory.create(
                    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                    scope = scope + Dispatchers.IO,
                ) {
                    context.preferencesDataStoreFile("reminders")
                },
                signedIn,
            )
    }
}
