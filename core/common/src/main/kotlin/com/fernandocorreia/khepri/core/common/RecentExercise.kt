package com.fernandocorreia.khepri.core.common

/** Told which exercise the person looked at last, so it can be opened again from outside the app. */
public fun interface RecentExercise {
    public suspend fun opened(slug: String, name: String)
}
