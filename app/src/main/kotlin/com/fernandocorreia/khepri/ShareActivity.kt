package com.fernandocorreia.khepri

import android.content.Intent
import android.os.BadParcelableException
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import com.fernandocorreia.khepri.core.common.ApplicationScope
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.session.SessionManager
import com.fernandocorreia.khepri.core.ui.ProvideReduceMotion
import com.fernandocorreia.khepri.core.ui.R as UiR
import com.fernandocorreia.khepri.feature.settings.domain.appearance.AppearanceChoice
import com.fernandocorreia.khepri.feature.share.ui.ShareSheet
import com.fernandocorreia.khepri.feature.share.ui.ShareViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What another app shares, in a window of its own over that app: [MainActivity] is one task, and would take the person
 * out of where they are. Any app can open this, so nothing is saved without a tap and no file is ever read.
 */
@AndroidEntryPoint
class ShareActivity : LocalizedActivity() {
    @Inject lateinit var appearance: AppearanceChoice

    @Inject lateinit var session: SessionManager

    @Inject lateinit var navigator: Navigator

    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    private val model: ShareViewModel by viewModels()

    /**
     * Without the intent's extras, which a ViewModel's saved state would otherwise read and copy whole: another app put
     * them there, and one that cannot be read would end this one.
     */
    override val defaultViewModelCreationExtras: CreationExtras
        get() = MutableCreationExtras(super.defaultViewModelCreationExtras).apply { set(DEFAULT_ARGS_KEY, Bundle()) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        model.take(shared(Intent.EXTRA_TEXT), shared(Intent.EXTRA_SUBJECT), getString(UiR.string.shared_note))
        setContent {
            val stored by appearance.stored.collectAsStateWithLifecycle()
            stored?.let {
                KhepriTheme(it.setting.toTheme()) {
                    ProvideReduceMotion {
                        ShareSheet(
                            model,
                            onClose = ::finish,
                            onReviewSharing = ::reviewSharing,
                            onRetry = { scope.launch { session.retry() } },
                        )
                    }
                }
            }
        }
    }

    /** Null as well when the other app put something in there that cannot be read. */
    private fun shared(extra: String): String? =
        try {
            intent.getCharSequenceExtra(extra)?.toString()
        } catch (expected: BadParcelableException) {
            null
        }

    /** On its page in Settings: an account that said no is not asked again by itself. */
    private fun reviewSharing() {
        navigator.push(Route.AiDataSharing)
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}
