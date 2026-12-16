package com.fernandocorreia.khepri.core.common

import com.fernandocorreia.khepri.core.model.AppError
import com.fernandocorreia.khepri.core.model.Outcome
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AccountWritesTest {
    @Test
    fun `a write whose screen goes away still finishes`() = runTest {
        val account = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        val gate = CompletableDeferred<Unit>()
        var finished = false
        val screen = launch {
            AccountWrites(account).run {
                gate.await()
                finished = true
                Outcome.Ok(Unit)
            }
        }
        testScheduler.runCurrent()
        screen.cancel()
        gate.complete(Unit)
        testScheduler.runCurrent()
        assertTrue(finished)
        assertTrue(screen.isCancelled)
    }

    @Test
    fun `a write ended by sign-out answers SignedOut to a caller still running`() = runTest {
        val job = SupervisorJob()
        val account = CoroutineScope(job + StandardTestDispatcher(testScheduler))
        val result = CompletableDeferred<Outcome<Unit>>()
        launch {
            result.complete(
                AccountWrites(account).run {
                    CompletableDeferred<Unit>().await()
                    Outcome.Ok(Unit)
                }
            )
        }
        testScheduler.runCurrent()
        job.cancelChildren()
        testScheduler.runCurrent()
        assertEquals(Outcome.Err(AppError.SignedOut), result.await())
        assertTrue(job.isActive)
        assertTrue(job.children.none(Job::isActive))
    }
}
