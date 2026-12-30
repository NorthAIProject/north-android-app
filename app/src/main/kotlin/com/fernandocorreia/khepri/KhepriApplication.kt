package com.fernandocorreia.khepri

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.fernandocorreia.khepri.debug.StrictModeInitializer
import com.fernandocorreia.khepri.feature.settings.domain.AccountSettingsSync
import com.fernandocorreia.khepri.session.SessionLifecycle
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class KhepriApplication : Application(), Configuration.Provider {
    @Inject lateinit var session: SessionLifecycle

    /** Built here so the stored appearance is being read before the first activity draws. */
    @Inject lateinit var accountSettings: AccountSettingsSync

    @Inject lateinit var workers: HiltWorkerFactory

    /** WorkManager starts with this when it is first needed, not at every launch: its own initializer is taken out. */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workers).build()

    override fun onCreate() {
        if (BuildConfig.DEBUG) StrictModeInitializer.install()
        super.onCreate()
        session.install()
    }
}
