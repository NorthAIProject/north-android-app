package com.fernandocorreia.khepri.feature.planimport.ui.meal

import com.fernandocorreia.khepri.feature.planimport.domain.model.MealEdit

/** What the rows of a meal draft do. */
internal class MealReviewActions(val onEdit: (MealEdit) -> Unit, val onNumberLeft: () -> Unit)
