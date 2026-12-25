package com.fernandocorreia.khepri.feature.reviews.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import com.fernandocorreia.khepri.core.navigation.Route
import com.fernandocorreia.khepri.core.navigation.Sheet
import com.fernandocorreia.khepri.core.navigation.ui.EntryInstaller
import com.fernandocorreia.khepri.core.navigation.ui.screen
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.reviews.ui.reports.ReportsScreen
import com.fernandocorreia.khepri.feature.reviews.ui.reports.ReportsViewModel
import com.fernandocorreia.khepri.feature.reviews.ui.reports.detail.ReportScreen
import com.fernandocorreia.khepri.feature.reviews.ui.reports.detail.ReportViewModel
import com.fernandocorreia.khepri.feature.reviews.ui.weekly.WeeklyReviewScreen
import com.fernandocorreia.khepri.feature.reviews.ui.weekly.WeeklyReviewViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Inject

/** Where each screen's ViewModel comes from: Hilt in the app, by hand in the navigation test. */
class ReviewsPages
internal constructor(
    internal val reports: @Composable () -> ReportsViewModel,
    internal val report: @Composable (Route.Report) -> ReportViewModel,
    internal val weekly: @Composable () -> WeeklyReviewViewModel,
) {
    @Inject
    constructor() :
        this(
            reports = { hiltViewModel() },
            report = { route -> hiltViewModel<ReportViewModel, ReportViewModel.Factory> { it.create(route) } },
            weekly = { hiltViewModel() },
        )
}

/** Draws More › Reports with what it opens, and the weekly review. */
class ReviewsEntries @Inject constructor(private val pages: ReviewsPages) : EntryInstaller {
    override fun EntryProviderScope<Route>.install() {
        screen<Sheet.WeeklyReview>(sheetTitle = R.string.plan_the_week) { WeeklyReviewScreen(pages.weekly()) }
        screen<Route.Report> { route -> ReportScreen(pages.report(route)) }
    }

    override val sections: Map<String, @Composable () -> Unit> = mapOf("reports" to { ReportsScreen(pages.reports()) })
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class ReviewsEntriesModule {
    @Binds @IntoSet abstract fun entries(entries: ReviewsEntries): EntryInstaller
}
