package com.fernandocorreia.khepri

import android.app.Application
import com.fernandocorreia.khepri.debug.StrictModeInitializer
import com.fernandocorreia.khepri.feature.settings.domain.AccountSettingsSync
import com.fernandocorreia.khepri.feature.workout.ui.navigation.WorkoutReturn
import com.fernandocorreia.khepri.session.SessionLifecycle
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class KhepriApplication : Application() {
    @Inject lateinit var session: SessionLifecycle

    /** Built here so the stored appearance is being read before the first activity draws. */
    @Inject lateinit var accountSettings: AccountSettingsSync

    /** Built here so a workout left under way opens as soon as its account is signed in. */
    @Inject lateinit var workoutReturn: WorkoutReturn

    override fun onCreate() {
        if (BuildConfig.DEBUG) StrictModeInitializer.install()
        super.onCreate()
        session.install()
    }
}
