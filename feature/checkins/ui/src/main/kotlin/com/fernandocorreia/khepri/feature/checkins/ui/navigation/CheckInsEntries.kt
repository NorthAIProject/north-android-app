package com.fernandocorreia.khepri.feature.checkins.ui.navigation

import androidx.compose.runtime.Composable
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.feature.checkins.ui.today.CheckInScreen
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/** Draws More › Check-ins, the section `khepri://check-ins` and a check-in nudge open. */
class CheckInsEntries @Inject constructor() : EntryInstaller {
    override val sections: Map<String, @Composable () -> Unit> = mapOf(SECTION to { CheckInScreen() })

    private companion object {
        const val SECTION = "check-ins"
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class CheckInsEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: CheckInsEntries): EntryInstaller
}
