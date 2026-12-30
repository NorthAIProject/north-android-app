package com.fernandocorreia.khepri.core.health

import javax.inject.Qualifier

/** The `FitnessSource` that reads Health Connect. `:app` decides whether it is the one the screens get. */
@Qualifier @Retention(AnnotationRetention.BINARY) public annotation class FromHealthConnect
