package com.fernandocorreia.khepri.feature.today.ui.myday

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.fernandocorreia.khepri.core.designsystem.theme.KhepriTheme
import com.fernandocorreia.khepri.core.ui.R
import com.fernandocorreia.khepri.feature.today.ui.R as TodayR
import java.util.Locale

/**
 * My Day's eight cards, in iOS order. Saved state keys a card by its [ordinal], never by its class: the order is part
 * of the contract, so add new kinds at the end.
 */
enum class DayCardKind(@param:StringRes val title: Int, @param:DrawableRes val icon: Int) {
    Fast(R.string.fasting, TodayR.drawable.ic_fast),
    Food(R.string.food, TodayR.drawable.ic_food),
    Water(R.string.water, TodayR.drawable.ic_water),
    Activity(R.string.activity, TodayR.drawable.ic_activity),
    Sleep(R.string.sleep, TodayR.drawable.ic_sleep),
    Workouts(R.string.workouts, TodayR.drawable.ic_workout),
    Nutrients(R.string.nutrients, TodayR.drawable.ic_nutrients),
    Streak(R.string.streak, TodayR.drawable.ic_streak);

    /** The kebab-case part of the card's and sheet's test tags: `day-card-fast`, `day-sheet-fast`. */
    val tag: String
        get() = name.lowercase(Locale.ROOT)
}

/** iOS `DayCardKind.color`. */
val DayCardKind.color: Color
    @Composable
    @ReadOnlyComposable
    get() {
        val colors = KhepriTheme.colors
        return when (this) {
            DayCardKind.Workouts -> colors.train
            DayCardKind.Fast,
            DayCardKind.Food,
            DayCardKind.Nutrients -> colors.dayFood
            DayCardKind.Water -> colors.dayWater
            DayCardKind.Activity -> colors.dayMove
            DayCardKind.Sleep -> colors.daySleep
            DayCardKind.Streak -> colors.ember
        }
    }

/** [color] as small text: the marks are 3:1 on a card, these 4.5:1. */
val DayCardKind.textColor: Color
    @Composable
    @ReadOnlyComposable
    get() {
        val colors = KhepriTheme.colors
        return when (this) {
            DayCardKind.Workouts -> colors.trainText
            DayCardKind.Fast,
            DayCardKind.Food,
            DayCardKind.Nutrients -> colors.dayFoodText
            DayCardKind.Water -> colors.dayWaterText
            DayCardKind.Activity -> colors.dayMoveText
            DayCardKind.Sleep -> colors.daySleepText
            DayCardKind.Streak -> colors.ember
        }
    }
