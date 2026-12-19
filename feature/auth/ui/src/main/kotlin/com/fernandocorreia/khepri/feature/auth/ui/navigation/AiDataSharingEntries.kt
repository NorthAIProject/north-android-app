package com.fernandocorreia.khepri.feature.auth.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.Navigator
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.feature.auth.ui.sharing.AiDataSharingPage
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/** Draws AI Data Sharing (`Route.AiDataSharing`), pushed from Settings or from the coach's "Review AI Data Sharing". */
class AiDataSharingEntries @Inject constructor(private val navigator: Navigator) : EntryInstaller {
    override fun EntryProviderScope<Route>.install() {
        screen<Route.AiDataSharing> { AiDataSharingPage(onBack = navigator::pop) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class AiDataSharingEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: AiDataSharingEntries): EntryInstaller
}
