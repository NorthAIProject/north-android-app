package com.fernandocorreia.khepri.shortcuts

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.common.DispatcherProvider
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.core.ui.inAppLanguage
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The launcher's Log Water. A shortcut can only start an activity, so this is one that shows nothing and lets touches
 * through. It stays until the glass is saved, which keeps Android from freezing the process, and is not exported: no
 * other app can log water.
 */
@AndroidEntryPoint
class LogWaterActivity : ComponentActivity() {
    @Inject lateinit var water: WaterShortcut

    @Inject lateinit var dispatchers: DispatcherProvider

    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        // From Android 12 touches go through a window of another app only when it is wholly transparent.
        window.attributes = window.attributes.apply { alpha = 0f }
        // Made again, as by a rotation: the first one's glass is on its way.
        if (savedInstanceState != null) return finish()
        val app = applicationContext
        // Not the account's scope: it waits for the session first, and a sign-in ends that one. The save itself is on
        // it.
        scope.launch {
            val said = water()
            val words = said?.let { withContext(dispatchers.io) { app.inAppLanguage().say(it) } }
            withContext(dispatchers.main) {
                if (words != null) Toast.makeText(app, words, Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    companion object {
        internal fun intent(context: Context): Intent =
            Intent(context, LogWaterActivity::class.java).setAction(Intent.ACTION_VIEW)
    }
}

internal fun Context.say(said: WaterSaid): String =
    when (said) {
        is WaterSaid.Logged ->
            if (said.today == null) getString(R.string.logged_2)
            else getString(R.string.logged_x_ml_x_ml_today, said.ml, said.today)
        WaterSaid.NotSaved -> getString(R.string.that_did_not_save)
        WaterSaid.SignInFirst -> getString(R.string.open_rumosol_to_sign_in)
    }
