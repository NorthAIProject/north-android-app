package com.fernandocorreia.khepri.feature.today.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.AppTab
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.today.ui.body.BodyScreen
import com.fernandocorreia.khepri.feature.today.ui.dailypost.DailyPostScreen
import com.fernandocorreia.khepri.feature.today.ui.firstweek.FirstWeekReviewScreen
import com.fernandocorreia.khepri.feature.today.ui.nudges.NudgesScreen
import com.fernandocorreia.khepri.feature.today.ui.quickadd.QuickAddScreen
import com.fernandocorreia.khepri.feature.today.ui.today.TodayScreen
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/**
 * Draws the Today tab's root, with Quick Add, the body sheet, the nudges and the first week's review over it, and More
 * › Daily Post.
 */
class TodayEntries @Inject constructor() : EntryInstaller {
    override val roots: Map<AppTab, @Composable () -> Unit> = mapOf(AppTab.Today to { TodayScreen() })

    override val sections: Map<String, @Composable () -> Unit> = mapOf("daily" to { DailyPostScreen(hiltViewModel()) })

    override fun EntryProviderScope<Route>.install() {
        screen<Sheet.QuickAdd>(sheetTitle = R.string.add_to_your_day) { QuickAddScreen(hiltViewModel()) }
        screen<Sheet.Body>(sheetTitle = R.string.body) { BodyScreen(hiltViewModel()) }
        screen<Sheet.Nudges>(sheetTitle = R.string.notifications) { NudgesScreen(hiltViewModel()) }
        screen<Sheet.FirstWeekReview>(sheetTitle = R.string.your_first_week) { FirstWeekReviewScreen(hiltViewModel()) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class TodayEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: TodayEntries): EntryInstaller
}
