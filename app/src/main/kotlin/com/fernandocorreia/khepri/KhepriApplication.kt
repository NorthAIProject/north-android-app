package com.fernandocorreia.khepri

import android.app.Application
import com.fernandocorreia.khepri.debug.StrictModeInitializer
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceChoice
import com.fernandocorreia.khepri.session.SessionLifecycle
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class KhepriApplication : Application() {
    @Inject lateinit var session: SessionLifecycle

    /** Built here so the stored choice is being read before the first activity draws. */
    @Inject lateinit var appearance: AppearanceChoice

    override fun onCreate() {
        if (BuildConfig.DEBUG) StrictModeInitializer.install()
        super.onCreate()
        session.install()
    }
}
