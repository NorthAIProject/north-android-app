package com.fernandocorreia.khepri.core.common

import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/** This clock's date now, then each new one. It looks every minute, since a change of time zone moves the date too. */
public fun Clock.dates(): Flow<LocalDate> = flow {
    while (true) {
        emit(LocalDate.now(this@dates))
        delay(MINUTE_MS - millis() % MINUTE_MS)
    }
}
    .distinctUntilChanged()

private const val MINUTE_MS = 60_000L
